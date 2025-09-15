package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.utils.Logger;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class UnmuteCommand extends BaseCommand {
    
    public UnmuteCommand(KiroGuard plugin) { 
        super(plugin, "unmute"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.unmute")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        // Check arguments - minimum: /unmute <player> [reason]
        if (args.length < 1) {
            sender.sendMessage("§cUsage: /unmute <player> [reason]");
            return true;
        }
        
        String targetPlayerName = args[0];
        
        // Parse optional reason
        String reason = "No reason specified";
        if (args.length > 1) {
            List<String> reasonParts = new ArrayList<>();
            for (int i = 1; i < args.length; i++) {
                reasonParts.add(args[i]);
            }
            reason = String.join(" ", reasonParts);
        }
        
        // Validate reason length from config if provided
        if (args.length > 1) {
            int maxReasonLength = plugin.getConfig().getInt("punishment.reasons.max_reason_length", 200);
            if (reason.length() > maxReasonLength) {
                sender.sendMessage("§cReason cannot exceed " + maxReasonLength + " characters.");
                return true;
            }
        }
        
        // Make final copy for lambda usage
        final String finalReason = reason;
        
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
        
        // Check if player is currently muted
        plugin.getPunishmentManager().getActiveMute(targetUuid).thenAccept(activeMute -> {
            if (activeMute == null) {
                sender.sendMessage("§c" + actualPlayerName + " is not currently muted.");
                return;
            }
            
            // Unmute the player
            plugin.getPunishmentManager().unmutePlayer(targetUuid, staffName, finalReason).thenAccept(success -> {
                if (success) {
                    // Success - send messages
                    String broadcastMessage = "§a" + actualPlayerName + " has been unmuted by " + staffName + 
                                            (finalReason.equals("No reason specified") ? "." : " (" + finalReason + ")");
                    
                    // Broadcast to all players with notify permission
                    Bukkit.getOnlinePlayers().stream()
                        .filter(player -> player.hasPermission("kiroguard.notify"))
                        .forEach(player -> player.sendMessage(broadcastMessage));
                    
                    // Also send to console
                    Bukkit.getConsoleSender().sendMessage(broadcastMessage);
                    
                    // Send confirmation to staff
                    sender.sendMessage("§a" + actualPlayerName + " has been unmuted successfully.");
                    
                    // Notify player if online
                    if (targetPlayer.isOnline()) {
                        Player onlineTarget = targetPlayer.getPlayer();
                        onlineTarget.sendMessage("§aYou have been unmuted by " + staffName + ".");
                    }
                    
                } else {
                    sender.sendMessage("§cFailed to unmute " + actualPlayerName + ". Please check the console for errors.");
                    Logger.severe("Failed to unmute player " + actualPlayerName + " - database error");
                }
            });
        });
        
        return true;
    }
}
