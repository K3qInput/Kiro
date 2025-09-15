package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.models.Kick;
import me.kiro.kiroguard.utils.Logger;
import me.kiro.kiroguard.utils.TimeUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class KickCommand extends BaseCommand {
    
    public KickCommand(KiroGuard plugin) { 
        super(plugin, "kick"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.kick")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        // Check arguments - minimum: /kick <player> <reason>
        if (args.length < 2) {
            sender.sendMessage("§cUsage: /kick <player> <reason> [-s] [-t template]");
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
            sender.sendMessage("§cYou must provide a reason for the kick.");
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
        
        // Find target player (must be online for kick)
        Player targetPlayer = Bukkit.getPlayer(targetPlayerName);
        if (targetPlayer == null) {
            sender.sendMessage("§cPlayer '" + targetPlayerName + "' is not online.");
            return true;
        }
        
        String actualPlayerName = targetPlayer.getName();
        UUID targetUuid = targetPlayer.getUniqueId();
        
        // Check if target has bypass permission
        if (targetPlayer.hasPermission("kiroguard.bypass") && !sender.hasPermission("kiroguard.bypass.override")) {
            sender.sendMessage("§cYou cannot kick " + actualPlayerName + " - they have kick protection.");
            return true;
        }
        
        // Get staff information
        String staffName = sender.getName();
        UUID staffUuid = sender instanceof Player ? ((Player) sender).getUniqueId() : null;
        
        // Apply the kick
        plugin.getPunishmentManager().kickPlayer(
            actualPlayerName, targetUuid, staffName, staffUuid, 
            reason, silent, template
        ).thenAccept(kick -> {
            if (kick != null) {
                // Success - send messages
                if (!silent) {
                    // Broadcast to all players with notify permission
                    String broadcastMessage = "§e" + actualPlayerName + " has been kicked by " + staffName + " for: " + reason;
                    
                    Bukkit.getOnlinePlayers().stream()
                        .filter(player -> player.hasPermission("kiroguard.notify"))
                        .forEach(player -> player.sendMessage(broadcastMessage));
                    
                    // Also send to console
                    Bukkit.getConsoleSender().sendMessage(broadcastMessage);
                }
                
                // Send confirmation to staff
                sender.sendMessage("§a" + actualPlayerName + " has been kicked" + (silent ? " (silent)" : "") + ".");
                
                // Kick the player
                String kickMessage = formatKickMessage(kick);
                
                Bukkit.getScheduler().runTask(plugin, () -> {
                    targetPlayer.kickPlayer(kickMessage);
                });
                
            } else {
                sender.sendMessage("§cFailed to kick " + actualPlayerName + ". Please check the console for errors.");
                Logger.severe("Failed to kick player " + actualPlayerName + " - database error");
            }
        });
        
        return true;
    }
    
    /**
     * Format the kick message shown to the kicked player
     */
    private String formatKickMessage(Kick kick) {
        StringBuilder message = new StringBuilder();
        
        message.append("§e§l").append(plugin.getConfig().getString("server_info.name", "This Server")).append("\n\n");
        message.append("§eYou have been kicked from this server!\n\n");
        
        message.append("§7Reason: §f").append(kick.getReason()).append("\n");
        message.append("§7Kicked by: §f").append(kick.getStaffName()).append("\n");
        message.append("§7Date: §f").append(TimeUtils.formatDateTime(kick.getIssuedAt())).append("\n");
        
        message.append("\n§7Kick ID: §f").append(kick.getId().toString().substring(0, 8)).append("\n");
        
        message.append("\n§7You may reconnect immediately.");
        
        return message.toString();
    }
}
