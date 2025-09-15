package me.kiro.kiroguard.utils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility class for time-related operations
 */
public class TimeUtils {
    
    private static final Pattern DURATION_PATTERN = Pattern.compile("(\\d+)([smhdwMy])");
    private static final DateTimeFormatter DISPLAY_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    
    /**
     * Parse a duration string (e.g., "1d", "30m", "2h") into LocalDateTime
     * @param duration The duration string
     * @return LocalDateTime representing the expiration time
     */
    public static LocalDateTime parseDuration(String duration) {
        if (duration == null || duration.trim().isEmpty()) {
            return null; // Permanent punishment
        }
        
        LocalDateTime now = LocalDateTime.now();
        Matcher matcher = DURATION_PATTERN.matcher(duration.toLowerCase());
        
        while (matcher.find()) {
            long value = Long.parseLong(matcher.group(1));
            String unit = matcher.group(2);
            
            switch (unit) {
                case "s" -> now = now.plusSeconds(value);
                case "m" -> now = now.plusMinutes(value);
                case "h" -> now = now.plusHours(value);
                case "d" -> now = now.plusDays(value);
                case "w" -> now = now.plusWeeks(value);
                case "M" -> now = now.plusMonths(value);
                case "y" -> now = now.plusYears(value);
            }
        }
        
        return now;
    }
    
    /**
     * Format a LocalDateTime for display
     */
    public static String formatDateTime(LocalDateTime dateTime) {
        return dateTime != null ? dateTime.format(DISPLAY_FORMAT) : "Never";
    }
    
    /**
     * Get a human-readable duration string
     */
    public static String getHumanReadableDuration(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null) {
            return "Permanent";
        }
        
        if (from.isAfter(to)) {
            return "Expired";
        }
        
        long totalSeconds = ChronoUnit.SECONDS.between(from, to);
        
        long days = totalSeconds / 86400;
        long hours = (totalSeconds % 86400) / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        
        StringBuilder sb = new StringBuilder();
        
        if (days > 0) {
            sb.append(days).append(" day").append(days > 1 ? "s" : "");
        }
        if (hours > 0) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(hours).append(" hour").append(hours > 1 ? "s" : "");
        }
        if (minutes > 0 && days == 0) { // Don't show minutes if we have days
            if (sb.length() > 0) sb.append(", ");
            sb.append(minutes).append(" minute").append(minutes > 1 ? "s" : "");
        }
        if (seconds > 0 && days == 0 && hours == 0) { // Only show seconds for very short durations
            if (sb.length() > 0) sb.append(", ");
            sb.append(seconds).append(" second").append(seconds > 1 ? "s" : "");
        }
        
        return sb.length() > 0 ? sb.toString() : "Less than a second";
    }
    
    /**
     * Check if a duration string is valid
     */
    public static boolean isValidDuration(String duration) {
        if (duration == null || duration.trim().isEmpty()) {
            return true; // Permanent is valid
        }
        
        return DURATION_PATTERN.matcher(duration.toLowerCase()).find();
    }
    
    /**
     * Get remaining time until expiration
     */
    public static String getRemainingTime(LocalDateTime expiresAt) {
        if (expiresAt == null) {
            return "Permanent";
        }
        
        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(expiresAt)) {
            return "Expired";
        }
        
        return getHumanReadableDuration(now, expiresAt);
    }
    
    /**
     * Format time as "X time ago" from the given date
     */
    public static String formatTimeAgo(LocalDateTime dateTime) {
        if (dateTime == null) {
            return "Never";
        }
        
        LocalDateTime now = LocalDateTime.now();
        if (dateTime.isAfter(now)) {
            return "Future date";
        }
        
        return getHumanReadableDuration(dateTime, now) + " ago";
    }
}