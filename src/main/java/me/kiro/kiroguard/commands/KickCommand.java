package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class KickCommand extends BaseCommand {
    public KickCommand(KiroGuard plugin) { super(plugin, "kick"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cKick command - Coming soon!");
        return true;
    }
}
