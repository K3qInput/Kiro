package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.utils.Logger;
import me.kiro.kiroguard.utils.TimeUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

import java.util.UUID;

public class CheckBanCommand extends BaseCommand {
    
    public CheckBanCommand(KiroGuard plugin) { 
        super(plugin, "checkban"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.checkban")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        // Check arguments
        if (args.length < 1) {
            sender.sendMessage("§cUsage: /checkban <player>");
            return true;
        }
        
        String targetPlayerName = args[0];
        
        // Resolve target player
        OfflinePlayer targetPlayer = Bukkit.getOfflinePlayer(targetPlayerName);
        UUID targetUuid = targetPlayer.getUniqueId();
        String actualPlayerName = targetPlayer.getName() != null ? targetPlayer.getName() : targetPlayerName;
        
        // Check if player has ever joined
        if (!targetPlayer.hasPlayedBefore() && !targetPlayer.isOnline()) {
            sender.sendMessage("§cPlayer '" + targetPlayerName + "' has never joined this server.");
            return true;
        }
        
        // Check for active ban asynchronously
        plugin.getPunishmentManager().getActiveBan(targetUuid).thenAccept(ban -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (ban != null) {
                    // Player is banned - show ban details
                    sender.sendMessage("§6=== Ban Status: " + actualPlayerName + " ===");
                    sender.sendMessage("§cStatus: BANNED");
                    sender.sendMessage("");
                    
                    sender.sendMessage("§7Type: §f" + ban.getType().toUpperCase());
                    sender.sendMessage("§7Reason: §f" + ban.getReason());
                    sender.sendMessage("§7Banned by: §f" + ban.getStaffName());
                    sender.sendMessage("§7Date: §f" + TimeUtils.formatDateTime(ban.getIssuedAt()));
                    
                    if (ban.isTemporary()) {
                        sender.sendMessage("§7Expires: §f" + TimeUtils.formatDateTime(ban.getExpiresAt()));
                        sender.sendMessage("§7Time remaining: §f" + ban.getFormattedDuration());
                    } else {
                        sender.sendMessage("§7Duration: §fPermanent");
                    }
                    
                    if (ban.isIpBan()) {
                        sender.sendMessage("§7IP Address: §f" + (ban.getIpAddress() != null ? ban.getIpAddress() : "N/A"));
                    }
                    
                    sender.sendMessage("§7Ban ID: §f" + ban.getId().toString().substring(0, 8));
                    
                } else {
                    // Player is not banned - show clear status
                    sender.sendMessage("§6=== Ban Status: " + actualPlayerName + " ===");
                    sender.sendMessage("§aStatus: NOT BANNED");
                    sender.sendMessage("§7" + actualPlayerName + " is not currently banned from this server.");
                }
            });
        }).exceptionally(throwable -> {
            Logger.severe("Failed to check ban status: " + throwable.getMessage());
            Bukkit.getScheduler().runTask(plugin, () -> 
                sender.sendMessage("§cFailed to check ban status. Please check the console for errors.")
            );
            return null;
        });
        
        return true;
    }
}
