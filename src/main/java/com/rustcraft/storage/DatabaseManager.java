package com.rustcraft.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DatabaseManager {
    private final Logger logger;
    private final HikariDataSource dataSource;
    private final ExecutorService asyncExecutor;

    public DatabaseManager(File dataFolder, Logger logger) {
        this.logger = logger;
        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }

        File dbFile = new File(dataFolder, "rustcraft.db");
        HikariConfig config = new HikariConfig();
        config.setPoolName("RustCraft-SQLite-Pool");
        config.setDriverClassName("org.sqlite.JDBC");
        config.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
        config.setConnectionInitSql("PRAGMA foreign_keys = ON;");
        // SQLite has a single writer lock; a small pool with serialized async executor prevents SQLITE_BUSY on Raspberry Pi SD cards
        config.setMaximumPoolSize(2);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(10000);
        config.setIdleTimeout(60000);
        config.setMaxLifetime(300000);
        config.addDataSourceProperty("busy_timeout", "10000");

        this.dataSource = new HikariDataSource(config);
        this.asyncExecutor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "RustCraft-DB-Worker");
            thread.setDaemon(false);
            return thread;
        });

        initDatabase();
    }

    // Constructor for testing with in-memory or custom JDBC url
    public DatabaseManager(String jdbcUrl, Logger logger) {
        this.logger = logger;
        HikariConfig config = new HikariConfig();
        config.setPoolName("RustCraft-Test-Pool");
        config.setDriverClassName("org.sqlite.JDBC");
        config.setJdbcUrl(jdbcUrl);
        config.setConnectionInitSql("PRAGMA foreign_keys = ON;");
        config.setMaximumPoolSize(2);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(5000);
        this.dataSource = new HikariDataSource(config);
        this.asyncExecutor = Executors.newSingleThreadExecutor();

        initDatabase();
    }

    private void initDatabase() {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {

            // WAL mode for high concurrency read/write on SQLite
            stmt.execute("PRAGMA journal_mode = WAL;");
            stmt.execute("PRAGMA synchronous = NORMAL;");
            stmt.execute("PRAGMA foreign_keys = ON;");

            // Clans table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_clans (
                    id VARCHAR(36) PRIMARY KEY,
                    name VARCHAR(32) NOT NULL UNIQUE,
                    tag VARCHAR(10) NOT NULL,
                    level INT NOT NULL DEFAULT 1,
                    created_at BIGINT NOT NULL,
                    balance DOUBLE NOT NULL DEFAULT 0.0,
                    kills INT NOT NULL DEFAULT 0,
                    war_wins INT NOT NULL DEFAULT 0,
                    war_losses INT NOT NULL DEFAULT 0,
                    resupply_expires_at BIGINT NOT NULL DEFAULT 0,
                    dragon_egg_protected BOOLEAN NOT NULL DEFAULT 0
                );
            """);

            // Members table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_members (
                    uuid VARCHAR(36) PRIMARY KEY,
                    name VARCHAR(32) NOT NULL,
                    clan_id VARCHAR(36) NOT NULL,
                    role VARCHAR(16) NOT NULL,
                    joined_at BIGINT NOT NULL,
                    last_seen BIGINT NOT NULL,
                    FOREIGN KEY (clan_id) REFERENCES rc_clans(id) ON DELETE CASCADE
                );
            """);
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_members_clan ON rc_members(clan_id);");

            // Territories table (Clan Chest location + radius)
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_territories (
                    clan_id VARCHAR(36) PRIMARY KEY,
                    world VARCHAR(64) NOT NULL,
                    center_x INT NOT NULL,
                    center_y INT NOT NULL,
                    center_z INT NOT NULL,
                    radius INT NOT NULL,
                    FOREIGN KEY (clan_id) REFERENCES rc_clans(id) ON DELETE CASCADE
                );
            """);

            // Wars table (Clan Wars history and active wars)
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_wars (
                    id VARCHAR(36) PRIMARY KEY,
                    attacker_clan_id VARCHAR(36) NOT NULL,
                    defender_clan_id VARCHAR(36) NOT NULL,
                    started_at BIGINT NOT NULL,
                    duration_millis BIGINT NOT NULL,
                    attacker_kills INT NOT NULL DEFAULT 0,
                    defender_kills INT NOT NULL DEFAULT 0,
                    active BOOLEAN NOT NULL DEFAULT 1
                );
            """);

            // Generated structures tracking table (survives restarts)
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_structures (
                    world VARCHAR(64) NOT NULL,
                    chunk_x INT NOT NULL,
                    chunk_z INT NOT NULL,
                    type VARCHAR(32) NOT NULL,
                    PRIMARY KEY (world, chunk_x, chunk_z)
                );
            """);

        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to initialize RustCraft SQLite schema", e);
            throw new RuntimeException("Database initialization failure", e);
        }
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public CompletableFuture<Void> runAsync(Runnable runnable) {
        if (asyncExecutor.isShutdown()) {
            // Fallback to synchronous execution during server shutdown if a final save is triggered
            try {
                runnable.run();
            } catch (Exception ex) {
                logger.log(Level.SEVERE, "Synchronous fallback database write error", ex);
            }
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.runAsync(runnable, asyncExecutor)
                .exceptionally(ex -> {
                    logger.log(Level.SEVERE, "Asynchronous database write error", ex);
                    return null;
                });
    }

    public <T> CompletableFuture<T> supplyAsync(Supplier<T> supplier) {
        return CompletableFuture.supplyAsync(supplier, asyncExecutor)
                .exceptionally(ex -> {
                    logger.log(Level.SEVERE, "Asynchronous database read/write error", ex);
                    return null;
                });
    }

    public void close() {
        asyncExecutor.shutdown();
        try {
            if (!asyncExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                logger.warning("Database worker did not finish all queued writes within 10s, forcing shutdown.");
                asyncExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            asyncExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }

        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
