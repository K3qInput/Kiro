package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.models.Ban;
import me.kiro.kiroguard.utils.Logger;
import me.kiro.kiroguard.utils.TimeUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public class BanCommand extends BaseCommand {
    
    public BanCommand(KiroGuard plugin) { 
        super(plugin, "ban"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.ban")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        // Check arguments - minimum: /ban <player> <reason>
        if (args.length < 2) {
            sender.sendMessage("§cUsage: /ban <player> <reason> [-s] [-t template] [-d duration] [--ip]");
            return true;
        }
        
        String targetPlayerName = args[0];
        
        // Parse arguments and flags
        List<String> reasonParts = new ArrayList<>();
        boolean silentFlag = false;
        String templateFlag = null;
        String durationFlag = null;
        boolean ipBanFlag = false;
        
        for (int i = 1; i < args.length; i++) {
            String arg = args[i];
            
            switch (arg) {
                case "-s" -> silentFlag = true;
                case "--ip" -> ipBanFlag = true;
                case "-t" -> {
                    if (i + 1 < args.length) {
                        templateFlag = args[++i];
                    } else {
                        sender.sendMessage("§cTemplate flag requires a value.");
                        return true;
                    }
                }
                case "-d" -> {
                    if (i + 1 < args.length) {
                        durationFlag = args[++i];
                    } else {
                        sender.sendMessage("§cDuration flag requires a value.");
                        return true;
                    }
                }
                default -> reasonParts.add(arg);
            }
        }
        
        // Validate reason
        if (reasonParts.isEmpty()) {
            sender.sendMessage("§cYou must provide a reason for the ban.");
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
        
        // Validate duration if provided
        final LocalDateTime expiresAt;
        if (durationFlag != null) {
            if (!TimeUtils.isValidDuration(durationFlag)) {
                sender.sendMessage("§cInvalid duration format. Use examples: 1d, 2h, 30m, 1w");
                return true;
            }
            expiresAt = TimeUtils.parseDuration(durationFlag);
        } else {
            expiresAt = null;
        }
        
        // Make final copies for lambda usage
        final boolean silent = silentFlag;
        final String template = templateFlag;
        final boolean ipBan = ipBanFlag;
        
        // Resolve target player
        OfflinePlayer targetPlayer = Bukkit.getOfflinePlayer(targetPlayerName);
        UUID targetUuid = targetPlayer.getUniqueId();
        String actualPlayerName = targetPlayer.getName() != null ? targetPlayer.getName() : targetPlayerName;
        
        // Check if player has never joined
        if (!targetPlayer.hasPlayedBefore() && !targetPlayer.isOnline()) {
            sender.sendMessage("§cPlayer '" + targetPlayerName + "' has never joined this server.");
            return true;
        }
        
        // Check if target has bypass permission (if online)
        if (targetPlayer.isOnline()) {
            Player onlineTarget = targetPlayer.getPlayer();
            if (onlineTarget.hasPermission("kiroguard.bypass") && !sender.hasPermission("kiroguard.bypass.override")) {
                sender.sendMessage("§cYou cannot ban " + actualPlayerName + " - they have ban protection.");
                return true;
            }
        }
        
        // Get staff information
        String staffName = sender.getName();
        UUID staffUuid = sender instanceof Player ? ((Player) sender).getUniqueId() : null;
        
        // Check if player is already banned
        plugin.getPunishmentManager().getActiveBan(targetUuid).thenAccept(existingBan -> {
            if (existingBan != null) {
                sender.sendMessage("§c" + actualPlayerName + " is already banned!");
                return;
            }
            
            // Apply the ban
            plugin.getPunishmentManager().banPlayer(
                actualPlayerName, targetUuid, staffName, staffUuid, 
                reason, expiresAt, silent, template, ipBan
            ).thenAccept(ban -> {
                if (ban != null) {
                    // Wrap all Bukkit operations in runTask to ensure main thread execution
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        // Success - send messages
                        String banType = ban.getType();
                        String durationText = ban.isTemporary() ? " for " + ban.getFormattedDuration() : " permanently";
                        
                        if (!silent) {
                            // Broadcast to all players with notify permission
                            String broadcastMessage = "§c" + actualPlayerName + " has been " + banType.replace("temp", "temporarily ") + 
                                                    durationText + " by " + staffName + " for: " + reason;
                            
                            Bukkit.getOnlinePlayers().stream()
                                .filter(player -> player.hasPermission("kiroguard.notify"))
                                .forEach(player -> player.sendMessage(broadcastMessage));
                            
                            // Also send to console
                            Bukkit.getConsoleSender().sendMessage(broadcastMessage);
                        }
                        
                        // Send confirmation to staff
                        sender.sendMessage("§a" + actualPlayerName + " has been " + banType.replace("temp", "temporarily ") + 
                                         durationText + (silent ? " (silent)" : "") + ".");
                        
                        // Kick player if online
                        if (targetPlayer.isOnline()) {
                            Player onlineTarget = targetPlayer.getPlayer();
                            String kickMessage = formatBanMessage(ban);
                            onlineTarget.kickPlayer(kickMessage);
                        }
                    });
                    
                    // Trigger integrations (Discord webhook, etc.)
                    // This would be handled by the IntegrationsManager when implemented
                    
                } else {
                    sender.sendMessage("§cFailed to ban " + actualPlayerName + ". Please check the console for errors.");
                    Logger.severe("Failed to ban player " + actualPlayerName + " - database error");
                }
            });
        });
        
        return true;
    }
    
    /**
     * Format the ban message shown to the kicked player
     */
    private String formatBanMessage(Ban ban) {
        StringBuilder message = new StringBuilder();
        
        message.append("§c§l").append(plugin.getConfig().getString("server_info.name", "This Server")).append("\n\n");
        
        if (ban.isIpBan()) {
            message.append("§cYour IP address has been banned from this server!\n\n");
        } else {
            message.append("§cYou have been banned from this server!\n\n");
        }
        
        message.append("§7Reason: §f").append(ban.getReason()).append("\n");
        message.append("§7Banned by: §f").append(ban.getStaffName()).append("\n");
        message.append("§7Date: §f").append(TimeUtils.formatDateTime(ban.getIssuedAt())).append("\n");
        
        if (ban.isTemporary()) {
            message.append("§7Expires: §f").append(TimeUtils.formatDateTime(ban.getExpiresAt())).append("\n");
            message.append("§7Time remaining: §f").append(ban.getFormattedDuration()).append("\n");
        } else {
            message.append("§7Duration: §fPermanent\n");
        }
        
        message.append("\n§7Ban ID: §f").append(ban.getId().toString().substring(0, 8)).append("\n");
        
        String appealUrl = plugin.getConfig().getString("appeal_system.url");
        if (appealUrl != null && !appealUrl.isEmpty()) {
            message.append("\n§7Appeal at: §f").append(appealUrl);
        }
        
        return message.toString();
    }
}
