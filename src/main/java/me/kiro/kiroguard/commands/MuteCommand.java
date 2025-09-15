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

public class MuteCommand extends BaseCommand {
    
    public MuteCommand(KiroGuard plugin) { 
        super(plugin, "mute"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.mute")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        // Check arguments - minimum: /mute <player> <reason>
        if (args.length < 2) {
            sender.sendMessage("§cUsage: /mute <player> <reason> [-s] [-t template] [-d duration] [--ip]");
            return true;
        }
        
        String targetPlayerName = args[0];
        
        // Parse arguments and flags
        List<String> reasonParts = new ArrayList<>();
        boolean silentFlag = false;
        String templateFlag = null;
        String durationFlag = null;
        boolean ipMuteFlag = false;
        
        for (int i = 1; i < args.length; i++) {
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
            sender.sendMessage("§cYou must provide a reason for the mute.");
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
            // Default temporary mute duration if not specified
            String defaultDuration = plugin.getConfig().getString("punishment.duration.default_tempmute", "1h");
            expiresAt = TimeUtils.parseDuration(defaultDuration);
        }
        
        // Make final copies for lambda usage
        final boolean silent = silentFlag;
        final String template = templateFlag;
        final boolean ipMute = ipMuteFlag;
        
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
                sender.sendMessage("§cYou cannot mute " + actualPlayerName + " - they have mute protection.");
                return true;
            }
        }
        
        // Get staff information
        String staffName = sender.getName();
        UUID staffUuid = sender instanceof Player ? ((Player) sender).getUniqueId() : null;
        
        // Check if player is already muted
        plugin.getPunishmentManager().getActiveMute(targetUuid).thenAccept(existingMute -> {
            if (existingMute != null) {
                sender.sendMessage("§c" + actualPlayerName + " is already muted!");
                return;
            }
            
            // Apply the mute
            plugin.getPunishmentManager().mutePlayer(
                actualPlayerName, targetUuid, staffName, staffUuid, 
                reason, expiresAt, silent, template, ipMute
            ).thenAccept(mute -> {
                if (mute != null) {
                    // Success - send messages
                    String muteType = mute.getType();
                    String durationText = mute.isTemporary() ? " for " + mute.getFormattedDuration() : " permanently";
                    
                    if (!silent) {
                        // Broadcast to all players with notify permission
                        String broadcastMessage = "§6" + actualPlayerName + " has been " + muteType.replace("temp", "temporarily ") + 
                                                durationText + " by " + staffName + " for: " + reason;
                        
                        Bukkit.getOnlinePlayers().stream()
                            .filter(player -> player.hasPermission("kiroguard.notify"))
                            .forEach(player -> player.sendMessage(broadcastMessage));
                        
                        // Also send to console
                        Bukkit.getConsoleSender().sendMessage(broadcastMessage);
                    }
                    
                    // Send confirmation to staff
                    sender.sendMessage("§a" + actualPlayerName + " has been " + muteType.replace("temp", "temporarily ") + 
                                     durationText + (silent ? " (silent)" : "") + ".");
                    
                    // Notify player if online
                    if (targetPlayer.isOnline()) {
                        Player onlineTarget = targetPlayer.getPlayer();
                        String muteMessage = formatMuteMessage(mute);
                        onlineTarget.sendMessage(muteMessage);
                    }
                    
                } else {
                    sender.sendMessage("§cFailed to mute " + actualPlayerName + ". Please check the console for errors.");
                    Logger.severe("Failed to mute player " + actualPlayerName + " - database error");
                }
            });
        });
        
        return true;
    }
    
    /**
     * Format the mute message shown to the muted player
     */
    private String formatMuteMessage(Mute mute) {
        StringBuilder message = new StringBuilder();
        
        message.append("§6§l").append(plugin.getConfig().getString("server_info.name", "This Server")).append("\n\n");
        
        if (mute.isIpMute()) {
            message.append("§6Your IP address has been muted on this server!\n\n");
        } else {
            message.append("§6You have been muted on this server!\n\n");
        }
        
        message.append("§7Reason: §f").append(mute.getReason()).append("\n");
        message.append("§7Muted by: §f").append(mute.getStaffName()).append("\n");
        message.append("§7Date: §f").append(TimeUtils.formatDateTime(mute.getIssuedAt())).append("\n");
        
        if (mute.isTemporary()) {
            message.append("§7Expires: §f").append(TimeUtils.formatDateTime(mute.getExpiresAt())).append("\n");
            message.append("§7Time remaining: §f").append(mute.getFormattedDuration()).append("\n");
        } else {
            message.append("§7Duration: §fPermanent\n");
        }
        
        message.append("\n§7Mute ID: §f").append(mute.getId().toString().substring(0, 8)).append("\n");
        
        String appealUrl = plugin.getConfig().getString("appeal_system.url");
        if (appealUrl != null && !appealUrl.isEmpty()) {
            message.append("\n§7Appeal at: §f").append(appealUrl);
        }
        
        return message.toString();
    }
}
