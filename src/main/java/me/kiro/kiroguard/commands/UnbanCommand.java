package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class UnbanCommand extends BaseCommand {
    public UnbanCommand(KiroGuard plugin) { super(plugin, "unban"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cUnban command - Coming soon!");
        return true;
    }
}
