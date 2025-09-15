package me.kiro.kiroguard.database;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.utils.Logger;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.configuration.ConfigurationSection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.CompletableFuture;
import java.io.File;

public class DatabaseManager {
    private final KiroGuard plugin;
    private HikariDataSource dataSource;
    private String databaseType;
    private boolean isConnected = false;
    
    public DatabaseManager(KiroGuard plugin) {
        this.plugin = plugin;
    }
    
    public CompletableFuture<Boolean> initialize() {
        // Use Bukkit's async task instead of ForkJoinPool
        CompletableFuture<Boolean> future = new CompletableFuture<>();
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                Logger.info("Initializing database connection...");
                
                ConfigurationSection dbConfig = plugin.getConfig().getConfigurationSection("database");
                if (dbConfig == null) {
                    Logger.severe("Database configuration section not found!");
                    future.complete(false);
                    return;
                }
                
                databaseType = dbConfig.getString("type", "sqlite").toLowerCase();
                
                HikariConfig config = new HikariConfig();
                
                switch (databaseType) {
                    case "mysql" -> setupMySQL(config, dbConfig);
                    case "postgresql" -> setupPostgreSQL(config, dbConfig);
                    case "sqlite" -> setupSQLite(config, dbConfig);
                    default -> {
                        Logger.severe("Unsupported database type: " + databaseType);
                        future.complete(false);
                        return;
                    }
                }
                
                // Database-specific connection pool settings will be handled by setup methods
                config.setLeakDetectionThreshold(60000);
                
                dataSource = new HikariDataSource(config);
                
                // Test connection
                try (Connection connection = dataSource.getConnection()) {
                    Logger.info("Database connection established successfully!");
                    isConnected = true;
                }
                
                // Create tables
                if (!createTables()) {
                    Logger.severe("Failed to create database tables!");
                    future.complete(false);
                    return;
                }
                
                Logger.info("Database initialized successfully with " + databaseType.toUpperCase());
                future.complete(true);
                
            } catch (Exception e) {
                Logger.severe("Database initialization failed: " + e.getMessage());
                e.printStackTrace();
                future.complete(false);
            }
        });
        return future;
    }
    
    private void setupMySQL(HikariConfig config, ConfigurationSection dbConfig) {
        ConfigurationSection mysqlConfig = dbConfig.getConfigurationSection("mysql");
        if (mysqlConfig == null) {
            throw new IllegalStateException("MySQL configuration not found!");
        }
        
        String host = mysqlConfig.getString("host", "localhost");
        int port = mysqlConfig.getInt("port", 3306);
        String database = mysqlConfig.getString("database", "kiroguard");
        String username = mysqlConfig.getString("username", "root");
        String password = mysqlConfig.getString("password", "");
        boolean ssl = mysqlConfig.getBoolean("ssl", false);
        
        String jdbcUrl = String.format("jdbc:mysql://%s:%d/%s?useSSL=%s&allowPublicKeyRetrieval=true&serverTimezone=UTC",
                host, port, database, ssl);
        
        config.setDriverClassName("com.mysql.cj.jdbc.Driver");
        config.setJdbcUrl(jdbcUrl);
        config.setUsername(username);
        config.setPassword(password);
        config.setPoolName("KiroGuard-MySQL");
        
        // MySQL connection pool settings
        ConfigurationSection poolConfig = mysqlConfig.getConfigurationSection("connection_pool");
        if (poolConfig != null) {
            config.setMaximumPoolSize(poolConfig.getInt("maximum_pool_size", 20));
            config.setMinimumIdle(poolConfig.getInt("minimum_idle", 5));
            config.setConnectionTimeout(poolConfig.getLong("connection_timeout", 30000));
            config.setIdleTimeout(poolConfig.getLong("idle_timeout", 600000));
            config.setMaxLifetime(poolConfig.getLong("max_lifetime", 1800000));
        }
        
        // MySQL-specific optimizations
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        config.addDataSourceProperty("useServerPrepStmts", "true");
        config.addDataSourceProperty("useLocalSessionState", "true");
        config.addDataSourceProperty("rewriteBatchedStatements", "true");
        config.addDataSourceProperty("cacheResultSetMetadata", "true");
        config.addDataSourceProperty("cacheServerConfiguration", "true");
        config.addDataSourceProperty("elideSetAutoCommits", "true");
        config.addDataSourceProperty("maintainTimeStats", "false");
    }
    
    private void setupPostgreSQL(HikariConfig config, ConfigurationSection dbConfig) {
        ConfigurationSection postgresConfig = dbConfig.getConfigurationSection("postgresql");
        if (postgresConfig == null) {
            throw new IllegalStateException("PostgreSQL configuration not found!");
        }
        
        String host = postgresConfig.getString("host", "localhost");
        int port = postgresConfig.getInt("port", 5432);
        String database = postgresConfig.getString("database", "kiroguard");
        String username = postgresConfig.getString("username", "postgres");
        String password = postgresConfig.getString("password", "");
        boolean ssl = postgresConfig.getBoolean("ssl", false);
        
        String jdbcUrl = String.format("jdbc:postgresql://%s:%d/%s?sslmode=%s",
                host, port, database, ssl ? "require" : "disable");
        
        config.setDriverClassName("org.postgresql.Driver");
        config.setJdbcUrl(jdbcUrl);
        config.setUsername(username);
        config.setPassword(password);
        config.setPoolName("KiroGuard-PostgreSQL");
        
        // PostgreSQL connection pool settings
        ConfigurationSection poolConfig = postgresConfig.getConfigurationSection("connection_pool");
        if (poolConfig != null) {
            config.setMaximumPoolSize(poolConfig.getInt("maximum_pool_size", 20));
            config.setMinimumIdle(poolConfig.getInt("minimum_idle", 5));
            config.setConnectionTimeout(poolConfig.getLong("connection_timeout", 30000));
            config.setIdleTimeout(poolConfig.getLong("idle_timeout", 600000));
            config.setMaxLifetime(poolConfig.getLong("max_lifetime", 1800000));
        }
        
        // PostgreSQL-specific optimizations
        config.addDataSourceProperty("prepareThreshold", "1");
        config.addDataSourceProperty("preparedStatementCacheQueries", "256");
        config.addDataSourceProperty("preparedStatementCacheSizeMiB", "5");
        config.addDataSourceProperty("defaultRowFetchSize", "1000");
    }
    
    private void setupSQLite(HikariConfig config, ConfigurationSection dbConfig) {
        ConfigurationSection sqliteConfig = dbConfig.getConfigurationSection("sqlite");
        if (sqliteConfig == null) {
            throw new IllegalStateException("SQLite configuration not found!");
        }
        
        String fileName = sqliteConfig.getString("file", "kiroguard.db");
        File dataFolder = plugin.getDataFolder();
        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }
        
        File databaseFile = new File(dataFolder, fileName);
        String jdbcUrl = "jdbc:sqlite:" + databaseFile.getAbsolutePath();
        
        config.setDriverClassName("org.sqlite.JDBC");
        config.setJdbcUrl(jdbcUrl);
        config.setPoolName("KiroGuard-SQLite");
        
        // SQLite specific settings - force single connection
        config.setMaximumPoolSize(1);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(30000);
        config.setIdleTimeout(0); // Never idle timeout
        config.setMaxLifetime(0); // Never expire connections
        config.setConnectionTestQuery("SELECT 1");
        
        // SQLite performance optimizations
        config.addDataSourceProperty("journal_mode", "WAL");
        config.addDataSourceProperty("busy_timeout", "30000");
        config.addDataSourceProperty("synchronous", "NORMAL");
        config.addDataSourceProperty("cache_size", "10000");
        config.addDataSourceProperty("temp_store", "MEMORY");
        config.addDataSourceProperty("mmap_size", "268435456"); // 256MB
    }
    
    private boolean createTables() {
        try (Connection connection = getConnection()) {
            Statement statement = connection.createStatement();
            
            // Create tables based on database type
            switch (databaseType) {
                case "sqlite" -> {
                    statement.executeUpdate(DatabaseSchemas.CREATE_PUNISHMENTS_TABLE_SQLITE);
                    statement.executeUpdate(DatabaseSchemas.CREATE_SESSIONS_TABLE_SQLITE);
                    // SQLite uses same schema for other tables
                    statement.executeUpdate(DatabaseSchemas.CREATE_NOTES_TABLE);
                    statement.executeUpdate(DatabaseSchemas.CREATE_APPEALS_TABLE);
                    statement.executeUpdate(DatabaseSchemas.CREATE_BANWAVES_TABLE);
                    statement.executeUpdate(DatabaseSchemas.CREATE_BANWAVE_ENTRIES_TABLE);
                    statement.executeUpdate(DatabaseSchemas.CREATE_FREEZE_SESSIONS_TABLE);
                    statement.executeUpdate(DatabaseSchemas.CREATE_STAFF_ACTIVITY_TABLE);
                }
                case "postgresql" -> {
                    statement.executeUpdate(DatabaseSchemas.CREATE_PUNISHMENTS_TABLE_POSTGRESQL);
                    statement.executeUpdate(DatabaseSchemas.CREATE_SESSIONS_TABLE_POSTGRESQL);
                    statement.executeUpdate(DatabaseSchemas.CREATE_NOTES_TABLE_POSTGRESQL);
                    statement.executeUpdate(DatabaseSchemas.CREATE_APPEALS_TABLE_POSTGRESQL);
                    statement.executeUpdate(DatabaseSchemas.CREATE_BANWAVES_TABLE_POSTGRESQL);
                    statement.executeUpdate(DatabaseSchemas.CREATE_BANWAVE_ENTRIES_TABLE_POSTGRESQL);
                    statement.executeUpdate(DatabaseSchemas.CREATE_FREEZE_SESSIONS_TABLE_POSTGRESQL);
                    statement.executeUpdate(DatabaseSchemas.CREATE_STAFF_ACTIVITY_TABLE_POSTGRESQL);
                }
                default -> { // MySQL
                    statement.executeUpdate(DatabaseSchemas.CREATE_PUNISHMENTS_TABLE);
                    statement.executeUpdate(DatabaseSchemas.CREATE_SESSIONS_TABLE);
                    statement.executeUpdate(DatabaseSchemas.CREATE_NOTES_TABLE);
                    statement.executeUpdate(DatabaseSchemas.CREATE_APPEALS_TABLE);
                    statement.executeUpdate(DatabaseSchemas.CREATE_BANWAVES_TABLE);
                    statement.executeUpdate(DatabaseSchemas.CREATE_BANWAVE_ENTRIES_TABLE);
                    statement.executeUpdate(DatabaseSchemas.CREATE_FREEZE_SESSIONS_TABLE);
                    statement.executeUpdate(DatabaseSchemas.CREATE_STAFF_ACTIVITY_TABLE);
                }
            }
            
            // Create indexes for better performance with database-specific support
            String[] indexesToCreate = "postgresql".equals(databaseType) 
                ? DatabaseSchemas.CREATE_INDEXES_POSTGRESQL 
                : DatabaseSchemas.CREATE_INDEXES;
                
            for (String indexSql : indexesToCreate) {
                try {
                    statement.executeUpdate(indexSql);
                } catch (SQLException e) {
                    // Index might already exist, which is fine - continue
                    if (plugin.getConfig().getBoolean("debug.enabled", false)) {
                        Logger.debug("Index creation warning (" + indexSql + "): " + e.getMessage());
                    }
                }
            }
            
            Logger.info("Database tables created successfully");
            return true;
            
        } catch (SQLException e) {
            Logger.severe("Failed to create database tables: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Get a connection from the connection pool
     */
    public Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) {
            throw new SQLException("Database connection pool is not initialized or has been closed");
        }
        return dataSource.getConnection();
    }
    
    /**
     * Check if database is connected
     */
    public boolean isConnected() {
        return isConnected && dataSource != null && !dataSource.isClosed();
    }
    
    /**
     * Get the database type
     */
    public String getDatabaseType() {
        return databaseType;
    }
    
    /**
     * Execute a prepared statement with parameters
     */
    public CompletableFuture<Boolean> executeUpdate(String sql, Object... params) {
        // Use Bukkit's async task instead of ForkJoinPool
        CompletableFuture<Boolean> future = new CompletableFuture<>();
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            try (Connection connection = getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                
                // Set parameters
                for (int i = 0; i < params.length; i++) {
                    statement.setObject(i + 1, params[i]);
                }
                
                statement.executeUpdate();
                future.complete(true);
                
            } catch (SQLException e) {
                Logger.severe("Failed to execute database update: " + e.getMessage());
                if (plugin.getConfig().getBoolean("debug.log_database_queries", false)) {
                    Logger.debug("Failed SQL: " + sql);
                    e.printStackTrace();
                }
                future.complete(false);
            }
        });
        return future;
    }
    
    /**
     * Shutdown the database connection pool
     */
    public void shutdown() {
        Logger.info("Shutting down database connections...");
        
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            Logger.info("Database connection pool closed successfully");
        }
        
        isConnected = false;
    }
}