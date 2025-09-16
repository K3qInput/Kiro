package me.kiro.kiroguard.managers;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.models.*;
import me.kiro.kiroguard.utils.Logger;
import me.kiro.kiroguard.utils.TimeUtils;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public class PunishmentManager {
    private final KiroGuard plugin;
    private final DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    
    public PunishmentManager(KiroGuard plugin) {
        this.plugin = plugin;
    }
    
    // ========== CREATE OPERATIONS ==========
    
    /**
     * Apply a ban to a player
     */
    public CompletableFuture<Ban> banPlayer(String playerName, UUID playerUuid, String staffName, UUID staffUuid,
                                           String reason, LocalDateTime expiresAt, boolean silent, String template, boolean ipBan) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Ban ban = new Ban(playerName, playerUuid, staffName, staffUuid, reason, expiresAt, silent, template, ipBan);
                
                if (savePunishment(ban)) {
                    logStaffActivity(staffName, staffUuid, ban.getType().toUpperCase(), playerName, 
                                   "Banned " + playerName + " for: " + reason);
                    return ban;
                }
                
                return null;
                
            } catch (Exception e) {
                Logger.severe("Failed to ban player " + playerName + ": " + e.getMessage());
                return null;
            }
        });
    }
    
    /**
     * Apply a mute to a player
     */
    public CompletableFuture<Mute> mutePlayer(String playerName, UUID playerUuid, String staffName, UUID staffUuid,
                                             String reason, LocalDateTime expiresAt, boolean silent, String template, boolean ipMute) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Mute mute = new Mute(playerName, playerUuid, staffName, staffUuid, reason, expiresAt, silent, template, ipMute);
                
                if (savePunishment(mute)) {
                    logStaffActivity(staffName, staffUuid, mute.getType().toUpperCase(), playerName,
                                   "Muted " + playerName + " for: " + reason);
                    return mute;
                }
                
                return null;
                
            } catch (Exception e) {
                Logger.severe("Failed to mute player " + playerName + ": " + e.getMessage());
                return null;
            }
        });
    }
    
    /**
     * Kick a player
     */
    public CompletableFuture<Kick> kickPlayer(String playerName, UUID playerUuid, String staffName, UUID staffUuid,
                                             String reason, boolean silent, String template) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Kick kick = new Kick(playerName, playerUuid, staffName, staffUuid, reason, silent, template);
                
                if (savePunishment(kick)) {
                    logStaffActivity(staffName, staffUuid, "KICK", playerName,
                                   "Kicked " + playerName + " for: " + reason);
                    return kick;
                }
                
                return null;
                
            } catch (Exception e) {
                Logger.severe("Failed to kick player " + playerName + ": " + e.getMessage());
                return null;
            }
        });
    }
    
    /**
     * Warn a player
     */
    public CompletableFuture<Warning> warnPlayer(String playerName, UUID playerUuid, String staffName, UUID staffUuid,
                                               String reason, boolean silent, String template) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                // Get current warning count
                int warningNumber = getActiveWarningsCount(playerUuid) + 1;
                
                Warning warning = new Warning(playerName, playerUuid, staffName, staffUuid, reason, silent, template, warningNumber);
                
                if (savePunishment(warning)) {
                    logStaffActivity(staffName, staffUuid, "WARN", playerName,
                                   "Warned " + playerName + " (#" + warningNumber + ") for: " + reason);
                    return warning;
                }
                
                return null;
                
            } catch (Exception e) {
                Logger.severe("Failed to warn player " + playerName + ": " + e.getMessage());
                return null;
            }
        });
    }
    
    /**
     * Add a note about a player
     */
    public CompletableFuture<Note> addNote(String playerName, UUID playerUuid, String staffName, UUID staffUuid,
                                          String content, boolean important) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Note note = new Note(playerName, playerUuid, staffName, staffUuid, content, important);
                
                if (saveNote(note)) {
                    logStaffActivity(staffName, staffUuid, "NOTE", playerName,
                                   "Added note about " + playerName);
                    return note;
                }
                
                return null;
                
            } catch (Exception e) {
                Logger.severe("Failed to add note for player " + playerName + ": " + e.getMessage());
                return null;
            }
        });
    }
    
    // ========== READ OPERATIONS ==========
    
    /**
     * Check if a player is currently banned
     */
    public CompletableFuture<Ban> getActiveBan(UUID playerUuid) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT * FROM kiroguard_punishments WHERE player_uuid = ? AND type IN ('ban', 'tempban', 'ipban', 'tempipban') AND active = 1 ORDER BY issued_at DESC LIMIT 1";
            
            try (Connection connection = plugin.getDatabaseManager().getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                
                statement.setString(1, playerUuid.toString());
                ResultSet rs = statement.executeQuery();
                
                if (rs.next()) {
                    Ban ban = createBanFromResultSet(rs);
                    // Check if temporary ban is expired
                    if (ban.isTemporary() && ban.getExpiresAt().isBefore(LocalDateTime.now())) {
                        // Auto-expire the ban
                        expirePunishment(ban.getId());
                        return null;
                    }
                    return ban;
                }
                
            } catch (SQLException e) {
                Logger.severe("Failed to check active ban for player " + playerUuid + ": " + e.getMessage());
            }
            
            return null;
        });
    }
    
    /**
     * Check if a player is currently muted
     */
    public CompletableFuture<Mute> getActiveMute(UUID playerUuid) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT * FROM kiroguard_punishments WHERE player_uuid = ? AND type IN ('mute', 'tempmute', 'ipmute', 'tempipmute') AND active = 1 ORDER BY issued_at DESC LIMIT 1";
            
            try (Connection connection = plugin.getDatabaseManager().getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                
                statement.setString(1, playerUuid.toString());
                ResultSet rs = statement.executeQuery();
                
                if (rs.next()) {
                    Mute mute = createMuteFromResultSet(rs);
                    // Check if temporary mute is expired
                    if (mute.isTemporary() && mute.getExpiresAt().isBefore(LocalDateTime.now())) {
                        // Auto-expire the mute
                        expirePunishment(mute.getId());
                        return null;
                    }
                    return mute;
                }
                
            } catch (SQLException e) {
                Logger.severe("Failed to check active mute for player " + playerUuid + ": " + e.getMessage());
            }
            
            return null;
        });
    }
    
    /**
     * Get punishment history for a player
     */
    public CompletableFuture<List<Punishment>> getPunishmentHistory(UUID playerUuid, int page, int pageSize) {
        return CompletableFuture.supplyAsync(() -> {
            List<Punishment> punishments = new ArrayList<>();
            int offset = (page - 1) * pageSize;
            
            String sql = "SELECT * FROM kiroguard_punishments WHERE player_uuid = ? ORDER BY issued_at DESC LIMIT ? OFFSET ?";
            
            try (Connection connection = plugin.getDatabaseManager().getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                
                statement.setString(1, playerUuid.toString());
                statement.setInt(2, pageSize);
                statement.setInt(3, offset);
                
                ResultSet rs = statement.executeQuery();
                
                while (rs.next()) {
                    Punishment punishment = createPunishmentFromResultSet(rs);
                    if (punishment != null) {
                        punishments.add(punishment);
                    }
                }
                
            } catch (SQLException e) {
                Logger.severe("Failed to get punishment history for player " + playerUuid + ": " + e.getMessage());
            }
            
            return punishments;
        });
    }
    
    /**
     * Get active warnings count for a player
     */
    public int getActiveWarningsCount(UUID playerUuid) {
        String sql = "SELECT COUNT(*) FROM kiroguard_punishments WHERE player_uuid = ? AND type = 'warning' AND active = 1";
        
        try (Connection connection = plugin.getDatabaseManager().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            
            statement.setString(1, playerUuid.toString());
            ResultSet rs = statement.executeQuery();
            
            if (rs.next()) {
                return rs.getInt(1);
            }
            
        } catch (SQLException e) {
            Logger.severe("Failed to get warnings count for player " + playerUuid + ": " + e.getMessage());
        }
        
        return 0;
    }
    
    /**
     * Get notes for a player
     */
    public CompletableFuture<List<Note>> getPlayerNotes(UUID playerUuid) {
        return CompletableFuture.supplyAsync(() -> {
            List<Note> notes = new ArrayList<>();
            String sql = "SELECT * FROM kiroguard_notes WHERE player_uuid = ? ORDER BY created_at DESC";
            
            try (Connection connection = plugin.getDatabaseManager().getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                
                statement.setString(1, playerUuid.toString());
                ResultSet rs = statement.executeQuery();
                
                while (rs.next()) {
                    Note note = createNoteFromResultSet(rs);
                    if (note != null) {
                        notes.add(note);
                    }
                }
                
            } catch (SQLException e) {
                Logger.severe("Failed to get notes for player " + playerUuid + ": " + e.getMessage());
            }
            
            return notes;
        });
    }
    
    // ========== UPDATE OPERATIONS ==========
    
    /**
     * Unban a player
     */
    public CompletableFuture<Boolean> unbanPlayer(UUID playerUuid, String staffName, String reason) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "UPDATE kiroguard_punishments SET active = 0, revoked_at = ?, revoked_by = ?, revoke_reason = ? WHERE player_uuid = ? AND type IN ('ban', 'tempban', 'ipban', 'tempipban') AND active = 1";
            
            try (Connection connection = plugin.getDatabaseManager().getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                
                statement.setString(1, LocalDateTime.now().format(dateFormatter));
                statement.setString(2, staffName);
                statement.setString(3, reason);
                statement.setString(4, playerUuid.toString());
                
                int rowsAffected = statement.executeUpdate();
                
                if (rowsAffected > 0) {
                    logStaffActivity(staffName, null, "UNBAN", null, "Unbanned player " + playerUuid);
                    return true;
                }
                
            } catch (SQLException e) {
                Logger.severe("Failed to unban player " + playerUuid + ": " + e.getMessage());
            }
            
            return false;
        });
    }
    
    /**
     * Unmute a player
     */
    public CompletableFuture<Boolean> unmutePlayer(UUID playerUuid, String staffName, String reason) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "UPDATE kiroguard_punishments SET active = 0, revoked_at = ?, revoked_by = ?, revoke_reason = ? WHERE player_uuid = ? AND type IN ('mute', 'tempmute', 'ipmute', 'tempipmute') AND active = 1";
            
            try (Connection connection = plugin.getDatabaseManager().getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                
                statement.setString(1, LocalDateTime.now().format(dateFormatter));
                statement.setString(2, staffName);
                statement.setString(3, reason);
                statement.setString(4, playerUuid.toString());
                
                int rowsAffected = statement.executeUpdate();
                
                if (rowsAffected > 0) {
                    logStaffActivity(staffName, null, "UNMUTE", null, "Unmuted player " + playerUuid);
                    return true;
                }
                
            } catch (SQLException e) {
                Logger.severe("Failed to unmute player " + playerUuid + ": " + e.getMessage());
            }
            
            return false;
        });
    }
    
    /**
     * Remove a specific warning
     */
    public CompletableFuture<Boolean> removeWarning(UUID warningId, String staffName, String reason) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "UPDATE kiroguard_punishments SET active = 0, revoked_at = ?, revoked_by = ?, revoke_reason = ? WHERE id = ? AND type = 'warning' AND active = 1";
            
            try (Connection connection = plugin.getDatabaseManager().getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                
                statement.setString(1, LocalDateTime.now().format(dateFormatter));
                statement.setString(2, staffName);
                statement.setString(3, reason);
                statement.setString(4, warningId.toString());
                
                int rowsAffected = statement.executeUpdate();
                
                if (rowsAffected > 0) {
                    logStaffActivity(staffName, null, "UNWARN", null, "Removed warning " + warningId);
                    return true;
                }
                
            } catch (SQLException e) {
                Logger.severe("Failed to remove warning " + warningId + ": " + e.getMessage());
            }
            
            return false;
        });
    }
    
    // ========== PRIVATE HELPER METHODS ==========
    
    private boolean savePunishment(Punishment punishment) {
        String sql = """
            INSERT INTO kiroguard_punishments 
            (id, type, player_name, player_uuid, staff_name, staff_uuid, reason, issued_at, expires_at, 
             active, server_name, ip_address, silent, template, ip_ban, ip_mute, warning_number)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;
        
        try (Connection connection = plugin.getDatabaseManager().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            
            statement.setString(1, punishment.getId().toString());
            statement.setString(2, punishment.getType());
            statement.setString(3, punishment.getPlayerName());
            statement.setString(4, punishment.getPlayerUuid().toString());
            statement.setString(5, punishment.getStaffName());
            statement.setString(6, punishment.getStaffUuid().toString());
            statement.setString(7, punishment.getReason());
            statement.setString(8, punishment.getIssuedAt().format(dateFormatter));
            statement.setString(9, punishment.getExpiresAt() != null ? punishment.getExpiresAt().format(dateFormatter) : null);
            statement.setBoolean(10, punishment.isActive());
            statement.setString(11, punishment.getServerName());
            statement.setString(12, punishment.getIpAddress());
            statement.setBoolean(13, punishment.isSilent());
            statement.setString(14, punishment.getTemplate());
            
            // Type-specific fields
            if (punishment instanceof Ban ban) {
                statement.setBoolean(15, ban.isIpBan());
                statement.setBoolean(16, false);
                statement.setObject(17, null);
            } else if (punishment instanceof Mute mute) {
                statement.setBoolean(15, false);
                statement.setBoolean(16, mute.isIpMute());
                statement.setObject(17, null);
            } else if (punishment instanceof Warning warning) {
                statement.setBoolean(15, false);
                statement.setBoolean(16, false);
                statement.setInt(17, warning.getWarningNumber());
            } else {
                statement.setBoolean(15, false);
                statement.setBoolean(16, false);
                statement.setObject(17, null);
            }
            
            statement.executeUpdate();
            return true;
            
        } catch (SQLException e) {
            Logger.severe("Failed to save punishment: " + e.getMessage());
            return false;
        }
    }
    
    private boolean saveNote(Note note) {
        String sql = """
            INSERT INTO kiroguard_notes 
            (id, player_name, player_uuid, staff_name, staff_uuid, content, created_at, server_name, important)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;
        
        try (Connection connection = plugin.getDatabaseManager().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            
            statement.setString(1, note.getId().toString());
            statement.setString(2, note.getPlayerName());
            statement.setString(3, note.getPlayerUuid().toString());
            statement.setString(4, note.getStaffName());
            statement.setString(5, note.getStaffUuid().toString());
            statement.setString(6, note.getContent());
            statement.setString(7, note.getCreatedAt().format(dateFormatter));
            statement.setString(8, note.getServerName());
            statement.setBoolean(9, note.isImportant());
            
            statement.executeUpdate();
            return true;
            
        } catch (SQLException e) {
            Logger.severe("Failed to save note: " + e.getMessage());
            return false;
        }
    }
    
    private void expirePunishment(UUID punishmentId) {
        String sql = "UPDATE kiroguard_punishments SET active = 0 WHERE id = ?";
        
        try (Connection connection = plugin.getDatabaseManager().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            
            statement.setString(1, punishmentId.toString());
            statement.executeUpdate();
            
        } catch (SQLException e) {
            Logger.severe("Failed to expire punishment " + punishmentId + ": " + e.getMessage());
        }
    }
    
    private void logStaffActivity(String staffName, UUID staffUuid, String action, String targetPlayer, String details) {
        String sql = "INSERT INTO kiroguard_staff_activity (staff_name, staff_uuid, action, target_player, details, performed_at) VALUES (?, ?, ?, ?, ?, ?)";
        
        try (Connection connection = plugin.getDatabaseManager().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            
            statement.setString(1, staffName);
            statement.setString(2, staffUuid != null ? staffUuid.toString() : null);
            statement.setString(3, action);
            statement.setString(4, targetPlayer);
            statement.setString(5, details);
            statement.setString(6, LocalDateTime.now().format(dateFormatter));
            
            statement.executeUpdate();
            
        } catch (SQLException e) {
            Logger.severe("Failed to log staff activity: " + e.getMessage());
        }
    }
    
    // Result set mapping methods
    private Ban createBanFromResultSet(ResultSet rs) throws SQLException {
        Ban ban = new Ban(
            rs.getString("player_name"),
            UUID.fromString(rs.getString("player_uuid")),
            rs.getString("staff_name"),
            UUID.fromString(rs.getString("staff_uuid")),
            rs.getString("reason"),
            rs.getString("expires_at") != null ? LocalDateTime.parse(rs.getString("expires_at"), dateFormatter) : null,
            rs.getBoolean("silent"),
            rs.getString("template"),
            rs.getBoolean("ip_ban")
        );
        
        mapBasePunishmentFields(ban, rs);
        return ban;
    }
    
    private Mute createMuteFromResultSet(ResultSet rs) throws SQLException {
        Mute mute = new Mute(
            rs.getString("player_name"),
            UUID.fromString(rs.getString("player_uuid")),
            rs.getString("staff_name"),
            UUID.fromString(rs.getString("staff_uuid")),
            rs.getString("reason"),
            rs.getString("expires_at") != null ? LocalDateTime.parse(rs.getString("expires_at"), dateFormatter) : null,
            rs.getBoolean("silent"),
            rs.getString("template"),
            rs.getBoolean("ip_mute")
        );
        
        mapBasePunishmentFields(mute, rs);
        return mute;
    }
    
    private Punishment createPunishmentFromResultSet(ResultSet rs) throws SQLException {
        String type = rs.getString("type");
        
        return switch (type) {
            case "ban", "tempban", "ipban", "tempipban" -> createBanFromResultSet(rs);
            case "mute", "tempmute", "ipmute", "tempipmute" -> createMuteFromResultSet(rs);
            case "warning" -> {
                Warning warning = new Warning(
                    rs.getString("player_name"),
                    UUID.fromString(rs.getString("player_uuid")),
                    rs.getString("staff_name"),
                    UUID.fromString(rs.getString("staff_uuid")),
                    rs.getString("reason"),
                    rs.getBoolean("silent"),
                    rs.getString("template"),
                    rs.getInt("warning_number")
                );
                mapBasePunishmentFields(warning, rs);
                yield warning;
            }
            case "kick" -> {
                Kick kick = new Kick(
                    rs.getString("player_name"),
                    UUID.fromString(rs.getString("player_uuid")),
                    rs.getString("staff_name"),
                    UUID.fromString(rs.getString("staff_uuid")),
                    rs.getString("reason"),
                    rs.getBoolean("silent"),
                    rs.getString("template")
                );
                mapBasePunishmentFields(kick, rs);
                yield kick;
            }
            default -> null;
        };
    }
    
    private Note createNoteFromResultSet(ResultSet rs) throws SQLException {
        Note note = new Note(
            rs.getString("player_name"),
            UUID.fromString(rs.getString("player_uuid")),
            rs.getString("staff_name"),
            UUID.fromString(rs.getString("staff_uuid")),
            rs.getString("content"),
            rs.getBoolean("important")
        );
        
        note.setId(UUID.fromString(rs.getString("id")));
        note.setCreatedAt(LocalDateTime.parse(rs.getString("created_at"), dateFormatter));
        note.setServerName(rs.getString("server_name"));
        
        return note;
    }
    
    private void mapBasePunishmentFields(Punishment punishment, ResultSet rs) throws SQLException {
        punishment.setId(UUID.fromString(rs.getString("id")));
        punishment.setIssuedAt(LocalDateTime.parse(rs.getString("issued_at"), dateFormatter));
        punishment.setActive(rs.getBoolean("active"));
        punishment.setServerName(rs.getString("server_name"));
        punishment.setIpAddress(rs.getString("ip_address"));
        
        String revokedAt = rs.getString("revoked_at");
        if (revokedAt != null) {
            punishment.setRevokedAt(LocalDateTime.parse(revokedAt, dateFormatter));
            punishment.setRevokedBy(rs.getString("revoked_by"));
            punishment.setRevokeReason(rs.getString("revoke_reason"));
        }
    }
    
    /**
     * Remove a note by ID (supports partial IDs)
     */
    public CompletableFuture<Boolean> removeNote(String noteIdString, String staffName, UUID staffUuid) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection connection = plugin.getDatabaseManager().getConnection()) {
                String actualNoteId = null;
                String playerName = null;
                String originalStaff = null;
                
                // Handle partial ID (8 chars) vs full UUID
                if (noteIdString.length() == 8) {
                    // Search for note with partial ID
                    String findSql = "SELECT id, player_name, staff_name FROM kiroguard_notes WHERE id LIKE ?";
                    try (PreparedStatement findStmt = connection.prepareStatement(findSql)) {
                        findStmt.setString(1, noteIdString + "%");
                        ResultSet rs = findStmt.executeQuery();
                        
                        List<String> matches = new ArrayList<>();
                        while (rs.next()) {
                            matches.add(rs.getString("id"));
                            if (matches.size() == 1) {
                                actualNoteId = rs.getString("id");
                                playerName = rs.getString("player_name");
                                originalStaff = rs.getString("staff_name");
                            }
                        }
                        
                        if (matches.isEmpty()) {
                            return false; // No match found
                        } else if (matches.size() > 1) {
                            Logger.info("Multiple notes match partial ID " + noteIdString + ". Please use full ID.");
                            return false; // Ambiguous match
                        }
                    }
                } else {
                    // Full UUID provided
                    try {
                        UUID.fromString(noteIdString); // Validate format
                        actualNoteId = noteIdString;
                    } catch (IllegalArgumentException e) {
                        Logger.info("Invalid note ID format: " + noteIdString);
                        return false;
                    }
                    
                    // Get note info for logging
                    String checkSql = "SELECT player_name, staff_name FROM kiroguard_notes WHERE id = ?";
                    try (PreparedStatement checkStmt = connection.prepareStatement(checkSql)) {
                        checkStmt.setString(1, actualNoteId);
                        ResultSet rs = checkStmt.executeQuery();
                        
                        if (rs.next()) {
                            playerName = rs.getString("player_name");
                            originalStaff = rs.getString("staff_name");
                        } else {
                            return false; // Note doesn't exist
                        }
                    }
                }
                
                // Delete the note
                String deleteSql = "DELETE FROM kiroguard_notes WHERE id = ?";
                try (PreparedStatement deleteStmt = connection.prepareStatement(deleteSql)) {
                    deleteStmt.setString(1, actualNoteId);
                    int rowsAffected = deleteStmt.executeUpdate();
                    
                    if (rowsAffected > 0) {
                        logStaffActivity(staffName, staffUuid, "REMOVE_NOTE", playerName,
                                       "Removed note about " + playerName + " (originally by " + originalStaff + ")");
                        return true;
                    }
                }
                
            } catch (SQLException e) {
                Logger.severe("Failed to remove note " + noteIdString + ": " + e.getMessage());
            }
            
            return false;
        });
    }
    
    /**
     * Get recent notes across all players
     */
    public CompletableFuture<List<Note>> getRecentNotes(int limit) {
        return CompletableFuture.supplyAsync(() -> {
            List<Note> notes = new ArrayList<>();
            String sql = "SELECT * FROM kiroguard_notes ORDER BY created_at DESC LIMIT ?";
            
            try (Connection connection = plugin.getDatabaseManager().getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                
                statement.setInt(1, limit);
                ResultSet rs = statement.executeQuery();
                
                while (rs.next()) {
                    Note note = createNoteFromResultSet(rs);
                    if (note != null) {
                        notes.add(note);
                    }
                }
                
            } catch (SQLException e) {
                Logger.severe("Failed to get recent notes: " + e.getMessage());
            }
            
            return notes;
        });
    }
    
    /**
     * Get a note by ID (supports partial IDs)
     */
    public CompletableFuture<Note> getNoteById(String noteIdString) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection connection = plugin.getDatabaseManager().getConnection()) {
                
                if (noteIdString.length() == 8) {
                    // Handle partial ID
                    String sql = "SELECT * FROM kiroguard_notes WHERE id LIKE ?";
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setString(1, noteIdString + "%");
                        ResultSet rs = statement.executeQuery();
                        
                        List<Note> matches = new ArrayList<>();
                        while (rs.next()) {
                            matches.add(createNoteFromResultSet(rs));
                        }
                        
                        if (matches.size() == 1) {
                            return matches.get(0);
                        } else if (matches.size() > 1) {
                            Logger.info("Multiple notes match partial ID " + noteIdString);
                        }
                        return null;
                    }
                } else {
                    // Handle full UUID
                    String sql = "SELECT * FROM kiroguard_notes WHERE id = ?";
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setString(1, noteIdString);
                        ResultSet rs = statement.executeQuery();
                        
                        if (rs.next()) {
                            return createNoteFromResultSet(rs);
                        }
                    }
                }
                
            } catch (SQLException e) {
                Logger.severe("Failed to get note " + noteIdString + ": " + e.getMessage());
            }
            
            return null;
        });
    }
}