package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class WarnCommand extends BaseCommand {
    public WarnCommand(KiroGuard plugin) { super(plugin, "warn"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cWarn command - Coming soon!");
        return true;
    }
}
