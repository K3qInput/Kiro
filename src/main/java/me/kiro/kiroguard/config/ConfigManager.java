package me.kiro.kiroguard.config;

import me.kiro.kiroguard.KiroGuard;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;

public class ConfigManager {
    private final KiroGuard plugin;
    private FileConfiguration config;
    
    public ConfigManager(KiroGuard plugin) {
        this.plugin = plugin;
    }
    
    public void loadConfigs() {
        // Save default config if not exists
        if (!new File(plugin.getDataFolder(), "config.yml").exists()) {
            plugin.saveDefaultConfig();
        }
        
        plugin.reloadConfig();
        config = plugin.getConfig();
    }
    
    public void reloadConfigs() {
        plugin.reloadConfig();
        config = plugin.getConfig();
    }
    
    public boolean isMetricsEnabled() {
        return config.getBoolean("features.metrics", true);
    }
    
    public boolean isDebugEnabled() {
        return config.getBoolean("debug.enabled", false);
    }
    
    public boolean isPerformanceLoggingEnabled() {
        return config.getBoolean("debug.log_performance_metrics", false);
    }
    
    public boolean isDiscordEnabled() {
        return config.getBoolean("integrations.discord.enabled", false);
    }
    
    public String getDatabaseType() {
        return config.getString("database.type", "sqlite");
    }
}