package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class StatsCommand extends BaseCommand {
    public StatsCommand(KiroGuard plugin) { super(plugin, "stats"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cStats command - Coming soon!");
        return true;
    }
}
