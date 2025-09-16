package me.kiro.kiroguard.managers;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.utils.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class FreezeManager {
    private final KiroGuard plugin;
    private final Set<UUID> frozenPlayers = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Location> frozenLocations = new ConcurrentHashMap<>();
    private final Map<UUID, FreezeData> freezeInfo = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastMoveMessage = new ConcurrentHashMap<>();
    private BukkitRunnable freezeTask;
    
    public FreezeManager(KiroGuard plugin) {
        this.plugin = plugin;
        startFreezeTask();
    }
    
    /**
     * Freeze a player at their current location
     */
    public boolean freezePlayer(UUID playerUuid, String staffName, String reason) {
        Player player = Bukkit.getPlayer(playerUuid);
        if (player == null || !player.isOnline()) {
            return false;
        }
        
        if (frozenPlayers.contains(playerUuid)) {
            return false; // Already frozen
        }
        
        Location currentLocation = player.getLocation();
        frozenPlayers.add(playerUuid);
        frozenLocations.put(playerUuid, currentLocation.clone());
        
        FreezeData freezeData = new FreezeData(staffName, reason, LocalDateTime.now());
        freezeInfo.put(playerUuid, freezeData);
        
        // Send freeze message to player
        player.sendTitle("§c§lFROZEN!", "§7You have been frozen by staff", 10, 100, 10);
        player.sendMessage("§c§l[FREEZE] §cYou have been frozen by " + staffName);
        player.sendMessage("§c§l[FREEZE] §cReason: " + reason);
        player.sendMessage("§c§l[FREEZE] §cPlease wait for a staff member to assist you.");
        player.sendMessage("§c§l[FREEZE] §cDisconnecting will result in a ban!");
        
        Logger.info("Player " + player.getName() + " has been frozen by " + staffName + " for: " + reason);
        return true;
    }
    
    /**
     * Unfreeze a player
     */
    public boolean unfreezePlayer(UUID playerUuid, String staffName) {
        if (!frozenPlayers.contains(playerUuid)) {
            return false; // Not frozen
        }
        
        Player player = Bukkit.getPlayer(playerUuid);
        
        frozenPlayers.remove(playerUuid);
        frozenLocations.remove(playerUuid);
        freezeInfo.remove(playerUuid);
        lastMoveMessage.remove(playerUuid);
        
        if (player != null && player.isOnline()) {
            player.sendTitle("§a§lUNFROZEN!", "§7You have been unfrozen", 10, 60, 10);
            player.sendMessage("§a§l[FREEZE] §aYou have been unfrozen by " + staffName);
            player.sendMessage("§a§l[FREEZE] §aYou may now move freely.");
        }
        
        Logger.info("Player " + (player != null ? player.getName() : playerUuid.toString()) + " has been unfrozen by " + staffName);
        return true;
    }
    
    /**
     * Check if a player is frozen
     */
    public boolean isFrozen(UUID playerUuid) {
        return frozenPlayers.contains(playerUuid);
    }
    
    /**
     * Get the location where a player was frozen
     */
    public Location getFrozenLocation(UUID playerUuid) {
        return frozenLocations.get(playerUuid);
    }
    
    /**
     * Get freeze information for a player
     */
    public FreezeData getFreezeData(UUID playerUuid) {
        return freezeInfo.get(playerUuid);
    }
    
    /**
     * Get all frozen players
     */
    public Set<UUID> getFrozenPlayers() {
        return new HashSet<>(frozenPlayers);
    }
    
    /**
     * Handle player disconnect - auto-ban if they disconnect while frozen
     */
    public void handlePlayerDisconnect(UUID playerUuid, String playerName) {
        if (frozenPlayers.contains(playerUuid)) {
            FreezeData freezeData = freezeInfo.get(playerUuid);
            String staffName = freezeData != null ? freezeData.getStaffName() : "Unknown";
            
            // Auto-ban for freeze evasion
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                try {
                    plugin.getPunishmentManager().banPlayer(
                        playerName, playerUuid, "SYSTEM", null,
                        "Disconnected while frozen by " + staffName + " - Freeze Evasion",
                        null, // Permanent ban
                        false, // Not silent
                        null, // No template
                        false // Not IP ban
                    );
                    
                    Logger.info("Auto-banned " + playerName + " for disconnecting while frozen by " + staffName);
                } catch (Exception e) {
                    Logger.severe("Failed to auto-ban frozen player " + playerName + ": " + e.getMessage());
                }
            });
            
            // Remove from freeze tracking
            frozenPlayers.remove(playerUuid);
            frozenLocations.remove(playerUuid);
            freezeInfo.remove(playerUuid);
        }
    }
    
    /**
     * Start the freeze monitoring task
     */
    private void startFreezeTask() {
        freezeTask = new BukkitRunnable() {
            @Override
            public void run() {
                for (UUID frozenUuid : frozenPlayers) {
                    Player player = Bukkit.getPlayer(frozenUuid);
                    if (player != null && player.isOnline()) {
                        Location frozenLoc = frozenLocations.get(frozenUuid);
                        if (frozenLoc != null) {
                            Location currentLoc = player.getLocation();
                            
                            // Check if player has moved from frozen location
                            if (currentLoc.distance(frozenLoc) > 0.1) {
                                // Teleport back to frozen location
                                player.teleport(frozenLoc);
                                
                                // Rate limit movement messages (once every 3 seconds)
                                long now = System.currentTimeMillis();
                                Long lastMessage = lastMoveMessage.get(frozenUuid);
                                if (lastMessage == null || now - lastMessage > 3000) {
                                    player.sendMessage("§c§l[FREEZE] §cYou cannot move while frozen!");
                                    lastMoveMessage.put(frozenUuid, now);
                                }
                            }
                        }
                    } else {
                        // Player is offline, remove from tracking
                        frozenPlayers.remove(frozenUuid);
                        frozenLocations.remove(frozenUuid);
                        freezeInfo.remove(frozenUuid);
                        lastMoveMessage.remove(frozenUuid);
                    }
                }
            }
        };
        
        // Run every 2 ticks (0.1 seconds) for responsive freeze enforcement
        freezeTask.runTaskTimer(plugin, 0L, 2L);
    }
    
    public void shutdown() {
        if (freezeTask != null && !freezeTask.isCancelled()) {
            freezeTask.cancel();
        }
        
        // Unfreeze all players on shutdown
        for (UUID frozenUuid : new HashSet<>(frozenPlayers)) {
            Player player = Bukkit.getPlayer(frozenUuid);
            if (player != null && player.isOnline()) {
                player.sendMessage("§a§l[FREEZE] §aYou have been unfrozen due to server shutdown.");
            }
        }
        
        frozenPlayers.clear();
        frozenLocations.clear();
        freezeInfo.clear();
        lastMoveMessage.clear();
        
        Logger.info("FreezeManager shutdown completed");
    }
    
    /**
     * Inner class to store freeze information
     */
    public static class FreezeData {
        private final String staffName;
        private final String reason;
        private final LocalDateTime frozenAt;
        
        public FreezeData(String staffName, String reason, LocalDateTime frozenAt) {
            this.staffName = staffName;
            this.reason = reason;
            this.frozenAt = frozenAt;
        }
        
        public String getStaffName() { return staffName; }
        public String getReason() { return reason; }
        public LocalDateTime getFrozenAt() { return frozenAt; }
    }
}