package me.kiro.kiroguard.managers;

import me.kiro.kiroguard.KiroGuard;

public class BanWaveManager {
    private final KiroGuard plugin;
    
    public BanWaveManager(KiroGuard plugin) {
        this.plugin = plugin;
    }
    
    public void shutdown() {
        // Ban wave cleanup logic would go here
    }
}