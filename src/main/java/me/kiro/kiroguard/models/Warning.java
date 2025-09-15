package me.kiro.kiroguard.models;

import java.util.UUID;
import java.time.LocalDateTime;

/**
 * Represents a warning punishment
 */
public class Warning extends Punishment {
    private int warningNumber;
    
    public Warning(String playerName, UUID playerUuid, String staffName, UUID staffUuid, 
                   String reason, boolean silent, String template, int warningNumber) {
        super(playerName, playerUuid, staffName, staffUuid, reason, silent, template);
        this.warningNumber = warningNumber;
        // Warnings don't expire by default
        this.expiresAt = null;
    }
    
    public int getWarningNumber() {
        return warningNumber;
    }
    
    public void setWarningNumber(int warningNumber) {
        this.warningNumber = warningNumber;
    }
    
    @Override
    public String getType() {
        return "warning";
    }
    
    /**
     * Create a new warning
     */
    public static Warning create(String playerName, UUID playerUuid, String staffName, UUID staffUuid, 
                                String reason, boolean silent, String template, int warningNumber) {
        return new Warning(playerName, playerUuid, staffName, staffUuid, reason, silent, template, warningNumber);
    }
}