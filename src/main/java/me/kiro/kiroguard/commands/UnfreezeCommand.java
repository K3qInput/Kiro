package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.managers.FreezeManager;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.UUID;

public class UnfreezeCommand extends BaseCommand {
    
    public UnfreezeCommand(KiroGuard plugin) { 
        super(plugin, "unfreeze"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.unfreeze")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        // Check arguments - required: /unfreeze <player>
        if (args.length < 1) {
            sender.sendMessage("§cUsage: /unfreeze <player>");
            return true;
        }
        
        String targetPlayerName = args[0];
        
        // Resolve target player
        OfflinePlayer targetPlayer = Bukkit.getOfflinePlayer(targetPlayerName);
        UUID targetUuid = targetPlayer.getUniqueId();
        String actualPlayerName = targetPlayer.getName() != null ? targetPlayer.getName() : targetPlayerName;
        
        // Check if player has played before
        if (!targetPlayer.hasPlayedBefore() && !targetPlayer.isOnline()) {
            sender.sendMessage("§cPlayer '" + targetPlayerName + "' has never joined this server.");
            return true;
        }
        
        // Check if player is currently frozen
        if (!plugin.getFreezeManager().isFrozen(targetUuid)) {
            sender.sendMessage("§c" + actualPlayerName + " is not frozen!");
            return true;
        }
        
        // Get freeze data for logging
        FreezeManager.FreezeData freezeData = plugin.getFreezeManager().getFreezeData(targetUuid);
        String originalStaff = freezeData != null ? freezeData.getStaffName() : "Unknown";
        String originalReason = freezeData != null ? freezeData.getReason() : "Unknown";
        
        // Unfreeze the player
        boolean success = plugin.getFreezeManager().unfreezePlayer(targetUuid, sender.getName());
        
        if (success) {
            // Send confirmation to staff
            String staffMessage = "§a✓ " + actualPlayerName + " has been unfrozen.";
            sender.sendMessage(staffMessage);
            
            // Show original freeze information to the staff member
            sender.sendMessage("§7Originally frozen by: §f" + originalStaff);
            sender.sendMessage("§7Original reason: §f" + originalReason);
            
            // Broadcast to all staff
            Bukkit.getOnlinePlayers().stream()
                .filter(p -> p.hasPermission("kiroguard.notify"))
                .filter(p -> !p.equals(sender)) // Don't send to the sender again
                .forEach(p -> p.sendMessage("§6[STAFF] " + sender.getName() + " unfroze " + actualPlayerName + 
                                           " (originally frozen by " + originalStaff + ")"));
            
        } else {
            sender.sendMessage("§cFailed to unfreeze player. They may not have been frozen.");
        }
        
        return true;
    }
}
