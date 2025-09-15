package me.kiro.kiroguard.managers;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.utils.Logger;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.concurrent.CompletableFuture;

public class AnalyticsManager {
    private final KiroGuard plugin;
    
    public AnalyticsManager(KiroGuard plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Get total number of punishments in the database
     */
    public int getTotalPunishments() {
        try (Connection conn = plugin.getDatabaseManager().getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT COUNT(*) FROM kiroguard_punishments")) {
            
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (Exception e) {
            Logger.severe("Failed to get total punishments: " + e.getMessage());
        }
        return 0;
    }
    
    /**
     * Get number of currently active punishments
     */
    public int getActivePunishments() {
        try (Connection conn = plugin.getDatabaseManager().getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT COUNT(*) FROM kiroguard_punishments WHERE active = true")) {
            
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (Exception e) {
            Logger.severe("Failed to get active punishments: " + e.getMessage());
        }
        return 0;
    }
    
    /**
     * Get number of unique players who have been punished
     */
    public int getUniquePunishedPlayers() {
        try (Connection conn = plugin.getDatabaseManager().getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT COUNT(DISTINCT player_uuid) FROM kiroguard_punishments")) {
            
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (Exception e) {
            Logger.severe("Failed to get unique punished players: " + e.getMessage());
        }
        return 0;
    }
    
    /**
     * Get the top staff member by punishment count
     */
    public String getTopStaffMember() {
        try (Connection conn = plugin.getDatabaseManager().getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                 "SELECT staff_name, COUNT(*) as count FROM kiroguard_punishments " +
                 "GROUP BY staff_name ORDER BY count DESC LIMIT 1")) {
            
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                String staffName = rs.getString("staff_name");
                int count = rs.getInt("count");
                return staffName + " (" + count + " punishments)";
            }
        } catch (Exception e) {
            Logger.severe("Failed to get top staff member: " + e.getMessage());
        }
        return "N/A";
    }
    
    /**
     * Get punishment statistics by type
     */
    public CompletableFuture<java.util.Map<String, Integer>> getPunishmentStatsByType() {
        return CompletableFuture.supplyAsync(() -> {
            java.util.Map<String, Integer> stats = new java.util.HashMap<>();
            try (Connection conn = plugin.getDatabaseManager().getConnection();
                 PreparedStatement stmt = conn.prepareStatement("SELECT type, COUNT(*) as count FROM kiroguard_punishments GROUP BY type")) {
                
                ResultSet rs = stmt.executeQuery();
                while (rs.next()) {
                    stats.put(rs.getString("type"), rs.getInt("count"));
                }
            } catch (Exception e) {
                Logger.severe("Failed to get punishment stats by type: " + e.getMessage());
            }
            return stats;
        });
    }
    
    /**
     * Record staff activity for analytics
     */
    public void recordStaffActivity(String staffName, java.util.UUID staffUuid, String action, String target, String details) {
        CompletableFuture.runAsync(() -> {
            try (Connection conn = plugin.getDatabaseManager().getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                     "INSERT INTO kiroguard_staff_activity (staff_name, staff_uuid, action, target_player, details, performed_at, server_name) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                
                stmt.setString(1, staffName);
                stmt.setString(2, staffUuid != null ? staffUuid.toString() : null);
                stmt.setString(3, action);
                stmt.setString(4, target);
                stmt.setString(5, details);
                stmt.setObject(6, java.time.LocalDateTime.now());
                stmt.setString(7, plugin.getConfig().getString("server_info.name", "Unknown"));
                
                stmt.executeUpdate();
                
            } catch (Exception e) {
                Logger.severe("Failed to record staff activity: " + e.getMessage());
            }
        });
    }
    
    public void shutdown() {
        Logger.info("AnalyticsManager shutdown complete");
    }
}