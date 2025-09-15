package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class KiroGuardCommand extends BaseCommand {
    public KiroGuardCommand(KiroGuard plugin) { super(plugin, "kiroguard"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cKiroGuard command - Coming soon!");
        return true;
    }
}
