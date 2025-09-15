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

public class AltsCommand extends BaseCommand {
    
    public AltsCommand(KiroGuard plugin) { 
        super(plugin, "alts"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.alts")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        // Check arguments
        if (args.length < 1) {
            sender.sendMessage("§cUsage: /alts <player> [--limit <number>]");
            return true;
        }
        
        String targetPlayerName = args[0];
        int limit = 10; // Default limit
        
        // Parse limit flag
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
            }
        }
        
        final int finalLimit = limit;
        
        // Resolve target player on main thread first
        OfflinePlayer targetPlayer = Bukkit.getOfflinePlayer(targetPlayerName);
        UUID targetUuid = targetPlayer.getUniqueId();
        String actualPlayerName = targetPlayer.getName() != null ? targetPlayer.getName() : targetPlayerName;
        
        // Check if player exists
        if (!targetPlayer.hasPlayedBefore() && !targetPlayer.isOnline()) {
            sender.sendMessage("§cPlayer '" + targetPlayerName + "' has never joined this server.");
            return true;
        }
        
        // Query for alt accounts asynchronously
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                List<AltAccount> alts = findAltAccounts(targetUuid, finalLimit);
                
                // Return to main thread for message sending and online status checks
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (alts.isEmpty()) {
                        sender.sendMessage("§7No alt accounts found for §e" + actualPlayerName + "§7.");
                    } else {
                        sender.sendMessage("§7Alt accounts for §e" + actualPlayerName + "§7:");
                        sender.sendMessage("§7Found §e" + alts.size() + "§7 alt account(s):");
                        sender.sendMessage("");
                        
                        for (int i = 0; i < alts.size(); i++) {
                            AltAccount alt = alts.get(i);
                            
                            // Check online status on main thread
                            OfflinePlayer altPlayer = Bukkit.getOfflinePlayer(alt.playerUuid);
                            String status = altPlayer.isOnline() ? "§aOnline" : "§7Offline";
                            String lastSeen = altPlayer.isOnline() ? "" : " §8(" + TimeUtils.formatTimeAgo(alt.lastJoined) + ")";
                            String displayName = altPlayer.getName() != null ? altPlayer.getName() : alt.playerName;
                            
                            sender.sendMessage("§f" + (i + 1) + ". §e" + displayName + " " + status + lastSeen);
                            sender.sendMessage("   §7IP: §f" + alt.ipAddress + " §7Connections: §f" + alt.connectionCount);
                        }
                        
                        if (alts.size() >= finalLimit) {
                            sender.sendMessage("");
                            sender.sendMessage("§7Showing first " + finalLimit + " results. Use --limit to see more.");
                        }
                    }
                });
                
            } catch (Exception e) {
                Logger.severe("Failed to query alt accounts: " + e.getMessage());
                Bukkit.getScheduler().runTask(plugin, () -> 
                    sender.sendMessage("§cFailed to query alt accounts. Please check the console for errors.")
                );
            }
        });
        
        return true;
    }
    
    private List<AltAccount> findAltAccounts(UUID playerUuid, int limit) throws Exception {
        List<AltAccount> alts = new ArrayList<>();
        
        // Use classic strings instead of text blocks for compatibility
        String sql = "SELECT DISTINCT s2.player_name, s2.player_uuid, s2.ip_address, " +
                     "COUNT(s2.id) as connection_count, " +
                     "MAX(s2.joined_at) as last_joined " +
                     "FROM kiroguard_sessions s1 " +
                     "JOIN kiroguard_sessions s2 ON s1.ip_address = s2.ip_address " +
                     "WHERE s1.player_uuid = ? AND s2.player_uuid != ? " +
                     "GROUP BY s2.player_name, s2.player_uuid, s2.ip_address " +
                     "ORDER BY last_joined DESC " +
                     "LIMIT " + limit; // Direct insertion for SQLite compatibility
        
        try (Connection conn = plugin.getDatabaseManager().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, playerUuid.toString());
            stmt.setString(2, playerUuid.toString());
            
            ResultSet rs = stmt.executeQuery();
            
            // Materialize all results into DTOs before closing connection
            while (rs.next()) {
                String altPlayerName = rs.getString("player_name");
                UUID altPlayerUuid = UUID.fromString(rs.getString("player_uuid"));
                String ipAddress = rs.getString("ip_address");
                int connectionCount = rs.getInt("connection_count");
                
                Timestamp lastJoinedTs = rs.getTimestamp("last_joined");
                LocalDateTime lastJoined = lastJoinedTs != null ? lastJoinedTs.toLocalDateTime() : LocalDateTime.now();
                
                // Don't call Bukkit APIs in async thread - move to main thread
                alts.add(new AltAccount(altPlayerName, altPlayerUuid, ipAddress, connectionCount, lastJoined));
            }
        }
        
        return alts;
    }
    
    // DTO class for alt account data
    private static class AltAccount {
        final String playerName;
        final UUID playerUuid;
        final String ipAddress;
        final int connectionCount;
        final LocalDateTime lastJoined;
        
        public AltAccount(String playerName, UUID playerUuid, String ipAddress, 
                         int connectionCount, LocalDateTime lastJoined) {
            this.playerName = playerName;
            this.playerUuid = playerUuid;
            this.ipAddress = ipAddress;
            this.connectionCount = connectionCount;
            this.lastJoined = lastJoined;
        }
    }
}