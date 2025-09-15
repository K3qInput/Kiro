package me.kiro.kiroguard.managers;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.models.Ban;
import me.kiro.kiroguard.models.Mute;
import me.kiro.kiroguard.utils.Logger;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class CacheManager {
    private final KiroGuard plugin;
    private final Map<UUID, Ban> banCache = new ConcurrentHashMap<>();
    private final Map<UUID, Mute> muteCache = new ConcurrentHashMap<>();
    private final Map<String, Object> generalCache = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleanupScheduler;
    
    public CacheManager(KiroGuard plugin) {
        this.plugin = plugin;
        this.cleanupScheduler = Executors.newSingleThreadScheduledExecutor();
        
        // Start cleanup task every 5 minutes
        cleanupScheduler.scheduleAtFixedRate(this::cleanupExpiredEntries, 5, 5, TimeUnit.MINUTES);
        
        Logger.info("CacheManager initialized with automatic cleanup");
    }
    
    /**
     * Cache a ban for quick lookup
     */
    public void cacheBan(UUID playerUuid, Ban ban) {
        if (ban != null && ban.isActive()) {
            banCache.put(playerUuid, ban);
        } else {
            banCache.remove(playerUuid);
        }
    }
    
    /**
     * Get cached ban
     */
    public Ban getCachedBan(UUID playerUuid) {
        Ban ban = banCache.get(playerUuid);
        if (ban != null && (!ban.isActive() || (ban.isTemporary() && ban.getExpiresAt().isBefore(LocalDateTime.now())))) {
            banCache.remove(playerUuid);
            return null;
        }
        return ban;
    }
    
    /**
     * Cache a mute for quick lookup
     */
    public void cacheMute(UUID playerUuid, Mute mute) {
        if (mute != null && mute.isActive()) {
            muteCache.put(playerUuid, mute);
        } else {
            muteCache.remove(playerUuid);
        }
    }
    
    /**
     * Get cached mute
     */
    public Mute getCachedMute(UUID playerUuid) {
        Mute mute = muteCache.get(playerUuid);
        if (mute != null && (!mute.isActive() || (mute.isTemporary() && mute.getExpiresAt().isBefore(LocalDateTime.now())))) {
            muteCache.remove(playerUuid);
            return null;
        }
        return mute;
    }
    
    /**
     * Cache general data with key
     */
    public void cache(String key, Object value, long ttlMinutes) {
        CacheEntry entry = new CacheEntry(value, LocalDateTime.now().plusMinutes(ttlMinutes));
        generalCache.put(key, entry);
    }
    
    /**
     * Get cached data
     */
    @SuppressWarnings("unchecked")
    public <T> T getCached(String key, Class<T> type) {
        Object obj = generalCache.get(key);
        if (obj instanceof CacheEntry) {
            CacheEntry entry = (CacheEntry) obj;
            if (entry.expiresAt.isAfter(LocalDateTime.now())) {
                return type.cast(entry.value);
            } else {
                generalCache.remove(key);
            }
        }
        return null;
    }
    
    /**
     * Remove from cache
     */
    public void evict(String key) {
        generalCache.remove(key);
    }
    
    /**
     * Clear player from all caches
     */
    public void evictPlayer(UUID playerUuid) {
        banCache.remove(playerUuid);
        muteCache.remove(playerUuid);
    }
    
    /**
     * Get cache statistics
     */
    public String getCacheStats() {
        return String.format("Bans: %d, Mutes: %d, General: %d", 
                           banCache.size(), muteCache.size(), generalCache.size());
    }
    
    /**
     * Clean up expired cache entries
     */
    private void cleanupExpiredEntries() {
        try {
            LocalDateTime now = LocalDateTime.now();
            int cleaned = 0;
            
            // Clean expired bans
            banCache.entrySet().removeIf(entry -> {
                Ban ban = entry.getValue();
                return !ban.isActive() || (ban.isTemporary() && ban.getExpiresAt().isBefore(now));
            });
            
            // Clean expired mutes
            muteCache.entrySet().removeIf(entry -> {
                Mute mute = entry.getValue();
                return !mute.isActive() || (mute.isTemporary() && mute.getExpiresAt().isBefore(now));
            });
            
            // Clean expired general cache entries
            final int[] cleanedRef = {cleaned}; // Make effectively final for lambda
            generalCache.entrySet().removeIf(entry -> {
                if (entry.getValue() instanceof CacheEntry) {
                    CacheEntry cacheEntry = (CacheEntry) entry.getValue();
                    if (cacheEntry.expiresAt.isBefore(now)) {
                        cleanedRef[0]++;
                        return true;
                    }
                }
                return false;
            });
            cleaned = cleanedRef[0];
            
            if (cleaned > 0) {
                Logger.debug("Cleaned " + cleaned + " expired cache entries");
            }
            
        } catch (Exception e) {
            Logger.severe("Error during cache cleanup: " + e.getMessage());
        }
    }
    
    public void shutdown() {
        if (cleanupScheduler != null && !cleanupScheduler.isShutdown()) {
            cleanupScheduler.shutdown();
            try {
                if (!cleanupScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                    cleanupScheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                cleanupScheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        
        banCache.clear();
        muteCache.clear();
        generalCache.clear();
        
        Logger.info("CacheManager shutdown complete");
    }
    
    /**
     * Internal cache entry class
     */
    private static class CacheEntry {
        final Object value;
        final LocalDateTime expiresAt;
        
        CacheEntry(Object value, LocalDateTime expiresAt) {
            this.value = value;
            this.expiresAt = expiresAt;
        }
    }
}