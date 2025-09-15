package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class AppealCommand extends BaseCommand {
    public AppealCommand(KiroGuard plugin) { super(plugin, "appeal"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cAppeal command - Coming soon!");
        return true;
    }
}
