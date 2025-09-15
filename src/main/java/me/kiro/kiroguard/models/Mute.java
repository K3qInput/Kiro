package me.kiro.kiroguard.models;

import java.util.UUID;
import java.time.LocalDateTime;

/**
 * Represents a mute punishment
 */
public class Mute extends Punishment {
    private boolean ipMute;
    
    public Mute(String playerName, UUID playerUuid, String staffName, UUID staffUuid, 
                String reason, LocalDateTime expiresAt, boolean silent, String template, boolean ipMute) {
        super(playerName, playerUuid, staffName, staffUuid, reason, silent, template);
        this.expiresAt = expiresAt;
        this.ipMute = ipMute;
    }
    
    public boolean isIpMute() {
        return ipMute;
    }
    
    public void setIpMute(boolean ipMute) {
        this.ipMute = ipMute;
    }
    
    @Override
    public String getType() {
        if (ipMute) {
            return isTemporary() ? "tempipmute" : "ipmute";
        }
        return isTemporary() ? "tempmute" : "mute";
    }
    
    /**
     * Create a permanent mute
     */
    public static Mute permanent(String playerName, UUID playerUuid, String staffName, UUID staffUuid, 
                                String reason, boolean silent, String template, boolean ipMute) {
        return new Mute(playerName, playerUuid, staffName, staffUuid, reason, null, silent, template, ipMute);
    }
    
    /**
     * Create a temporary mute
     */
    public static Mute temporary(String playerName, UUID playerUuid, String staffName, UUID staffUuid, 
                                String reason, LocalDateTime expiresAt, boolean silent, String template, boolean ipMute) {
        return new Mute(playerName, playerUuid, staffName, staffUuid, reason, expiresAt, silent, template, ipMute);
    }
}