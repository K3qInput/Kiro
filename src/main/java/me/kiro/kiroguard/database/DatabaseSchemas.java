package me.kiro.kiroguard.database;

/**
 * Contains all database schema definitions
 */
public class DatabaseSchemas {
    
    // Main punishments table - stores all punishment types
    public static final String CREATE_PUNISHMENTS_TABLE = """
        CREATE TABLE IF NOT EXISTS kiroguard_punishments (
            id VARCHAR(36) PRIMARY KEY,
            type VARCHAR(20) NOT NULL,
            player_name VARCHAR(16) NOT NULL,
            player_uuid VARCHAR(36) NOT NULL,
            staff_name VARCHAR(16) NOT NULL,
            staff_uuid VARCHAR(36) NOT NULL,
            reason TEXT NOT NULL,
            issued_at DATETIME NOT NULL,
            expires_at DATETIME NULL,
            active BOOLEAN NOT NULL DEFAULT TRUE,
            server_name VARCHAR(50) NULL,
            ip_address VARCHAR(45) NULL,
            silent BOOLEAN NOT NULL DEFAULT FALSE,
            template VARCHAR(50) NULL,
            revoked_at DATETIME NULL,
            revoked_by VARCHAR(16) NULL,
            revoke_reason TEXT NULL,
            ip_ban BOOLEAN NOT NULL DEFAULT FALSE,
            ip_mute BOOLEAN NOT NULL DEFAULT FALSE,
            warning_number INTEGER NULL,
            created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
            updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        )""";
    
    // Notes table - for staff notes about players
    public static final String CREATE_NOTES_TABLE = """
        CREATE TABLE IF NOT EXISTS kiroguard_notes (
            id VARCHAR(36) PRIMARY KEY,
            player_name VARCHAR(16) NOT NULL,
            player_uuid VARCHAR(36) NOT NULL,
            staff_name VARCHAR(16) NOT NULL,
            staff_uuid VARCHAR(36) NOT NULL,
            content TEXT NOT NULL,
            created_at DATETIME NOT NULL,
            server_name VARCHAR(50) NULL,
            important BOOLEAN NOT NULL DEFAULT FALSE
        )""";
    
    // Player sessions table - for tracking player connections and alt detection
    public static final String CREATE_SESSIONS_TABLE = """
        CREATE TABLE IF NOT EXISTS kiroguard_sessions (
            id BIGINT AUTO_INCREMENT PRIMARY KEY,
            player_name VARCHAR(16) NOT NULL,
            player_uuid VARCHAR(36) NOT NULL,
            ip_address VARCHAR(45) NOT NULL,
            server_name VARCHAR(50) NULL,
            joined_at DATETIME NOT NULL,
            left_at DATETIME NULL,
            session_duration BIGINT NULL,
            INDEX idx_player_uuid (player_uuid),
            INDEX idx_ip_address (ip_address),
            INDEX idx_joined_at (joined_at)
        )""";
    
    // Appeals table - for punishment appeal system
    public static final String CREATE_APPEALS_TABLE = """
        CREATE TABLE IF NOT EXISTS kiroguard_appeals (
            id BIGINT AUTO_INCREMENT PRIMARY KEY,
            punishment_id VARCHAR(36) NOT NULL,
            player_name VARCHAR(16) NOT NULL,
            player_uuid VARCHAR(36) NOT NULL,
            appeal_reason TEXT NOT NULL,
            status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
            submitted_at DATETIME NOT NULL,
            reviewed_at DATETIME NULL,
            reviewed_by VARCHAR(16) NULL,
            reviewer_uuid VARCHAR(36) NULL,
            review_reason TEXT NULL,
            FOREIGN KEY (punishment_id) REFERENCES kiroguard_punishments(id)
        )""";
    
    // Ban waves table - for coordinated ban execution
    public static final String CREATE_BANWAVES_TABLE = """
        CREATE TABLE IF NOT EXISTS kiroguard_banwaves (
            id BIGINT AUTO_INCREMENT PRIMARY KEY,
            name VARCHAR(100) NOT NULL,
            created_by VARCHAR(16) NOT NULL,
            creator_uuid VARCHAR(36) NOT NULL,
            created_at DATETIME NOT NULL,
            executed_at DATETIME NULL,
            executed_by VARCHAR(16) NULL,
            executor_uuid VARCHAR(36) NULL,
            reason TEXT NOT NULL,
            status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
            player_count INTEGER NOT NULL DEFAULT 0
        )""";
    
    // Ban wave entries table - individual players in ban waves
    public static final String CREATE_BANWAVE_ENTRIES_TABLE = """
        CREATE TABLE IF NOT EXISTS kiroguard_banwave_entries (
            id BIGINT AUTO_INCREMENT PRIMARY KEY,
            banwave_id BIGINT NOT NULL,
            player_name VARCHAR(16) NOT NULL,
            player_uuid VARCHAR(36) NOT NULL,
            individual_reason TEXT NULL,
            executed BOOLEAN NOT NULL DEFAULT FALSE,
            punishment_id VARCHAR(36) NULL,
            FOREIGN KEY (banwave_id) REFERENCES kiroguard_banwaves(id),
            FOREIGN KEY (punishment_id) REFERENCES kiroguard_punishments(id)
        )""";
    
    // Freeze sessions table - for player freeze system
    public static final String CREATE_FREEZE_SESSIONS_TABLE = """
        CREATE TABLE IF NOT EXISTS kiroguard_freeze_sessions (
            id BIGINT AUTO_INCREMENT PRIMARY KEY,
            player_name VARCHAR(16) NOT NULL,
            player_uuid VARCHAR(36) NOT NULL,
            staff_name VARCHAR(16) NOT NULL,
            staff_uuid VARCHAR(36) NOT NULL,
            reason TEXT NULL,
            frozen_at DATETIME NOT NULL,
            unfrozen_at DATETIME NULL,
            unfrozen_by VARCHAR(16) NULL,
            unfrozen_by_uuid VARCHAR(36) NULL,
            location_world VARCHAR(100) NULL,
            location_x DOUBLE NULL,
            location_y DOUBLE NULL,
            location_z DOUBLE NULL,
            active BOOLEAN NOT NULL DEFAULT TRUE
        )""";
    
    // Staff activity tracking
    public static final String CREATE_STAFF_ACTIVITY_TABLE = """
        CREATE TABLE IF NOT EXISTS kiroguard_staff_activity (
            id BIGINT AUTO_INCREMENT PRIMARY KEY,
            staff_name VARCHAR(16) NOT NULL,
            staff_uuid VARCHAR(36) NOT NULL,
            action VARCHAR(50) NOT NULL,
            target_player VARCHAR(16) NULL,
            details TEXT NULL,
            server_name VARCHAR(50) NULL,
            performed_at DATETIME NOT NULL,
            INDEX idx_staff_uuid (staff_uuid),
            INDEX idx_performed_at (performed_at)
        )""";
    
    // Create indexes for better performance (MySQL/PostgreSQL compatible)
    public static final String[] CREATE_INDEXES = {
        "CREATE INDEX idx_punishments_player_uuid ON kiroguard_punishments(player_uuid)",
        "CREATE INDEX idx_punishments_staff_uuid ON kiroguard_punishments(staff_uuid)",
        "CREATE INDEX idx_punishments_type ON kiroguard_punishments(type)",
        "CREATE INDEX idx_punishments_active ON kiroguard_punishments(active)",
        "CREATE INDEX idx_punishments_issued_at ON kiroguard_punishments(issued_at)",
        "CREATE INDEX idx_punishments_expires_at ON kiroguard_punishments(expires_at)",
        "CREATE INDEX idx_punishments_ip ON kiroguard_punishments(ip_address)",
        "CREATE INDEX idx_notes_player_uuid ON kiroguard_notes(player_uuid)",
        "CREATE INDEX idx_notes_staff_uuid ON kiroguard_notes(staff_uuid)",
        "CREATE INDEX idx_appeals_punishment_id ON kiroguard_appeals(punishment_id)",
        "CREATE INDEX idx_appeals_status ON kiroguard_appeals(status)",
        "CREATE INDEX idx_freeze_player_uuid ON kiroguard_freeze_sessions(player_uuid)",
        "CREATE INDEX idx_freeze_active ON kiroguard_freeze_sessions(active)"
    };
    
    // SQLite specific schemas (some syntax differences)
    public static final String CREATE_PUNISHMENTS_TABLE_SQLITE = """
        CREATE TABLE IF NOT EXISTS kiroguard_punishments (
            id TEXT PRIMARY KEY,
            type TEXT NOT NULL,
            player_name TEXT NOT NULL,
            player_uuid TEXT NOT NULL,
            staff_name TEXT NOT NULL,
            staff_uuid TEXT NOT NULL,
            reason TEXT NOT NULL,
            issued_at TEXT NOT NULL,
            expires_at TEXT NULL,
            active INTEGER NOT NULL DEFAULT 1,
            server_name TEXT NULL,
            ip_address TEXT NULL,
            silent INTEGER NOT NULL DEFAULT 0,
            template TEXT NULL,
            revoked_at TEXT NULL,
            revoked_by TEXT NULL,
            revoke_reason TEXT NULL,
            ip_ban INTEGER NOT NULL DEFAULT 0,
            ip_mute INTEGER NOT NULL DEFAULT 0,
            warning_number INTEGER NULL,
            created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
            updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
        )""";
    
    public static final String CREATE_SESSIONS_TABLE_SQLITE = """
        CREATE TABLE IF NOT EXISTS kiroguard_sessions (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            player_name TEXT NOT NULL,
            player_uuid TEXT NOT NULL,
            ip_address TEXT NOT NULL,
            server_name TEXT NULL,
            joined_at TEXT NOT NULL,
            left_at TEXT NULL,
            session_duration INTEGER NULL
        )""";
    
    // PostgreSQL specific schemas with proper data types
    public static final String CREATE_PUNISHMENTS_TABLE_POSTGRESQL = """
        CREATE TABLE IF NOT EXISTS kiroguard_punishments (
            id VARCHAR(36) PRIMARY KEY,
            type VARCHAR(20) NOT NULL,
            player_name VARCHAR(16) NOT NULL,
            player_uuid VARCHAR(36) NOT NULL,
            staff_name VARCHAR(16) NOT NULL,
            staff_uuid VARCHAR(36) NOT NULL,
            reason TEXT NOT NULL,
            issued_at TIMESTAMP NOT NULL,
            expires_at TIMESTAMP NULL,
            active BOOLEAN NOT NULL DEFAULT TRUE,
            server_name VARCHAR(50) NULL,
            ip_address INET NULL,
            silent BOOLEAN NOT NULL DEFAULT FALSE,
            template VARCHAR(50) NULL,
            revoked_at TIMESTAMP NULL,
            revoked_by VARCHAR(16) NULL,
            revoke_reason TEXT NULL,
            ip_ban BOOLEAN NOT NULL DEFAULT FALSE,
            ip_mute BOOLEAN NOT NULL DEFAULT FALSE,
            warning_number INTEGER NULL,
            created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
            updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        )""";
    
    public static final String CREATE_SESSIONS_TABLE_POSTGRESQL = """
        CREATE TABLE IF NOT EXISTS kiroguard_sessions (
            id BIGSERIAL PRIMARY KEY,
            player_name VARCHAR(16) NOT NULL,
            player_uuid VARCHAR(36) NOT NULL,
            ip_address INET NOT NULL,
            server_name VARCHAR(50) NULL,
            joined_at TIMESTAMP NOT NULL,
            left_at TIMESTAMP NULL,
            session_duration BIGINT NULL
        )""";
    
    public static final String CREATE_NOTES_TABLE_POSTGRESQL = """
        CREATE TABLE IF NOT EXISTS kiroguard_notes (
            id VARCHAR(36) PRIMARY KEY,
            player_name VARCHAR(16) NOT NULL,
            player_uuid VARCHAR(36) NOT NULL,
            staff_name VARCHAR(16) NOT NULL,
            staff_uuid VARCHAR(36) NOT NULL,
            content TEXT NOT NULL,
            created_at TIMESTAMP NOT NULL,
            server_name VARCHAR(50) NULL,
            important BOOLEAN NOT NULL DEFAULT FALSE
        )""";
    
    public static final String CREATE_APPEALS_TABLE_POSTGRESQL = """
        CREATE TABLE IF NOT EXISTS kiroguard_appeals (
            id BIGSERIAL PRIMARY KEY,
            punishment_id VARCHAR(36) NOT NULL,
            player_name VARCHAR(16) NOT NULL,
            player_uuid VARCHAR(36) NOT NULL,
            appeal_reason TEXT NOT NULL,
            status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
            submitted_at TIMESTAMP NOT NULL,
            reviewed_at TIMESTAMP NULL,
            reviewed_by VARCHAR(16) NULL,
            reviewer_uuid VARCHAR(36) NULL,
            review_reason TEXT NULL,
            FOREIGN KEY (punishment_id) REFERENCES kiroguard_punishments(id)
        )""";
    
    public static final String CREATE_BANWAVES_TABLE_POSTGRESQL = """
        CREATE TABLE IF NOT EXISTS kiroguard_banwaves (
            id BIGSERIAL PRIMARY KEY,
            name VARCHAR(100) NOT NULL,
            created_by VARCHAR(16) NOT NULL,
            creator_uuid VARCHAR(36) NOT NULL,
            created_at TIMESTAMP NOT NULL,
            executed_at TIMESTAMP NULL,
            executed_by VARCHAR(16) NULL,
            executor_uuid VARCHAR(36) NULL,
            reason TEXT NOT NULL,
            status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
            player_count INTEGER NOT NULL DEFAULT 0
        )""";
    
    public static final String CREATE_BANWAVE_ENTRIES_TABLE_POSTGRESQL = """
        CREATE TABLE IF NOT EXISTS kiroguard_banwave_entries (
            id BIGSERIAL PRIMARY KEY,
            banwave_id BIGINT NOT NULL,
            player_name VARCHAR(16) NOT NULL,
            player_uuid VARCHAR(36) NOT NULL,
            individual_reason TEXT NULL,
            executed BOOLEAN NOT NULL DEFAULT FALSE,
            punishment_id VARCHAR(36) NULL,
            FOREIGN KEY (banwave_id) REFERENCES kiroguard_banwaves(id),
            FOREIGN KEY (punishment_id) REFERENCES kiroguard_punishments(id)
        )""";
    
    public static final String CREATE_FREEZE_SESSIONS_TABLE_POSTGRESQL = """
        CREATE TABLE IF NOT EXISTS kiroguard_freeze_sessions (
            id BIGSERIAL PRIMARY KEY,
            player_name VARCHAR(16) NOT NULL,
            player_uuid VARCHAR(36) NOT NULL,
            staff_name VARCHAR(16) NOT NULL,
            staff_uuid VARCHAR(36) NOT NULL,
            reason TEXT NULL,
            frozen_at TIMESTAMP NOT NULL,
            unfrozen_at TIMESTAMP NULL,
            unfrozen_by VARCHAR(16) NULL,
            unfrozen_by_uuid VARCHAR(36) NULL,
            location_world VARCHAR(100) NULL,
            location_x DOUBLE PRECISION NULL,
            location_y DOUBLE PRECISION NULL,
            location_z DOUBLE PRECISION NULL,
            active BOOLEAN NOT NULL DEFAULT TRUE
        )""";
    
    public static final String CREATE_STAFF_ACTIVITY_TABLE_POSTGRESQL = """
        CREATE TABLE IF NOT EXISTS kiroguard_staff_activity (
            id BIGSERIAL PRIMARY KEY,
            staff_name VARCHAR(16) NOT NULL,
            staff_uuid VARCHAR(36) NOT NULL,
            action VARCHAR(50) NOT NULL,
            target_player VARCHAR(16) NULL,
            details TEXT NULL,
            server_name VARCHAR(50) NULL,
            performed_at TIMESTAMP NOT NULL
        )""";

    // Create PostgreSQL indexes with proper CREATE INDEX statements
    public static final String[] CREATE_INDEXES_POSTGRESQL = {
        "CREATE INDEX idx_punishments_player_uuid ON kiroguard_punishments(player_uuid)",
        "CREATE INDEX idx_punishments_staff_uuid ON kiroguard_punishments(staff_uuid)",
        "CREATE INDEX idx_punishments_type ON kiroguard_punishments(type)",
        "CREATE INDEX idx_punishments_active ON kiroguard_punishments(active)",
        "CREATE INDEX idx_punishments_issued_at ON kiroguard_punishments(issued_at)",
        "CREATE INDEX idx_punishments_expires_at ON kiroguard_punishments(expires_at)",
        "CREATE INDEX idx_punishments_ip ON kiroguard_punishments(ip_address)",
        "CREATE INDEX idx_notes_player_uuid ON kiroguard_notes(player_uuid)",
        "CREATE INDEX idx_notes_staff_uuid ON kiroguard_notes(staff_uuid)",
        "CREATE INDEX idx_appeals_punishment_id ON kiroguard_appeals(punishment_id)",
        "CREATE INDEX idx_appeals_status ON kiroguard_appeals(status)",
        "CREATE INDEX idx_freeze_player_uuid ON kiroguard_freeze_sessions(player_uuid)",
        "CREATE INDEX idx_freeze_active ON kiroguard_freeze_sessions(active)",
        "CREATE INDEX idx_sessions_player_uuid ON kiroguard_sessions(player_uuid)",
        "CREATE INDEX idx_sessions_ip_address ON kiroguard_sessions(ip_address)",
        "CREATE INDEX idx_sessions_joined_at ON kiroguard_sessions(joined_at)",
        "CREATE INDEX idx_staff_activity_staff_uuid ON kiroguard_staff_activity(staff_uuid)",
        "CREATE INDEX idx_staff_activity_performed_at ON kiroguard_staff_activity(performed_at)"
    };
}