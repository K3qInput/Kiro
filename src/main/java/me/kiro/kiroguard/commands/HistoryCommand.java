package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class HistoryCommand extends BaseCommand {
    public HistoryCommand(KiroGuard plugin) { super(plugin, "history"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cHistory command - Coming soon!");
        return true;
    }
}
