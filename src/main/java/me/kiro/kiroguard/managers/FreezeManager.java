package me.kiro.kiroguard.managers;

import me.kiro.kiroguard.KiroGuard;

public class FreezeManager {
    private final KiroGuard plugin;
    
    public FreezeManager(KiroGuard plugin) {
        this.plugin = plugin;
    }
    
    public void shutdown() {
        // Freeze cleanup logic would go here
    }
}