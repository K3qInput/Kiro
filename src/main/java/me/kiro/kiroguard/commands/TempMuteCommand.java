package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.models.Mute;
import me.kiro.kiroguard.utils.Logger;
import me.kiro.kiroguard.utils.TimeUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class TempMuteCommand extends BaseCommand {
    
    public TempMuteCommand(KiroGuard plugin) { 
        super(plugin, "tempmute"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.tempmute")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        // Check arguments - minimum: /tempmute <player> <duration> <reason>
        if (args.length < 3) {
            sender.sendMessage("§cUsage: /tempmute <player> <duration> <reason> [-s] [-t template] [--ip]");
            sender.sendMessage("§cDuration examples: 1h, 30m, 2d, 1w");
            return true;
        }
        
        String targetPlayerName = args[0];
        String duration = args[1];
        
        // Validate duration format
        if (!TimeUtils.isValidDuration(duration)) {
            sender.sendMessage("§cInvalid duration format. Use examples: 1d, 2h, 30m, 1w");
            return true;
        }
        
        // Parse arguments and flags
        List<String> reasonParts = new ArrayList<>();
        boolean silentFlag = false;
        String templateFlag = null;
        boolean ipMuteFlag = false;
        
        for (int i = 2; i < args.length; i++) {
            String arg = args[i];
            
            switch (arg) {
                case "-s" -> silentFlag = true;
                case "--ip" -> ipMuteFlag = true;
                case "-t" -> {
                    if (i + 1 < args.length) {
                        templateFlag = args[++i];
                    } else {
                        sender.sendMessage("§cTemplate flag requires a value.");
                        return true;
                    }
                }
                default -> reasonParts.add(arg);
            }
        }
        
        // Validate reason
        if (reasonParts.isEmpty()) {
            sender.sendMessage("§cYou must provide a reason for the temporary mute.");
            return true;
        }
        
        String reason = String.join(" ", reasonParts);
        
        // Validate reason length from config
        int minReasonLength = plugin.getConfig().getInt("punishment.reasons.min_reason_length", 5);
        int maxReasonLength = plugin.getConfig().getInt("punishment.reasons.max_reason_length", 200);
        
        if (reason.length() < minReasonLength) {
            sender.sendMessage("§cReason must be at least " + minReasonLength + " characters long.");
            return true;
        }
        
        if (reason.length() > maxReasonLength) {
            sender.sendMessage("§cReason cannot exceed " + maxReasonLength + " characters.");
            return true;
        }
        
        // Parse expiration time
        LocalDateTime expiresAt = TimeUtils.parseDuration(duration);
        
        // Make final copies for lambda usage
        final boolean silent = silentFlag;
        final String template = templateFlag;
        final boolean ipMute = ipMuteFlag;
        
        // Resolve target player
        OfflinePlayer targetPlayer = Bukkit.getOfflinePlayer(targetPlayerName);
        UUID targetUuid = targetPlayer.getUniqueId();
        String actualPlayerName = targetPlayer.getName() != null ? targetPlayer.getName() : targetPlayerName;
        
        // Check if player exists
        if (!targetPlayer.hasPlayedBefore() && !targetPlayer.isOnline()) {
            sender.sendMessage("§cPlayer '" + targetPlayerName + "' has never joined this server.");
            return true;
        }
        
        // Check if sender is trying to mute themselves
        if (sender instanceof Player && ((Player) sender).getUniqueId().equals(targetUuid)) {
            sender.sendMessage("§cYou cannot mute yourself!");
            return true;
        }
        
        // Check if target has bypass permission
        if (targetPlayer.isOnline()) {
            Player onlineTarget = targetPlayer.getPlayer();
            if (onlineTarget.hasPermission("kiroguard.bypass")) {
                // Check if staff can override bypass
                if (!(sender instanceof Player) || !((Player) sender).hasPermission("kiroguard.bypass.override")) {
                    sender.sendMessage("§cYou cannot mute " + actualPlayerName + " - they have bypass permission.");
                    return true;
                }
            }
        }
        
        // Check for existing active mute
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                CompletableFuture<Mute> muteCheckFuture = plugin.getPunishmentManager().getActiveMute(targetUuid);
                Mute existingMute = muteCheckFuture.get();
                if (existingMute != null) {
                    Bukkit.getScheduler().runTask(plugin, () -> 
                        sender.sendMessage("§c" + actualPlayerName + " is already muted!"));
                    return;
                }
                
                // Get staff UUID if sender is player
                UUID staffUuid = sender instanceof Player ? ((Player) sender).getUniqueId() : null;
                
                // Delegate to PunishmentManager
                CompletableFuture<Mute> muteFuture = plugin.getPunishmentManager().mutePlayer(
                    actualPlayerName, targetUuid, sender.getName(), staffUuid, 
                    reason, expiresAt, silent, template, ipMute
                );
                
                muteFuture.thenAccept(mute -> {
                    if (mute != null) {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            // Notify player if online
                            if (targetPlayer.isOnline()) {
                                Player onlinePlayer = targetPlayer.getPlayer();
                                onlinePlayer.sendMessage(generateMuteMessage(mute));
                            }
                            
                            // Send confirmation to staff
                            String remainingTime = TimeUtils.getHumanReadableDuration(LocalDateTime.now(), expiresAt);
                            String staffMessage = "§a✓ " + actualPlayerName + " has been temporarily muted for " + remainingTime + ".";
                            
                            if (!silent) {
                                // Broadcast to all staff
                                Bukkit.getOnlinePlayers().stream()
                                    .filter(p -> p.hasPermission("kiroguard.notify"))
                                    .forEach(p -> p.sendMessage(staffMessage));
                                    
                                // Console notification
                                Logger.info("[STAFF NOTIFY] " + staffMessage);
                            } else {
                                // Only send to command sender
                                sender.sendMessage(staffMessage);
                            }
                        });
                    } else {
                        Bukkit.getScheduler().runTask(plugin, () -> 
                            sender.sendMessage("§cFailed to mute player. Check console for errors.")
                        );
                    }
                }).exceptionally(ex -> {
                    Logger.severe("Error creating temporary mute: " + ex.getMessage());
                    ex.printStackTrace();
                    
                    Bukkit.getScheduler().runTask(plugin, () -> 
                        sender.sendMessage("§cFailed to mute player. Check console for errors.")
                    );
                    return null;
                });
                
            } catch (Exception e) {
                Logger.severe("Error checking existing mute: " + e.getMessage());
                e.printStackTrace();
                
                Bukkit.getScheduler().runTask(plugin, () -> 
                    sender.sendMessage("§cFailed to mute player. Check console for errors.")
                );
            }
        });
        
        return true;
    }
    
    private String generateMuteMessage(Mute mute) {
        StringBuilder message = new StringBuilder();
        message.append("§c§lYou have been temporarily muted!\n\n");
        message.append("§7Reason: §f").append(mute.getReason()).append("\n");
        message.append("§7Muted by: §f").append(mute.getStaffName()).append("\n");
        message.append("§7Duration: §f").append(TimeUtils.getHumanReadableDuration(LocalDateTime.now(), mute.getExpiresAt())).append("\n");
        message.append("§7Expires: §f").append(TimeUtils.formatDateTime(mute.getExpiresAt())).append("\n");
        message.append("§7Mute ID: §f").append(mute.getId().toString().substring(0, 8)).append("\n");
        
        String appealUrl = plugin.getConfig().getString("appeal_system.url");
        if (appealUrl != null && !appealUrl.isEmpty()) {
            message.append("\n§7Appeal at: §f").append(appealUrl);
        }
        
        return message.toString();
    }
}
