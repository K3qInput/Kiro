package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class FreezeCommand extends BaseCommand {
    public FreezeCommand(KiroGuard plugin) { super(plugin, "freeze"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cFreeze command - Coming soon!");
        return true;
    }
}
