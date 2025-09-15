package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class MuteCommand extends BaseCommand {
    public MuteCommand(KiroGuard plugin) { super(plugin, "mute"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cMute command - Coming soon!");
        return true;
    }
}
