package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class BanCommand extends BaseCommand {
    public BanCommand(KiroGuard plugin) { super(plugin, "ban"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cBan command - Coming soon!");
        return true;
    }
}
