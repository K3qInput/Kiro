package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class UnmuteCommand extends BaseCommand {
    public UnmuteCommand(KiroGuard plugin) { super(plugin, "unmute"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cUnmute command - Coming soon!");
        return true;
    }
}
