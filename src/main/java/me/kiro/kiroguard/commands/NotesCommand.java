package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.models.Note;
import me.kiro.kiroguard.utils.TimeUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class NotesCommand extends BaseCommand {
    
    public NotesCommand(KiroGuard plugin) { 
        super(plugin, "notes"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.notes")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        // Check arguments - require subcommand
        if (args.length < 1) {
            sendUsage(sender);
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "add" -> {
                if (args.length < 3) {
                    sender.sendMessage("§cUsage: /notes add <player> <content> [--important]");
                } else {
                    addNote(sender, args);
                }
            }
            case "view", "list" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUsage: /notes view <player> [--limit <number>]");
                } else {
                    viewNotes(sender, args);
                }
            }
            case "remove", "delete" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUsage: /notes remove <note-id>");
                } else {
                    removeNote(sender, args[1]);
                }
            }
            case "recent" -> {
                if (args.length < 2) {
                    listRecentNotes(sender, 10); // Default limit
                } else {
                    try {
                        int limit = Integer.parseInt(args[1]);
                        listRecentNotes(sender, Math.min(limit, 50)); // Max 50
                    } catch (NumberFormatException e) {
                        sender.sendMessage("§cInvalid limit number.");
                    }
                }
            }
            default -> sendUsage(sender);
        }
        
        return true;
    }
    
    private void sendUsage(CommandSender sender) {
        sender.sendMessage("§6=== Notes Commands ===");
        sender.sendMessage("§e/notes add <player> <content> [--important] §7- Add a note about a player");
        sender.sendMessage("§e/notes view <player> [--limit <N>] §7- View notes for a player");
        sender.sendMessage("§e/notes remove <note-id> §7- Remove a note by ID");
        sender.sendMessage("§e/notes recent [limit] §7- Show recent notes (default: 10)");
    }
    
    private void addNote(CommandSender sender, String[] args) {
        String targetPlayerName = args[1];
        
        // Parse content and flags
        List<String> contentParts = new ArrayList<>();
        boolean important = false;
        
        for (int i = 2; i < args.length; i++) {
            String arg = args[i];
            if (arg.equals("--important")) {
                important = true;
            } else {
                contentParts.add(arg);
            }
        }
        
        if (contentParts.isEmpty()) {
            sender.sendMessage("§cYou must provide note content.");
            return;
        }
        
        String content = String.join(" ", contentParts);
        
        // Validate content length
        int maxNoteLength = plugin.getConfig().getInt("notes.max_length", 500);
        if (content.length() > maxNoteLength) {
            sender.sendMessage("§cNote cannot exceed " + maxNoteLength + " characters.");
            return;
        }
        
        // Resolve target player
        OfflinePlayer targetPlayer = Bukkit.getOfflinePlayer(targetPlayerName);
        UUID targetUuid = targetPlayer.getUniqueId();
        String actualPlayerName = targetPlayer.getName() != null ? targetPlayer.getName() : targetPlayerName;
        
        // Check if player has played before
        if (!targetPlayer.hasPlayedBefore() && !targetPlayer.isOnline()) {
            sender.sendMessage("§cPlayer '" + targetPlayerName + "' has never joined this server.");
            return;
        }
        
        // Get staff UUID if sender is player
        UUID staffUuid = sender instanceof Player ? ((Player) sender).getUniqueId() : null;
        
        // Make final copy for lambda usage
        final boolean isImportant = important;
        
        // Add note asynchronously
        CompletableFuture<Note> noteFuture = plugin.getPunishmentManager().addNote(
            actualPlayerName, targetUuid, sender.getName(), staffUuid, content, isImportant
        );
        
        noteFuture.thenAccept(note -> {
            if (note != null) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    String importantFlag = isImportant ? " §c[IMPORTANT]" : "";
                    sender.sendMessage("§a✓ Note added for " + actualPlayerName + importantFlag);
                    sender.sendMessage("§7Note ID: §f" + note.getId().toString().substring(0, 8));
                    
                    // Broadcast to staff if important
                    if (isImportant) {
                        Bukkit.getOnlinePlayers().stream()
                            .filter(p -> p.hasPermission("kiroguard.notify"))
                            .filter(p -> !p.equals(sender))
                            .forEach(p -> p.sendMessage("§6[STAFF] " + sender.getName() + 
                                                       " added important note for " + actualPlayerName));
                    }
                });
            } else {
                Bukkit.getScheduler().runTask(plugin, () -> 
                    sender.sendMessage("§cFailed to add note. Check console for errors.")
                );
            }
        }).exceptionally(ex -> {
            Bukkit.getScheduler().runTask(plugin, () -> 
                sender.sendMessage("§cFailed to add note. Check console for errors.")
            );
            return null;
        });
    }
    
    private void viewNotes(CommandSender sender, String[] args) {
        String targetPlayerName = args[1];
        int limit = 20; // Default limit
        
        // Parse limit flag
        for (int i = 2; i < args.length; i++) {
            if (args[i].equals("--limit") && i + 1 < args.length) {
                try {
                    limit = Math.min(Integer.parseInt(args[i + 1]), 50); // Max 50
                    i++; // Skip next argument
                } catch (NumberFormatException e) {
                    sender.sendMessage("§cInvalid limit number.");
                    return;
                }
            }
        }
        
        // Resolve target player
        OfflinePlayer targetPlayer = Bukkit.getOfflinePlayer(targetPlayerName);
        UUID targetUuid = targetPlayer.getUniqueId();
        String actualPlayerName = targetPlayer.getName() != null ? targetPlayer.getName() : targetPlayerName;
        
        // Check if player has played before
        if (!targetPlayer.hasPlayedBefore() && !targetPlayer.isOnline()) {
            sender.sendMessage("§cPlayer '" + targetPlayerName + "' has never joined this server.");
            return;
        }
        
        final int finalLimit = limit;
        
        // Get notes asynchronously
        CompletableFuture<List<Note>> notesFuture = plugin.getPunishmentManager().getPlayerNotes(targetUuid);
        
        notesFuture.thenAccept(notes -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (notes.isEmpty()) {
                    sender.sendMessage("§7No notes found for " + actualPlayerName + ".");
                    return;
                }
                
                // Limit results
                List<Note> limitedNotes = notes.subList(0, Math.min(notes.size(), finalLimit));
                
                sender.sendMessage("§6=== Notes for " + actualPlayerName + " ===");
                sender.sendMessage("§7Showing " + limitedNotes.size() + " of " + notes.size() + " notes");
                
                for (Note note : limitedNotes) {
                    String importantFlag = note.isImportant() ? "§c[IMPORTANT] " : "";
                    String timeAgo = TimeUtils.getHumanReadableDuration(note.getCreatedAt(), 
                                                                        java.time.LocalDateTime.now());
                    
                    sender.sendMessage("§7ID: §f" + note.getId().toString().substring(0, 8) + 
                                      " §7| §f" + note.getStaffName() + " §7(" + timeAgo + " ago)");
                    sender.sendMessage("§7Note: " + importantFlag + "§f" + note.getContent());
                    sender.sendMessage(""); // Empty line for readability
                }
                
                if (notes.size() > finalLimit) {
                    sender.sendMessage("§7Use --limit <N> to see more notes (max 50)");
                }
            });
        }).exceptionally(ex -> {
            Bukkit.getScheduler().runTask(plugin, () -> 
                sender.sendMessage("§cFailed to retrieve notes. Check console for errors.")
            );
            return null;
        });
    }
    
    private void removeNote(CommandSender sender, String noteIdString) {
        // Basic validation
        if (noteIdString == null || noteIdString.trim().isEmpty()) {
            sender.sendMessage("§cInvalid note ID format.");
            return;
        }
        
        // Check if sender has permission to remove notes
        if (!sender.hasPermission("kiroguard.notes.remove")) {
            sender.sendMessage("§cYou don't have permission to remove notes.");
            return;
        }
        
        // Get staff UUID if sender is player
        UUID staffUuid = sender instanceof Player ? ((Player) sender).getUniqueId() : null;
        
        // First, get the note to check if it exists and show info
        CompletableFuture<Note> noteFuture = plugin.getPunishmentManager().getNoteById(noteIdString);
        
        noteFuture.thenAccept(note -> {
            if (note == null) {
                Bukkit.getScheduler().runTask(plugin, () -> 
                    sender.sendMessage("§cNote not found with ID: " + noteIdString)
                );
                return;
            }
            
            // Check if sender can remove this note (own notes or higher permission)
            UUID senderUuid = sender instanceof Player ? ((Player) sender).getUniqueId() : null;
            boolean canRemove = sender.hasPermission("kiroguard.notes.remove.all") ||
                               Objects.equals(note.getStaffUuid(), senderUuid);
            
            if (!canRemove) {
                Bukkit.getScheduler().runTask(plugin, () -> 
                    sender.sendMessage("§cYou can only remove your own notes unless you have higher permissions.")
                );
                return;
            }
            
            // Remove the note
            CompletableFuture<Boolean> removeFuture = plugin.getPunishmentManager().removeNote(
                noteIdString, sender.getName(), staffUuid
            );
            
            removeFuture.thenAccept(success -> {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (success) {
                        sender.sendMessage("§a✓ Note removed successfully.");
                        sender.sendMessage("§7Player: §f" + note.getPlayerName());
                        sender.sendMessage("§7Originally by: §f" + note.getStaffName());
                        sender.sendMessage("§7Content: §f" + 
                                          (note.getContent().length() > 50 ? 
                                           note.getContent().substring(0, 50) + "..." : 
                                           note.getContent()));
                    } else {
                        sender.sendMessage("§cFailed to remove note. Check console for errors.");
                    }
                });
            });
        }).exceptionally(ex -> {
            Bukkit.getScheduler().runTask(plugin, () -> 
                sender.sendMessage("§cFailed to retrieve note. Check console for errors.")
            );
            return null;
        });
    }
    
    private void listRecentNotes(CommandSender sender, int limit) {
        // Get recent notes asynchronously
        CompletableFuture<List<Note>> notesFuture = plugin.getPunishmentManager().getRecentNotes(limit);
        
        notesFuture.thenAccept(notes -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (notes.isEmpty()) {
                    sender.sendMessage("§7No recent notes found.");
                    return;
                }
                
                sender.sendMessage("§6=== Recent Notes ===" + 
                                  (limit < 50 ? " (Limit: " + limit + ")" : ""));
                sender.sendMessage("§7Showing " + notes.size() + " recent notes across all players");
                
                for (Note note : notes) {
                    String importantFlag = note.isImportant() ? "§c[IMPORTANT] " : "";
                    String timeAgo = TimeUtils.getHumanReadableDuration(note.getCreatedAt(), 
                                                                        java.time.LocalDateTime.now());
                    
                    sender.sendMessage("§7ID: §f" + note.getId().toString().substring(0, 8) + 
                                      " §7| §f" + note.getPlayerName() + " §7by §f" + note.getStaffName() + 
                                      " §7(" + timeAgo + " ago)");
                    sender.sendMessage("§7Note: " + importantFlag + "§f" + 
                                      (note.getContent().length() > 80 ? 
                                       note.getContent().substring(0, 80) + "..." : 
                                       note.getContent()));
                    sender.sendMessage(""); // Empty line for readability
                }
                
                if (limit < 50 && notes.size() == limit) {
                    sender.sendMessage("§7Use /notes recent <higher-number> to see more notes (max 50)");
                }
            });
        }).exceptionally(ex -> {
            Bukkit.getScheduler().runTask(plugin, () -> 
                sender.sendMessage("§cFailed to retrieve recent notes. Check console for errors.")
            );
            return null;
        });
    }
}
