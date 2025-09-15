package me.kiro.kiroguard.utils;

import me.kiro.kiroguard.KiroGuard;
import org.bukkit.Bukkit;

/**
 * Enhanced logging utility for KiroGuard
 */
public class Logger {
    
    private static final String PREFIX = "[KiroGuard] ";
    
    public static void info(String message) {
        Bukkit.getLogger().info(PREFIX + message);
    }
    
    public static void warn(String message) {
        Bukkit.getLogger().warning(PREFIX + message);
    }
    
    public static void severe(String message) {
        Bukkit.getLogger().severe(PREFIX + message);
    }
    
    public static void debug(String message) {
        KiroGuard plugin = KiroGuard.getInstance();
        if (plugin != null && plugin.getConfigManager() != null && plugin.getConfigManager().isDebugEnabled()) {
            Bukkit.getLogger().info(PREFIX + "[DEBUG] " + message);
        }
    }
    
    public static void performance(String message, long timeMs) {
        KiroGuard plugin = KiroGuard.getInstance();
        if (plugin != null && plugin.getConfigManager() != null && plugin.getConfigManager().isPerformanceLoggingEnabled()) {
            Bukkit.getLogger().info(PREFIX + "[PERFORMANCE] " + message + " (" + timeMs + "ms)");
        }
    }
}