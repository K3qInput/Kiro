package me.kiro.kiroguard.commands;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
public class BanWaveCommand extends BaseCommand {
    public BanWaveCommand(KiroGuard plugin) { super(plugin, "banwave"); }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cBanWave command - Coming soon!");
        return true;
    }
}
