package me.kiro.kiroguard.managers;

import me.kiro.kiroguard.KiroGuard;

public class CacheManager {
    private final KiroGuard plugin;
    
    public CacheManager(KiroGuard plugin) {
        this.plugin = plugin;
    }
    
    public void shutdown() {
        // Cache cleanup logic would go here
    }
}