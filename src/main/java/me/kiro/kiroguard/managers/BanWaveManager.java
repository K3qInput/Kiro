package me.kiro.kiroguard.managers;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.commands.BanWaveCommand;
import me.kiro.kiroguard.utils.Logger;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public class BanWaveManager {
    private final KiroGuard plugin;
    
    public BanWaveManager(KiroGuard plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Create a new ban wave
     */
    public CompletableFuture<Boolean> createBanWave(String name, String staffName, UUID staffUuid, String reason, List<String> playerNames) {
        return CompletableFuture.supplyAsync(() -> {
            // Resolve player UUIDs using database lookup to avoid main thread blocking
            List<PlayerData> players = resolvePlayersFromDatabase(playerNames);
            try (Connection conn = plugin.getDatabaseManager().getConnection()) {
                // Check if ban wave already exists
                try (PreparedStatement checkStmt = conn.prepareStatement("SELECT COUNT(*) FROM kiroguard_banwaves WHERE name = ?")) {
                    checkStmt.setString(1, name);
                    ResultSet rs = checkStmt.executeQuery();
                    if (rs.next() && rs.getInt(1) > 0) {
                        return false; // Already exists
                    }
                }
                
                // Create the ban wave
                try (PreparedStatement stmt = conn.prepareStatement(
                    "INSERT INTO kiroguard_banwaves (name, staff_name, staff_uuid, reason, created_at, executed) VALUES (?, ?, ?, ?, ?, ?)")) {
                    stmt.setString(1, name);
                    stmt.setString(2, staffName);
                    stmt.setString(3, staffUuid != null ? staffUuid.toString() : null);
                    stmt.setString(4, reason);
                    stmt.setTimestamp(5, java.sql.Timestamp.valueOf(LocalDateTime.now()));
                    stmt.setInt(6, 0); // 0 = false for database compatibility
                    stmt.executeUpdate();
                }
                
                // Add players to the ban wave
                if (!players.isEmpty()) {
                    addPlayersInternal(conn, name, players);
                }
                
                return true;
                
            } catch (Exception e) {
                Logger.severe("Failed to create ban wave: " + e.getMessage());
                return false;
            }
        });
    }
    
    /**
     * Add players to an existing ban wave
     */
    public CompletableFuture<Integer> addPlayersToBanWave(String name, List<String> playerNames) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = plugin.getDatabaseManager().getConnection()) {
                // Resolve player UUIDs using database lookup to avoid threading issues
                List<PlayerData> players = resolvePlayersFromDatabase(playerNames);
                return addPlayersInternal(conn, name, players);
            } catch (Exception e) {
                Logger.severe("Failed to add players to ban wave: " + e.getMessage());
                return 0;
            }
        });
    }
    
    private int addPlayersInternal(Connection conn, String name, List<PlayerData> players) throws Exception {
        int added = 0;
        try (PreparedStatement stmt = conn.prepareStatement(
            "INSERT INTO kiroguard_banwave_players (banwave_name, player_name, player_uuid) VALUES (?, ?, ?)")) {
            
            // Execute per-row inserts with proper duplicate handling
            for (PlayerData player : players) {
                try {
                    stmt.setString(1, name);
                    stmt.setString(2, player.name);
                    // Store NULL for UUID if not resolved yet - will be resolved at execution time
                    stmt.setString(3, player.uuid != null ? player.uuid.toString() : null);
                    stmt.executeUpdate();
                    added++;
                } catch (java.sql.SQLException e) {
                    // Check if this is a constraint violation (duplicate entry)
                    String sqlState = e.getSQLState();
                    String message = e.getMessage().toLowerCase();
                    
                    if ("23000".equals(sqlState) || message.contains("unique") || message.contains("duplicate") || message.contains("constraint")) {
                        // Skip duplicate entries silently for portability
                        Logger.debug("Skipping duplicate player in ban wave: " + player.name);
                    } else {
                        // Handle other SQL exceptions but continue processing
                        Logger.severe("Failed to add player " + player.name + " to ban wave: " + e.getMessage());
                    }
                } catch (Exception e) {
                    // Handle non-SQL exceptions
                    Logger.severe("Failed to add player " + player.name + " to ban wave: " + e.getMessage());
                }
            }
        }
        return added;
    }
    
    /**
     * Remove players from a ban wave
     */
    public CompletableFuture<Integer> removePlayersFromBanWave(String name, List<String> players) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = plugin.getDatabaseManager().getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                     "DELETE FROM kiroguard_banwave_players WHERE banwave_name = ? AND LOWER(player_name) = LOWER(?)")) {
                
                int removed = 0;
                for (String playerName : players) {
                    stmt.setString(1, name);
                    stmt.setString(2, playerName);
                    removed += stmt.executeUpdate();
                }
                return removed;
                
            } catch (Exception e) {
                Logger.severe("Failed to remove players from ban wave: " + e.getMessage());
                return 0;
            }
        });
    }
    
    /**
     * Execute a ban wave
     */
    public CompletableFuture<BanWaveCommand.BanWaveResult> executeBanWave(String name, String executorName, UUID executorUuid) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = plugin.getDatabaseManager().getConnection()) {
                // Get ban wave info
                String reason = null;
                try (PreparedStatement stmt = conn.prepareStatement("SELECT reason FROM kiroguard_banwaves WHERE name = ? AND executed = 0")) {
                    stmt.setString(1, name);
                    ResultSet rs = stmt.executeQuery();
                    if (rs.next()) {
                        reason = rs.getString("reason");
                    } else {
                        return new BanWaveCommand.BanWaveResult(false, 0, new ArrayList<>());
                    }
                }
                
                // Get players in ban wave and resolve any missing UUIDs
                List<PlayerBanData> banData = new ArrayList<>();
                try (PreparedStatement stmt = conn.prepareStatement("SELECT player_name, player_uuid FROM kiroguard_banwave_players WHERE banwave_name = ?")) {
                    stmt.setString(1, name);
                    ResultSet rs = stmt.executeQuery();
                    while (rs.next()) {
                        String playerName = rs.getString("player_name");
                        String uuidStr = rs.getString("player_uuid");
                        UUID playerUuid = null;
                        
                        if (uuidStr != null && !uuidStr.isEmpty()) {
                            try {
                                playerUuid = UUID.fromString(uuidStr);
                            } catch (IllegalArgumentException e) {
                                Logger.severe("Invalid UUID for player " + playerName + ": " + uuidStr);
                            }
                        }
                        
                        // Add player to ban data - we'll resolve UUID if needed
                        banData.add(new PlayerBanData(playerName, playerUuid));
                    }
                }
                
                // Execute bans
                int bannedCount = 0;
                List<String> failedPlayers = new ArrayList<>();
                final String finalReason = reason;
                
                for (PlayerBanData player : banData) {
                    try {
                        UUID targetUuid = player.uuid;
                        
                        // If UUID is null, resolve it on main thread before banning
                        if (targetUuid == null) {
                            try {
                                java.util.concurrent.Future<UUID> uuidFuture = Bukkit.getScheduler().callSyncMethod(plugin, () -> {
                                    OfflinePlayer resolvedPlayer = Bukkit.getOfflinePlayer(player.name);
                                    return resolvedPlayer != null ? resolvedPlayer.getUniqueId() : null;
                                });
                                
                                targetUuid = uuidFuture.get(); // Blocks async thread only
                                
                                if (targetUuid == null) {
                                    failedPlayers.add(player.name);
                                    Logger.severe("Failed to resolve UUID for " + player.name);
                                    continue;
                                }
                                
                                Logger.info("Resolved UUID for " + player.name + ": " + targetUuid);
                                
                            } catch (InterruptedException ie) {
                                Thread.currentThread().interrupt();
                                failedPlayers.add(player.name);
                                Logger.severe("UUID resolution interrupted for " + player.name);
                                continue;
                            } catch (java.util.concurrent.ExecutionException ee) {
                                failedPlayers.add(player.name);
                                Logger.severe("UUID resolution failed for " + player.name + ": " + ee.getMessage());
                                continue;
                            }
                        }
                        
                        // Create ban using punishment manager and wait for result
                        CompletableFuture<?> banFuture = plugin.getPunishmentManager().banPlayer(
                            player.name, targetUuid, executorName, executorUuid, 
                            finalReason, null, false, null, false);
                        
                        Object ban = banFuture.join(); // Wait for completion
                        
                        if (ban != null) {
                            // Ban was successful
                            bannedCount++;
                            
                            // Kick player if online (on main thread)
                            final UUID finalTargetUuid = targetUuid;
                            Bukkit.getScheduler().runTask(plugin, () -> {
                                OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(finalTargetUuid);
                                if (offlinePlayer.isOnline() && offlinePlayer.getPlayer() != null) {
                                    offlinePlayer.getPlayer().kickPlayer("§cYou have been banned as part of a ban wave!\n§7Reason: " + finalReason);
                                }
                            });
                        } else {
                            // Ban failed
                            failedPlayers.add(player.name);
                            Logger.severe("Ban failed for " + player.name + " - punishment manager returned null");
                        }
                        
                    } catch (Exception e) {
                        failedPlayers.add(player.name);
                        Logger.severe("Failed to ban " + player.name + " in ban wave: " + e.getMessage());
                    }
                }
                
                // Mark ban wave as executed
                try (PreparedStatement stmt = conn.prepareStatement("UPDATE kiroguard_banwaves SET executed = ?, executed_at = ? WHERE name = ?")) {
                    stmt.setInt(1, 1); // 1 = true for database compatibility
                    stmt.setTimestamp(2, java.sql.Timestamp.valueOf(LocalDateTime.now()));
                    stmt.setString(3, name);
                    stmt.executeUpdate();
                }
                
                return new BanWaveCommand.BanWaveResult(true, bannedCount, failedPlayers);
                
            } catch (Exception e) {
                Logger.severe("Failed to execute ban wave: " + e.getMessage());
                return new BanWaveCommand.BanWaveResult(false, 0, new ArrayList<>());
            }
        });
    }
    
    /**
     * Get all ban waves
     */
    public CompletableFuture<List<BanWaveCommand.BanWaveInfo>> getAllBanWaves() {
        return CompletableFuture.supplyAsync(() -> {
            List<BanWaveCommand.BanWaveInfo> banWaves = new ArrayList<>();
            try (Connection conn = plugin.getDatabaseManager().getConnection();
                 PreparedStatement stmt = conn.prepareStatement("SELECT * FROM kiroguard_banwaves")) {
                
                ResultSet rs = stmt.executeQuery();
                while (rs.next()) {
                    String name = rs.getString("name");
                    String staffName = rs.getString("staff_name");
                    String reason = rs.getString("reason");
                    boolean executed = rs.getBoolean("executed");
                    LocalDateTime executedAt = rs.getTimestamp("executed_at") != null ? 
                        rs.getTimestamp("executed_at").toLocalDateTime() : null;
                    
                    // Get players for this ban wave
                    List<String> players = new ArrayList<>();
                    try (PreparedStatement playerStmt = conn.prepareStatement("SELECT player_name FROM kiroguard_banwave_players WHERE banwave_name = ?")) {
                        playerStmt.setString(1, name);
                        ResultSet playerRs = playerStmt.executeQuery();
                        while (playerRs.next()) {
                            players.add(playerRs.getString("player_name"));
                        }
                    }
                    
                    banWaves.add(new BanWaveCommand.BanWaveInfo(name, staffName, reason, players, executed, executedAt));
                }
                
            } catch (Exception e) {
                Logger.severe("Failed to get all ban waves: " + e.getMessage());
            }
            return banWaves;
        });
    }
    
    /**
     * Get specific ban wave info
     */
    public CompletableFuture<BanWaveCommand.BanWaveInfo> getBanWaveInfo(String name) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = plugin.getDatabaseManager().getConnection();
                 PreparedStatement stmt = conn.prepareStatement("SELECT * FROM kiroguard_banwaves WHERE name = ?")) {
                
                stmt.setString(1, name);
                ResultSet rs = stmt.executeQuery();
                
                if (rs.next()) {
                    String staffName = rs.getString("staff_name");
                    String reason = rs.getString("reason");
                    boolean executed = rs.getBoolean("executed");
                    LocalDateTime executedAt = rs.getTimestamp("executed_at") != null ? 
                        rs.getTimestamp("executed_at").toLocalDateTime() : null;
                    
                    // Get players
                    List<String> players = new ArrayList<>();
                    try (PreparedStatement playerStmt = conn.prepareStatement("SELECT player_name FROM kiroguard_banwave_players WHERE banwave_name = ?")) {
                        playerStmt.setString(1, name);
                        ResultSet playerRs = playerStmt.executeQuery();
                        while (playerRs.next()) {
                            players.add(playerRs.getString("player_name"));
                        }
                    }
                    
                    return new BanWaveCommand.BanWaveInfo(name, staffName, reason, players, executed, executedAt);
                }
                
            } catch (Exception e) {
                Logger.severe("Failed to get ban wave info: " + e.getMessage());
            }
            return null;
        });
    }
    
    /**
     * Delete a ban wave
     */
    public CompletableFuture<Boolean> deleteBanWave(String name) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = plugin.getDatabaseManager().getConnection()) {
                // Delete players first (foreign key constraint)
                try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM kiroguard_banwave_players WHERE banwave_name = ?")) {
                    stmt.setString(1, name);
                    stmt.executeUpdate();
                }
                
                // Delete ban wave
                try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM kiroguard_banwaves WHERE name = ?")) {
                    stmt.setString(1, name);
                    int affected = stmt.executeUpdate();
                    return affected > 0;
                }
                
            } catch (Exception e) {
                Logger.severe("Failed to delete ban wave: " + e.getMessage());
                return false;
            }
        });
    }
    
    /**
     * Resolve player UUIDs from database to avoid main thread blocking
     */
    private List<PlayerData> resolvePlayersFromDatabase(List<String> playerNames) {
        List<PlayerData> players = new ArrayList<>();
        
        try (Connection conn = plugin.getDatabaseManager().getConnection()) {
            // First try to get UUIDs from player history/sessions
            try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT DISTINCT player_name, player_uuid FROM kiroguard_sessions WHERE LOWER(player_name) = LOWER(?) " +
                "UNION SELECT DISTINCT player_name, player_uuid FROM kiroguard_punishments WHERE LOWER(player_name) = LOWER(?) " +
                "LIMIT 1")) {
                
                for (String playerName : playerNames) {
                    stmt.setString(1, playerName);
                    stmt.setString(2, playerName);
                    ResultSet rs = stmt.executeQuery();
                    
                    if (rs.next()) {
                        String actualName = rs.getString("player_name");
                        UUID playerUuid = UUID.fromString(rs.getString("player_uuid"));
                        players.add(new PlayerData(actualName, playerUuid, false));
                    } else {
                        // Player not found - store name only, resolve UUID at execution time
                        Logger.info("Player " + playerName + " not found in database - UUID will be resolved at execution time");
                        players.add(new PlayerData(playerName, null, false)); // null UUID signals need for resolution
                    }
                }
            }
            
        } catch (Exception e) {
            Logger.severe("Failed to resolve players from database: " + e.getMessage());
            // Add players with null UUIDs - will be resolved at execution
            for (String playerName : playerNames) {
                players.add(new PlayerData(playerName, null, false));
            }
        }
        
        return players;
    }
    
    public void shutdown() {
        Logger.info("BanWaveManager shutdown complete");
    }
    
    // DTO classes for thread-safe data transfer
    private static class PlayerData {
        final String name;
        final UUID uuid;
        final boolean online;
        
        PlayerData(String name, UUID uuid, boolean online) {
            this.name = name;
            this.uuid = uuid;
            this.online = online;
        }
    }
    
    private static class PlayerBanData {
        final String name;
        final UUID uuid;
        
        PlayerBanData(String name, UUID uuid) {
            this.name = name;
            this.uuid = uuid;
        }
    }
}