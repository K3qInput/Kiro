package me.kiro.kiroguard.managers;

import me.kiro.kiroguard.KiroGuard;

public class AnalyticsManager {
    private final KiroGuard plugin;
    
    public AnalyticsManager(KiroGuard plugin) {
        this.plugin = plugin;
    }
    
    public void shutdown() {
        // Analytics cleanup logic would go here
    }
}