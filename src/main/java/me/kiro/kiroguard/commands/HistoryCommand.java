package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.utils.Logger;
import me.kiro.kiroguard.utils.TimeUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class HistoryCommand extends BaseCommand {
    
    public HistoryCommand(KiroGuard plugin) { 
        super(plugin, "history"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.history")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        // Check arguments
        if (args.length < 1) {
            sender.sendMessage("§cUsage: /history <player> [--limit <number>] [--active]");
            return true;
        }
        
        String targetPlayerName = args[0];
        int limit = 10; // Default limit
        boolean activeOnly = false;
        
        // Parse flags
        for (int i = 1; i < args.length; i++) {
            if (args[i].equals("--limit") && i + 1 < args.length) {
                try {
                    limit = Integer.parseInt(args[i + 1]);
                    if (limit < 1 || limit > 50) {
                        sender.sendMessage("§cLimit must be between 1 and 50.");
                        return true;
                    }
                    i++; // Skip next argument
                } catch (NumberFormatException e) {
                    sender.sendMessage("§cInvalid limit number.");
                    return true;
                }
            } else if (args[i].equals("--active")) {
                activeOnly = true;
            }
        }
        
        final int finalLimit = limit;
        final boolean finalActiveOnly = activeOnly;
        
        // Resolve target player on main thread first
        OfflinePlayer targetPlayer = Bukkit.getOfflinePlayer(targetPlayerName);
        UUID targetUuid = targetPlayer.getUniqueId();
        String actualPlayerName = targetPlayer.getName() != null ? targetPlayer.getName() : targetPlayerName;
        
        // Check if player exists
        if (!targetPlayer.hasPlayedBefore() && !targetPlayer.isOnline()) {
            sender.sendMessage("§cPlayer '" + targetPlayerName + "' has never joined this server.");
            return true;
        }
        
        // Query punishment history asynchronously
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            List<PunishmentRecord> records = new ArrayList<>();
            
            try {
                String sql;
                if (finalActiveOnly) {
                    sql = "SELECT type, reason, staff_name, issued_at, expires_at, active, " +
                          "revoked_at, revoked_by, revoke_reason " +
                          "FROM kiroguard_punishments " +
                          "WHERE player_uuid = ? AND active = 1 " +
                          "ORDER BY issued_at DESC LIMIT " + finalLimit;
                } else {
                    sql = "SELECT type, reason, staff_name, issued_at, expires_at, active, " +
                          "revoked_at, revoked_by, revoke_reason " +
                          "FROM kiroguard_punishments " +
                          "WHERE player_uuid = ? " +
                          "ORDER BY issued_at DESC LIMIT " + finalLimit;
                }
                
                try (Connection conn = plugin.getDatabaseManager().getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    
                    stmt.setString(1, targetUuid.toString());
                    
                    ResultSet rs = stmt.executeQuery();
                    
                    // Materialize all results into DTOs before closing connection
                    while (rs.next()) {
                        PunishmentRecord record = new PunishmentRecord();
                        record.type = rs.getString("type");
                        record.reason = rs.getString("reason");
                        record.staffName = rs.getString("staff_name");
                        
                        Timestamp issuedTs = rs.getTimestamp("issued_at");
                        record.issuedAt = issuedTs != null ? issuedTs.toLocalDateTime() : null;
                        
                        Timestamp expiresTs = rs.getTimestamp("expires_at");
                        record.expiresAt = expiresTs != null ? expiresTs.toLocalDateTime() : null;
                        
                        record.active = rs.getInt("active") == 1;
                        
                        Timestamp revokedTs = rs.getTimestamp("revoked_at");
                        record.revokedAt = revokedTs != null ? revokedTs.toLocalDateTime() : null;
                        
                        record.revokedBy = rs.getString("revoked_by");
                        record.revokeReason = rs.getString("revoke_reason");
                        
                        records.add(record);
                    }
                }
                
            } catch (Exception e) {
                Logger.severe("Failed to query punishment history: " + e.getMessage());
                
                // Return to main thread for error message
                Bukkit.getScheduler().runTask(plugin, () -> 
                    sender.sendMessage("§cFailed to retrieve punishment history. Please check the console for errors.")
                );
                return;
            }
            
            // Return to main thread for message sending
            Bukkit.getScheduler().runTask(plugin, () -> {
                sender.sendMessage("§6=== Punishment History: " + actualPlayerName + " ===");
                if (finalActiveOnly) {
                    sender.sendMessage("§7Showing active punishments only");
                } else {
                    sender.sendMessage("§7Showing last " + finalLimit + " punishments");
                }
                sender.sendMessage("");
                
                if (records.isEmpty()) {
                    if (finalActiveOnly) {
                        sender.sendMessage("§7No active punishments found for " + actualPlayerName);
                    } else {
                        sender.sendMessage("§7No punishment history found for " + actualPlayerName);
                    }
                    return;
                }
                
                int count = 1;
                for (PunishmentRecord record : records) {
                    // Punishment header
                    String status = record.active ? "§aActive" : "§cInactive";
                    String duration = record.expiresAt != null ? 
                        "expires " + TimeUtils.formatDateTime(record.expiresAt) : "permanent";
                    
                    sender.sendMessage("§e" + count + ". " + record.type.toUpperCase() + " " + status + 
                                     " §7(" + duration + ")");
                    sender.sendMessage("   §7By: §f" + record.staffName + " §7on " + 
                                     TimeUtils.formatDateTime(record.issuedAt));
                    sender.sendMessage("   §7Reason: §f" + record.reason);
                    
                    // Show revocation info if applicable
                    if (record.revokedAt != null && record.revokedBy != null) {
                        sender.sendMessage("   §7Revoked by: §f" + record.revokedBy + " §7on " + 
                                         TimeUtils.formatDateTime(record.revokedAt));
                        if (record.revokeReason != null && !record.revokeReason.isEmpty()) {
                            sender.sendMessage("   §7Revoke reason: §f" + record.revokeReason);
                        }
                    }
                    
                    sender.sendMessage(""); // Empty line for spacing
                    count++;
                }
            });
        });
        
        return true;
    }
    
    // DTO class for punishment records
    private static class PunishmentRecord {
        String type;
        String reason;
        String staffName;
        LocalDateTime issuedAt;
        LocalDateTime expiresAt;
        boolean active;
        LocalDateTime revokedAt;
        String revokedBy;
        String revokeReason;
    }
}