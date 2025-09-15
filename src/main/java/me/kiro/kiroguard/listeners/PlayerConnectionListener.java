package me.kiro.kiroguard.listeners;
import me.kiro.kiroguard.KiroGuard;
import org.bukkit.event.Listener;
public class PlayerConnectionListener implements Listener {
    private final KiroGuard plugin;
    public PlayerConnectionListener(KiroGuard plugin) { this.plugin = plugin; }
}
