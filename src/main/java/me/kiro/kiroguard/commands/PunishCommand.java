package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

public class PunishCommand extends BaseCommand {
    public PunishCommand(KiroGuard plugin) {
        super(plugin, "punish");
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§cKiroGuard punishment system - Coming soon!");
        return true;
    }
}