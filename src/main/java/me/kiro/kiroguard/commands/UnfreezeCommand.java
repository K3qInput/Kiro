package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class UnfreezeCommand extends BaseCommand {
    public UnfreezeCommand(KiroGuard plugin) { super(plugin, "unfreeze"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cUnfreeze command - Coming soon!");
        return true;
    }
}
