package me.kiro.kiroguard.models;

import java.util.UUID;
import java.time.LocalDateTime;

/**
 * Represents a staff note about a player
 */
public class Note {
    private UUID id;
    private String playerName;
    private UUID playerUuid;
    private String staffName;
    private UUID staffUuid;
    private String content;
    private LocalDateTime createdAt;
    private String serverName;
    private boolean important;
    
    public Note(String playerName, UUID playerUuid, String staffName, UUID staffUuid, String content, boolean important) {
        this.id = UUID.randomUUID();
        this.playerName = playerName;
        this.playerUuid = playerUuid;
        this.staffName = staffName;
        this.staffUuid = staffUuid;
        this.content = content;
        this.createdAt = LocalDateTime.now();
        this.important = important;
    }
    
    // Getters and Setters
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    
    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }
    
    public UUID getPlayerUuid() { return playerUuid; }
    public void setPlayerUuid(UUID playerUuid) { this.playerUuid = playerUuid; }
    
    public String getStaffName() { return staffName; }
    public void setStaffName(String staffName) { this.staffName = staffName; }
    
    public UUID getStaffUuid() { return staffUuid; }
    public void setStaffUuid(UUID staffUuid) { this.staffUuid = staffUuid; }
    
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    
    public String getServerName() { return serverName; }
    public void setServerName(String serverName) { this.serverName = serverName; }
    
    public boolean isImportant() { return important; }
    public void setImportant(boolean important) { this.important = important; }
    
    /**
     * Create a new note
     */
    public static Note create(String playerName, UUID playerUuid, String staffName, UUID staffUuid, 
                             String content, boolean important) {
        return new Note(playerName, playerUuid, staffName, staffUuid, content, important);
    }
}