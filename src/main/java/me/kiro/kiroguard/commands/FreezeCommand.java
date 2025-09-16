package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.managers.FreezeManager;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class FreezeCommand extends BaseCommand {
    
    public FreezeCommand(KiroGuard plugin) { 
        super(plugin, "freeze"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.freeze")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        // Check arguments - minimum: /freeze <player> [reason]
        if (args.length < 1) {
            sender.sendMessage("§cUsage: /freeze <player> [reason]");
            return true;
        }
        
        String targetPlayerName = args[0];
        
        // Parse reason (optional)
        List<String> reasonParts = new ArrayList<>();
        for (int i = 1; i < args.length; i++) {
            reasonParts.add(args[i]);
        }
        
        String reason = reasonParts.isEmpty() ? "Frozen for investigation" : String.join(" ", reasonParts);
        
        // Validate reason length from config
        int maxReasonLength = plugin.getConfig().getInt("punishment.reasons.max_reason_length", 200);
        if (reason.length() > maxReasonLength) {
            sender.sendMessage("§cReason cannot exceed " + maxReasonLength + " characters.");
            return true;
        }
        
        // Resolve target player
        OfflinePlayer targetPlayer = Bukkit.getOfflinePlayer(targetPlayerName);
        UUID targetUuid = targetPlayer.getUniqueId();
        String actualPlayerName = targetPlayer.getName() != null ? targetPlayer.getName() : targetPlayerName;
        
        // Check if player is online
        if (!targetPlayer.isOnline()) {
            sender.sendMessage("§cPlayer '" + targetPlayerName + "' is not online.");
            return true;
        }
        
        // Check if sender is trying to freeze themselves
        if (sender instanceof Player && ((Player) sender).getUniqueId().equals(targetUuid)) {
            sender.sendMessage("§cYou cannot freeze yourself!");
            return true;
        }
        
        // Check if target has bypass permission
        Player onlineTarget = targetPlayer.getPlayer();
        if (onlineTarget.hasPermission("kiroguard.bypass")) {
            // Check if staff can override bypass
            if (!sender.hasPermission("kiroguard.bypass.override")) {
                sender.sendMessage("§cYou cannot freeze " + actualPlayerName + " - they have bypass permission.");
                return true;
            }
        }
        
        // Check if player is already frozen
        if (plugin.getFreezeManager().isFrozen(targetUuid)) {
            sender.sendMessage("§c" + actualPlayerName + " is already frozen!");
            return true;
        }
        
        // Freeze the player
        boolean success = plugin.getFreezeManager().freezePlayer(targetUuid, sender.getName(), reason);
        
        if (success) {
            // Send confirmation to staff
            String staffMessage = "§a✓ " + actualPlayerName + " has been frozen.";
            sender.sendMessage(staffMessage);
            
            // Broadcast to all staff (not silent like other punishments)
            Bukkit.getOnlinePlayers().stream()
                .filter(p -> p.hasPermission("kiroguard.notify"))
                .filter(p -> !p.equals(sender)) // Don't send to the sender again
                .forEach(p -> p.sendMessage("§6[STAFF] " + sender.getName() + " froze " + actualPlayerName));
            
        } else {
            sender.sendMessage("§cFailed to freeze player. They may not be online.");
        }
        
        return true;
    }
}
