package me.kiro.kiroguard.models;

import java.util.UUID;
import java.time.LocalDateTime;

/**
 * Represents a ban punishment
 */
public class Ban extends Punishment {
    private boolean ipBan;
    
    public Ban(String playerName, UUID playerUuid, String staffName, UUID staffUuid, 
               String reason, LocalDateTime expiresAt, boolean silent, String template, boolean ipBan) {
        super(playerName, playerUuid, staffName, staffUuid, reason, silent, template);
        this.expiresAt = expiresAt;
        this.ipBan = ipBan;
    }
    
    public boolean isIpBan() {
        return ipBan;
    }
    
    public void setIpBan(boolean ipBan) {
        this.ipBan = ipBan;
    }
    
    @Override
    public String getType() {
        if (ipBan) {
            return isTemporary() ? "tempipban" : "ipban";
        }
        return isTemporary() ? "tempban" : "ban";
    }
    
    /**
     * Create a permanent ban
     */
    public static Ban permanent(String playerName, UUID playerUuid, String staffName, UUID staffUuid, 
                               String reason, boolean silent, String template, boolean ipBan) {
        return new Ban(playerName, playerUuid, staffName, staffUuid, reason, null, silent, template, ipBan);
    }
    
    /**
     * Create a temporary ban
     */
    public static Ban temporary(String playerName, UUID playerUuid, String staffName, UUID staffUuid, 
                               String reason, LocalDateTime expiresAt, boolean silent, String template, boolean ipBan) {
        return new Ban(playerName, playerUuid, staffName, staffUuid, reason, expiresAt, silent, template, ipBan);
    }
}