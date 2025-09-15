package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.models.Warning;
import me.kiro.kiroguard.utils.Logger;
import me.kiro.kiroguard.utils.TimeUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class WarnCommand extends BaseCommand {
    
    public WarnCommand(KiroGuard plugin) { 
        super(plugin, "warn"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.warn")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        // Check arguments - minimum: /warn <player> <reason>
        if (args.length < 2) {
            sender.sendMessage("§cUsage: /warn <player> <reason> [-s] [-t template]");
            return true;
        }
        
        String targetPlayerName = args[0];
        
        // Parse arguments and flags
        List<String> reasonParts = new ArrayList<>();
        boolean silentFlag = false;
        String templateFlag = null;
        
        for (int i = 1; i < args.length; i++) {
            String arg = args[i];
            
            switch (arg) {
                case "-s" -> silentFlag = true;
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
            sender.sendMessage("§cYou must provide a reason for the warning.");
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
        
        // Make final copies for lambda usage
        final boolean silent = silentFlag;
        final String template = templateFlag;
        
        // Resolve target player
        OfflinePlayer targetPlayer = Bukkit.getOfflinePlayer(targetPlayerName);
        UUID targetUuid = targetPlayer.getUniqueId();
        String actualPlayerName = targetPlayer.getName() != null ? targetPlayer.getName() : targetPlayerName;
        
        // Check if player has never joined
        if (!targetPlayer.hasPlayedBefore() && !targetPlayer.isOnline()) {
            sender.sendMessage("§cPlayer '" + targetPlayerName + "' has never joined this server.");
            return true;
        }
        
        // Get staff information
        String staffName = sender.getName();
        UUID staffUuid = sender instanceof Player ? ((Player) sender).getUniqueId() : null;
        
        // Apply the warning
        plugin.getPunishmentManager().warnPlayer(
            actualPlayerName, targetUuid, staffName, staffUuid, 
            reason, silent, template
        ).thenAccept(warning -> {
            if (warning != null) {
                // Success - send messages
                if (!silent) {
                    // Broadcast to all players with notify permission
                    String broadcastMessage = "§3" + actualPlayerName + " has been warned (#" + warning.getWarningNumber() + 
                                            ") by " + staffName + " for: " + reason;
                    
                    Bukkit.getOnlinePlayers().stream()
                        .filter(player -> player.hasPermission("kiroguard.notify"))
                        .forEach(player -> player.sendMessage(broadcastMessage));
                    
                    // Also send to console
                    Bukkit.getConsoleSender().sendMessage(broadcastMessage);
                }
                
                // Send confirmation to staff
                sender.sendMessage("§a" + actualPlayerName + " has been warned (#" + warning.getWarningNumber() + ")" + 
                                 (silent ? " (silent)" : "") + ".");
                
                // Notify player if online
                if (targetPlayer.isOnline()) {
                    Player onlineTarget = targetPlayer.getPlayer();
                    String warningMessage = formatWarningMessage(warning);
                    onlineTarget.sendMessage(warningMessage);
                }
                
                // Check for auto-escalation
                checkWarningEscalation(targetUuid, actualPlayerName, staffName, staffUuid, warning.getWarningNumber());
                
            } else {
                sender.sendMessage("§cFailed to warn " + actualPlayerName + ". Please check the console for errors.");
                Logger.severe("Failed to warn player " + actualPlayerName + " - database error");
            }
        });
        
        return true;
    }
    
    /**
     * Check if the warning count should trigger auto-escalation
     */
    private void checkWarningEscalation(UUID targetUuid, String playerName, String staffName, UUID staffUuid, int warningCount) {
        if (!plugin.getConfig().getBoolean("punishment.escalation.enabled", true)) {
            return;
        }
        
        int warnThreshold = plugin.getConfig().getInt("punishment.escalation.warn_threshold", 3);
        boolean autoTempban = plugin.getConfig().getBoolean("punishment.escalation.auto_tempban_on_warns", true);
        
        if (warningCount >= warnThreshold && autoTempban) {
            String defaultTempbanDuration = plugin.getConfig().getString("punishment.duration.default_tempban", "7d");
            
            // Auto-escalate to tempban
            plugin.getPunishmentManager().banPlayer(
                playerName, targetUuid, "AutoEscalation", null,
                "Auto-escalation: " + warnThreshold + " warnings reached",
                TimeUtils.parseDuration(defaultTempbanDuration), false, "auto_escalation", false
            ).thenAccept(ban -> {
                if (ban != null) {
                    // Notify staff about auto-escalation
                    String escalationMessage = "§c⚠ " + playerName + " has been auto-banned due to reaching " + 
                                             warnThreshold + " warnings!";
                    
                    Bukkit.getOnlinePlayers().stream()
                        .filter(player -> player.hasPermission("kiroguard.notify"))
                        .forEach(player -> player.sendMessage(escalationMessage));
                    
                    Bukkit.getConsoleSender().sendMessage(escalationMessage);
                    
                    // Kick player if online
                    Player onlineTarget = Bukkit.getPlayer(targetUuid);
                    if (onlineTarget != null) {
                        onlineTarget.kickPlayer("§cYou have been automatically banned for reaching " + warnThreshold + " warnings.");
                    }
                }
            });
        }
    }
    
    /**
     * Format the warning message shown to the warned player
     */
    private String formatWarningMessage(Warning warning) {
        StringBuilder message = new StringBuilder();
        
        message.append("§3§l⚠ WARNING #").append(warning.getWarningNumber()).append(" ⚠\n\n");
        
        message.append("§7Reason: §f").append(warning.getReason()).append("\n");
        message.append("§7Warned by: §f").append(warning.getStaffName()).append("\n");
        message.append("§7Date: §f").append(TimeUtils.formatDateTime(warning.getIssuedAt())).append("\n");
        
        message.append("\n§7Warning ID: §f").append(warning.getId().toString().substring(0, 8)).append("\n");
        
        // Show escalation warning if enabled
        if (plugin.getConfig().getBoolean("punishment.escalation.enabled", true)) {
            int warnThreshold = plugin.getConfig().getInt("punishment.escalation.warn_threshold", 3);
            if (warning.getWarningNumber() >= warnThreshold - 1) {
                message.append("\n§c⚠ WARNING: You are close to the warning limit (").append(warnThreshold).append(")!");
                message.append("\n§cNext warning may result in automatic punishment!");
            }
        }
        
        return message.toString();
    }
}
