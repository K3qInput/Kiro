package me.kiro.kiroguard.models;

import java.util.UUID;

/**
 * Represents a kick punishment
 */
public class Kick extends Punishment {
    
    public Kick(String playerName, UUID playerUuid, String staffName, UUID staffUuid, 
                String reason, boolean silent, String template) {
        super(playerName, playerUuid, staffName, staffUuid, reason, silent, template);
        // Kicks are instant and don't have duration
        this.expiresAt = null;
        this.active = false; // Kicks are immediately processed
    }
    
    @Override
    public String getType() {
        return "kick";
    }
    
    /**
     * Create a new kick
     */
    public static Kick create(String playerName, UUID playerUuid, String staffName, UUID staffUuid, 
                             String reason, boolean silent, String template) {
        return new Kick(playerName, playerUuid, staffName, staffUuid, reason, silent, template);
    }
}