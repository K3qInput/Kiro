package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public abstract class BaseCommand implements CommandExecutor {
    protected final KiroGuard plugin;
    
    public BaseCommand(KiroGuard plugin, String commandName) {
        this.plugin = plugin;
        plugin.getCommand(commandName).setExecutor(this);
    }
    
    @Override
    public abstract boolean onCommand(CommandSender sender, Command command, String label, String[] args);
}