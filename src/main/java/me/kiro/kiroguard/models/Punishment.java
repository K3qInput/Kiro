package me.kiro.kiroguard.models;

import java.util.UUID;
import java.time.LocalDateTime;

/**
 * Base class for all punishment types
 */
public abstract class Punishment {
    protected UUID id;
    protected String playerName;
    protected UUID playerUuid;
    protected String staffName;
    protected UUID staffUuid;
    protected String reason;
    protected LocalDateTime issuedAt;
    protected LocalDateTime expiresAt;
    protected boolean active;
    protected String serverName;
    protected String ipAddress;
    protected boolean silent;
    protected String template;
    protected LocalDateTime revokedAt;
    protected String revokedBy;
    protected String revokeReason;
    
    public Punishment(String playerName, UUID playerUuid, String staffName, UUID staffUuid, 
                     String reason, boolean silent, String template) {
        this.id = UUID.randomUUID();
        this.playerName = playerName;
        this.playerUuid = playerUuid;
        this.staffName = staffName;
        this.staffUuid = staffUuid;
        this.reason = reason;
        this.issuedAt = LocalDateTime.now();
        this.active = true;
        this.silent = silent;
        this.template = template;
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
    
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    
    public LocalDateTime getIssuedAt() { return issuedAt; }
    public void setIssuedAt(LocalDateTime issuedAt) { this.issuedAt = issuedAt; }
    
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    
    public String getServerName() { return serverName; }
    public void setServerName(String serverName) { this.serverName = serverName; }
    
    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }
    
    public boolean isSilent() { return silent; }
    public void setSilent(boolean silent) { this.silent = silent; }
    
    public String getTemplate() { return template; }
    public void setTemplate(String template) { this.template = template; }
    
    public LocalDateTime getRevokedAt() { return revokedAt; }
    public void setRevokedAt(LocalDateTime revokedAt) { this.revokedAt = revokedAt; }
    
    public String getRevokedBy() { return revokedBy; }
    public void setRevokedBy(String revokedBy) { this.revokedBy = revokedBy; }
    
    public String getRevokeReason() { return revokeReason; }
    public void setRevokeReason(String revokeReason) { this.revokeReason = revokeReason; }
    
    /**
     * Check if this punishment is currently active and not expired
     */
    public boolean isCurrentlyActive() {
        if (!active) return false;
        if (expiresAt == null) return true; // Permanent punishment
        return LocalDateTime.now().isBefore(expiresAt);
    }
    
    /**
     * Check if this is a temporary punishment
     */
    public boolean isTemporary() {
        return expiresAt != null;
    }
    
    /**
     * Revoke this punishment
     */
    public void revoke(String revokedByStaff, String reason) {
        this.active = false;
        this.revokedAt = LocalDateTime.now();
        this.revokedBy = revokedByStaff;
        this.revokeReason = reason;
    }
    
    /**
     * Get the punishment type as a string
     */
    public abstract String getType();
    
    /**
     * Get formatted duration string for temporary punishments
     */
    public String getFormattedDuration() {
        if (!isTemporary()) return "Permanent";
        
        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(expiresAt)) return "Expired";
        
        // Calculate remaining time
        long seconds = java.time.Duration.between(now, expiresAt).getSeconds();
        
        long days = seconds / 86400;
        long hours = (seconds % 86400) / 3600;
        long minutes = (seconds % 3600) / 60;
        
        StringBuilder duration = new StringBuilder();
        if (days > 0) duration.append(days).append("d ");
        if (hours > 0) duration.append(hours).append("h ");
        if (minutes > 0) duration.append(minutes).append("m");
        
        return duration.toString().trim();
    }
}