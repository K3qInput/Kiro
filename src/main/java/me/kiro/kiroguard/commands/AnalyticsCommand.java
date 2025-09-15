package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class AnalyticsCommand extends BaseCommand {
    public AnalyticsCommand(KiroGuard plugin) { super(plugin, "analytics"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cAnalytics command - Coming soon!");
        return true;
    }
}
