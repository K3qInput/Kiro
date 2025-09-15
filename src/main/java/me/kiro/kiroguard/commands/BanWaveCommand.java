package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.utils.Logger;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.LocalDateTime;
import java.util.*;

public class BanWaveCommand extends BaseCommand {
    
    public BanWaveCommand(KiroGuard plugin) { 
        super(plugin, "banwave"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.banwave")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "create" -> {
                if (args.length < 3) {
                    sender.sendMessage("§cUsage: /banwave create <name> <reason> [players...]");
                } else {
                    createBanWave(sender, args);
                }
            }
            case "add" -> {
                if (args.length < 3) {
                    sender.sendMessage("§cUsage: /banwave add <name> <player> [players...]");
                } else {
                    addPlayersToBanWave(sender, args);
                }
            }
            case "remove" -> {
                if (args.length < 3) {
                    sender.sendMessage("§cUsage: /banwave remove <name> <player> [players...]");
                } else {
                    removePlayersFromBanWave(sender, args);
                }
            }
            case "execute" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUsage: /banwave execute <name>");
                } else {
                    executeBanWave(sender, args[1]);
                }
            }
            case "list" -> listBanWaves(sender);
            case "info" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUsage: /banwave info <name>");
                } else {
                    showBanWaveInfo(sender, args[1]);
                }
            }
            case "delete" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUsage: /banwave delete <name>");
                } else {
                    deleteBanWave(sender, args[1]);
                }
            }
            default -> sendUsage(sender);
        }
        
        return true;
    }
    
    private void sendUsage(CommandSender sender) {
        sender.sendMessage("§6=== BanWave Commands ===");
        sender.sendMessage("§e/banwave create <name> <reason> [players...] §7- Create a new ban wave");
        sender.sendMessage("§e/banwave add <name> <player> [players...] §7- Add players to ban wave");
        sender.sendMessage("§e/banwave remove <name> <player> [players...] §7- Remove players from ban wave");
        sender.sendMessage("§e/banwave execute <name> §7- Execute the ban wave");
        sender.sendMessage("§e/banwave list §7- List all ban waves");
        sender.sendMessage("§e/banwave info <name> §7- Show ban wave details");
        sender.sendMessage("§e/banwave delete <name> §7- Delete a ban wave");
    }
    
    private void createBanWave(CommandSender sender, String[] args) {
        String name = args[1];
        
        // Parse reason and players
        List<String> reasonParts = new ArrayList<>();
        List<String> players = new ArrayList<>();
        boolean foundReason = false;
        
        for (int i = 2; i < args.length; i++) {
            if (!foundReason) {
                reasonParts.add(args[i]);
                foundReason = true;
            } else {
                players.add(args[i]);
            }
        }
        
        String reason = String.join(" ", reasonParts);
        
        // Validate reason
        if (reason.trim().isEmpty()) {
            sender.sendMessage("§cYou must provide a reason for the ban wave.");
            return;
        }
        
        String staffName = sender.getName();
        UUID staffUuid = sender instanceof Player ? ((Player) sender).getUniqueId() : null;
        
        // Create ban wave using manager
        plugin.getBanWaveManager().createBanWave(name, staffName, staffUuid, reason, players).thenAccept(success -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (success) {
                    sender.sendMessage("§aBan wave '" + name + "' created successfully!");
                    if (!players.isEmpty()) {
                        sender.sendMessage("§7Added " + players.size() + " player(s) to the ban wave.");
                    }
                    sender.sendMessage("§7Use '/banwave execute " + name + "' to execute the ban wave.");
                } else {
                    sender.sendMessage("§cFailed to create ban wave. A ban wave with this name may already exist.");
                }
            });
        });
    }
    
    private void addPlayersToBanWave(CommandSender sender, String[] args) {
        String name = args[1];
        List<String> players = Arrays.asList(args).subList(2, args.length);
        
        plugin.getBanWaveManager().addPlayersToBanWave(name, players).thenAccept(count -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (count > 0) {
                    sender.sendMessage("§aAdded " + count + " player(s) to ban wave '" + name + "'.");
                } else {
                    sender.sendMessage("§cFailed to add players. Ban wave may not exist or players are already in the wave.");
                }
            });
        });
    }
    
    private void removePlayersFromBanWave(CommandSender sender, String[] args) {
        String name = args[1];
        List<String> players = Arrays.asList(args).subList(2, args.length);
        
        plugin.getBanWaveManager().removePlayersFromBanWave(name, players).thenAccept(count -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (count > 0) {
                    sender.sendMessage("§aRemoved " + count + " player(s) from ban wave '" + name + "'.");
                } else {
                    sender.sendMessage("§cFailed to remove players. Ban wave may not exist or players are not in the wave.");
                }
            });
        });
    }
    
    private void executeBanWave(CommandSender sender, String name) {
        sender.sendMessage("§7Executing ban wave '" + name + "'...");
        
        String staffName = sender.getName();
        UUID staffUuid = sender instanceof Player ? ((Player) sender).getUniqueId() : null;
        
        plugin.getBanWaveManager().executeBanWave(name, staffName, staffUuid).thenAccept(result -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (result.isSuccess()) {
                    sender.sendMessage("§aBan wave '" + name + "' executed successfully!");
                    sender.sendMessage("§7Banned " + result.getBannedCount() + " player(s).");
                    
                    if (result.getFailedPlayers().size() > 0) {
                        sender.sendMessage("§cFailed to ban " + result.getFailedPlayers().size() + " player(s):");
                        for (String failedPlayer : result.getFailedPlayers()) {
                            sender.sendMessage("§7- " + failedPlayer);
                        }
                    }
                } else {
                    sender.sendMessage("§cFailed to execute ban wave '" + name + "'. Ban wave may not exist.");
                }
            });
        });
    }
    
    private void listBanWaves(CommandSender sender) {
        plugin.getBanWaveManager().getAllBanWaves().thenAccept(banWaves -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                sender.sendMessage("§6=== Active Ban Waves ===");
                
                if (banWaves.isEmpty()) {
                    sender.sendMessage("§7No active ban waves found.");
                } else {
                    for (BanWaveInfo banWave : banWaves) {
                        String status = banWave.isExecuted() ? "§cExecuted" : "§aPending";
                        sender.sendMessage("§e" + banWave.getName() + " " + status + 
                                         " §7(" + banWave.getPlayerCount() + " players)");
                        sender.sendMessage("  §7By: " + banWave.getStaffName() + " | Reason: " + banWave.getReason());
                    }
                }
            });
        });
    }
    
    private void showBanWaveInfo(CommandSender sender, String name) {
        plugin.getBanWaveManager().getBanWaveInfo(name).thenAccept(banWave -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (banWave != null) {
                    sender.sendMessage("§6=== Ban Wave: " + banWave.getName() + " ===");
                    sender.sendMessage("§7Status: " + (banWave.isExecuted() ? "§cExecuted" : "§aPending"));
                    sender.sendMessage("§7Created by: §f" + banWave.getStaffName());
                    sender.sendMessage("§7Reason: §f" + banWave.getReason());
                    sender.sendMessage("§7Players (" + banWave.getPlayerCount() + "):");
                    
                    for (String player : banWave.getPlayers()) {
                        sender.sendMessage("  §7- " + player);
                    }
                    
                    if (banWave.isExecuted()) {
                        sender.sendMessage("§7Executed on: " + banWave.getExecutedAt());
                    }
                } else {
                    sender.sendMessage("§cBan wave '" + name + "' not found.");
                }
            });
        });
    }
    
    private void deleteBanWave(CommandSender sender, String name) {
        plugin.getBanWaveManager().deleteBanWave(name).thenAccept(success -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (success) {
                    sender.sendMessage("§aBan wave '" + name + "' deleted successfully.");
                } else {
                    sender.sendMessage("§cFailed to delete ban wave '" + name + "'. It may not exist.");
                }
            });
        });
    }
    
    // Helper classes for ban wave data
    public static class BanWaveInfo {
        private final String name;
        private final String staffName;
        private final String reason;
        private final List<String> players;
        private final boolean executed;
        private final LocalDateTime executedAt;
        
        public BanWaveInfo(String name, String staffName, String reason, List<String> players, 
                          boolean executed, LocalDateTime executedAt) {
            this.name = name;
            this.staffName = staffName;
            this.reason = reason;
            this.players = players;
            this.executed = executed;
            this.executedAt = executedAt;
        }
        
        // Getters
        public String getName() { return name; }
        public String getStaffName() { return staffName; }
        public String getReason() { return reason; }
        public List<String> getPlayers() { return players; }
        public int getPlayerCount() { return players.size(); }
        public boolean isExecuted() { return executed; }
        public LocalDateTime getExecutedAt() { return executedAt; }
    }
    
    public static class BanWaveResult {
        private final boolean success;
        private final int bannedCount;
        private final List<String> failedPlayers;
        
        public BanWaveResult(boolean success, int bannedCount, List<String> failedPlayers) {
            this.success = success;
            this.bannedCount = bannedCount;
            this.failedPlayers = failedPlayers;
        }
        
        // Getters
        public boolean isSuccess() { return success; }
        public int getBannedCount() { return bannedCount; }
        public List<String> getFailedPlayers() { return failedPlayers; }
    }
}
