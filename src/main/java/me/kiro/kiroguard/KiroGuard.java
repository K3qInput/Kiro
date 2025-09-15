package me.kiro.kiroguard;

import me.kiro.kiroguard.config.ConfigManager;
import me.kiro.kiroguard.database.DatabaseManager;
import me.kiro.kiroguard.managers.*;
import me.kiro.kiroguard.commands.*;
import me.kiro.kiroguard.listeners.*;
import me.kiro.kiroguard.integrations.DiscordIntegration;
import me.kiro.kiroguard.integrations.PlaceholderAPIIntegration;
import me.kiro.kiroguard.api.KiroGuardAPI;
import me.kiro.kiroguard.utils.Logger;
import org.bukkit.plugin.java.JavaPlugin;
import org.bstats.bukkit.Metrics;
// import com.tcoded.folialib.FoliaLib; // Temporarily removed for build compatibility
import java.io.File;
import java.util.concurrent.CompletableFuture;

/**
 * KiroGuard - Advanced Punishment System
 * 
 * An enhanced and modernized version of the WeGuardian plugin
 * with improved features, better performance, and modern architecture.
 * 
 * @author Kiro
 * @version 2.0
 */
public final class KiroGuard extends JavaPlugin {
    
    private static KiroGuard instance;
    // private FoliaLib foliaLib; // Temporarily removed for build compatibility
    
    // Core Managers
    private ConfigManager configManager;
    private DatabaseManager databaseManager;
    private PunishmentManager punishmentManager;
    private MenuManager menuManager;
    private PlayerManager playerManager;
    private CacheManager cacheManager;
    private AnalyticsManager analyticsManager;
    private AppealManager appealManager;
    private BanWaveManager banWaveManager;
    private FreezeManager freezeManager;
    
    // Integrations
    private DiscordIntegration discordIntegration;
    private PlaceholderAPIIntegration placeholderIntegration;
    
    // API
    private KiroGuardAPI api;
    
    // Metrics
    private Metrics metrics;
    
    @Override
    public void onLoad() {
        instance = this;
        Logger.info("Loading KiroGuard v" + getDescription().getVersion());
        
        // FoliaLib initialization temporarily removed for build compatibility
        
        Logger.info("KiroGuard loaded successfully!");
    }
    
    @Override
    public void onEnable() {
        long startTime = System.currentTimeMillis();
        Logger.info("Enabling KiroGuard...");
        
        try {
            // Initialize core components
            if (!initializeCore()) {
                Logger.severe("Failed to initialize core components!");
                getServer().getPluginManager().disablePlugin(this);
                return;
            }
            
            // Initialize database
            if (!initializeDatabase()) {
                Logger.severe("Failed to initialize database!");
                getServer().getPluginManager().disablePlugin(this);
                return;
            }
            
            // Initialize managers
            initializeManagers();
            
            // Register commands
            registerCommands();
            
            // Register listeners
            registerListeners();
            
            // Initialize integrations
            initializeIntegrations();
            
            // Initialize API
            api = new KiroGuardAPI(this);
            
            // Initialize metrics
            if (configManager.isMetricsEnabled()) {
                metrics = new Metrics(this, 123456); // Replace with actual bStats ID
                Logger.info("Metrics initialized");
            }
            
            long loadTime = System.currentTimeMillis() - startTime;
            Logger.info("KiroGuard v" + getDescription().getVersion() + " enabled successfully! (" + loadTime + "ms)");
            
        } catch (Exception e) {
            Logger.severe("Failed to enable KiroGuard: " + e.getMessage());
            e.printStackTrace();
            getServer().getPluginManager().disablePlugin(this);
        }
    }
    
    @Override
    public void onDisable() {
        Logger.info("Disabling KiroGuard...");
        
        try {
            // Shutdown managers
            if (banWaveManager != null) banWaveManager.shutdown();
            if (freezeManager != null) freezeManager.shutdown();
            if (analyticsManager != null) analyticsManager.shutdown();
            if (cacheManager != null) cacheManager.shutdown();
            if (databaseManager != null) databaseManager.shutdown();
            
            // Shutdown integrations
            if (discordIntegration != null) discordIntegration.shutdown();
            
            Logger.info("KiroGuard disabled successfully!");
            
        } catch (Exception e) {
            Logger.severe("Error during plugin shutdown: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    private boolean initializeCore() {
        try {
            // Create plugin directory if it doesn't exist
            if (!getDataFolder().exists()) {
                getDataFolder().mkdirs();
            }
            
            // Initialize configuration
            configManager = new ConfigManager(this);
            configManager.loadConfigs();
            
            Logger.info("Core components initialized");
            return true;
            
        } catch (Exception e) {
            Logger.severe("Failed to initialize core: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    private boolean initializeDatabase() {
        try {
            databaseManager = new DatabaseManager(this);
            CompletableFuture<Boolean> initFuture = databaseManager.initialize();
            
            // Wait for database initialization (with timeout)
            Boolean result = initFuture.get(30, java.util.concurrent.TimeUnit.SECONDS);
            
            if (result) {
                Logger.info("Database initialized successfully");
                return true;
            } else {
                Logger.severe("Database initialization failed");
                return false;
            }
            
        } catch (Exception e) {
            Logger.severe("Failed to initialize database: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    private void initializeManagers() {
        // Initialize cache manager first
        cacheManager = new CacheManager(this);
        
        // Initialize other managers
        playerManager = new PlayerManager(this);
        punishmentManager = new PunishmentManager(this);
        menuManager = new MenuManager(this);
        analyticsManager = new AnalyticsManager(this);
        appealManager = new AppealManager(this);
        banWaveManager = new BanWaveManager(this);
        freezeManager = new FreezeManager(this);
        
        Logger.info("Managers initialized");
    }
    
    private void registerCommands() {
        // Register all commands
        new PunishCommand(this);
        new BanCommand(this);
        new TempBanCommand(this);
        new MuteCommand(this);
        new TempMuteCommand(this);
        new KickCommand(this);
        new WarnCommand(this);
        new UnbanCommand(this);
        new UnmuteCommand(this);
        new HistoryCommand(this);
        new CheckBanCommand(this);
        new NotesCommand(this);
        new StatsCommand(this);
        new KiroGuardCommand(this);
        new FreezeCommand(this);
        new UnfreezeCommand(this);
        new BanWaveCommand(this);
        new AppealCommand(this);
        new AnalyticsCommand(this);
        new AltsCommand(this);
        
        Logger.info("Commands registered");
    }
    
    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new PlayerConnectionListener(this), this);
        getServer().getPluginManager().registerEvents(new ChatListener(this), this);
        getServer().getPluginManager().registerEvents(new MenuListener(this), this);
        getServer().getPluginManager().registerEvents(new FreezeListener(this), this);
        
        Logger.info("Listeners registered");
    }
    
    private void initializeIntegrations() {
        // Discord Integration
        if (configManager.isDiscordEnabled()) {
            discordIntegration = new DiscordIntegration(this);
            discordIntegration.initialize();
        }
        
        // PlaceholderAPI Integration
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            placeholderIntegration = new PlaceholderAPIIntegration(this);
            placeholderIntegration.register();
            Logger.info("PlaceholderAPI integration enabled");
        }
        
        Logger.info("Integrations initialized");
    }
    
    public void reload() {
        Logger.info("Reloading KiroGuard...");
        
        try {
            // Reload configuration
            configManager.reloadConfigs();
            
            // Reload managers
            menuManager.reload();
            if (discordIntegration != null) {
                discordIntegration.reload();
            }
            
            Logger.info("KiroGuard reloaded successfully!");
            
        } catch (Exception e) {
            Logger.severe("Failed to reload KiroGuard: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    // Getters
    public static KiroGuard getInstance() {
        return instance;
    }
    
    // public FoliaLib getFoliaLib() {
    //     return foliaLib;
    // }
    
    public ConfigManager getConfigManager() {
        return configManager;
    }
    
    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }
    
    public PunishmentManager getPunishmentManager() {
        return punishmentManager;
    }
    
    public MenuManager getMenuManager() {
        return menuManager;
    }
    
    public PlayerManager getPlayerManager() {
        return playerManager;
    }
    
    public CacheManager getCacheManager() {
        return cacheManager;
    }
    
    public AnalyticsManager getAnalyticsManager() {
        return analyticsManager;
    }
    
    public AppealManager getAppealManager() {
        return appealManager;
    }
    
    public BanWaveManager getBanWaveManager() {
        return banWaveManager;
    }
    
    public FreezeManager getFreezeManager() {
        return freezeManager;
    }
    
    public DiscordIntegration getDiscordIntegration() {
        return discordIntegration;
    }
    
    public PlaceholderAPIIntegration getPlaceholderIntegration() {
        return placeholderIntegration;
    }
    
    public KiroGuardAPI getAPI() {
        return api;
    }
}