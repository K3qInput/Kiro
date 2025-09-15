package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class TempBanCommand extends BaseCommand {
    public TempBanCommand(KiroGuard plugin) { super(plugin, "tempban"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cTempBan command - Coming soon!");
        return true;
    }
}
