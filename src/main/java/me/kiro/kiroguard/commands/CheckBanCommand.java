package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class CheckBanCommand extends BaseCommand {
    public CheckBanCommand(KiroGuard plugin) { super(plugin, "checkban"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cCheckBan command - Coming soon!");
        return true;
    }
}
