package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

public class AnalyticsCommand extends BaseCommand {
    
    public AnalyticsCommand(KiroGuard plugin) { 
        super(plugin, "analytics"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.analytics")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        // Get analytics data asynchronously, then display on main thread
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                // Fetch data from manager (sync database calls)
                int totalPunishments = plugin.getAnalyticsManager().getTotalPunishments();
                int activePunishments = plugin.getAnalyticsManager().getActivePunishments();
                int uniquePlayers = plugin.getAnalyticsManager().getUniquePunishedPlayers();
                String topStaff = plugin.getAnalyticsManager().getTopStaffMember();
                
                // Switch back to main thread for messaging
                Bukkit.getScheduler().runTask(plugin, () -> {
                    sender.sendMessage("§6=== KiroGuard Analytics ===");
                    sender.sendMessage("§7Server analytics and statistics");
                    sender.sendMessage("§eTotal Punishments: §f" + totalPunishments);
                    sender.sendMessage("§eActive Punishments: §f" + activePunishments);
                    sender.sendMessage("§eUnique Players Punished: §f" + uniquePlayers);
                    sender.sendMessage("§eTop Staff Member: §f" + topStaff);
                });
                
            } catch (Exception e) {
                Bukkit.getScheduler().runTask(plugin, () -> 
                    sender.sendMessage("§cFailed to retrieve analytics data. Check console for errors.")
                );
            }
        });
        
        return true;
    }
}