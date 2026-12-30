package com.rustcraft.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.File;
import java.sql.Connection;
import java.sql.ResultSet;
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
        config.setConnectionInitSql("PRAGMA foreign_keys = ON; PRAGMA synchronous = NORMAL;");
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
        config.setConnectionInitSql("PRAGMA foreign_keys = ON; PRAGMA synchronous = NORMAL;");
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

            // Generated structures tracking table (legacy chunk-level table kept for compatibility)
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_structures (
                    world VARCHAR(64) NOT NULL,
                    chunk_x INT NOT NULL,
                    chunk_z INT NOT NULL,
                    type VARCHAR(32) NOT NULL,
                    PRIMARY KEY (world, chunk_x, chunk_z)
                );
            """);

            // Full structure instances table (exact coords, variants, rotation, bounds, WG region & undo snapshot)
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_structure_instances (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    world VARCHAR(64) NOT NULL,
                    category VARCHAR(16) NOT NULL,
                    type VARCHAR(32) NOT NULL,
                    variant VARCHAR(32) NOT NULL DEFAULT 'default',
                    x INT NOT NULL,
                    y INT NOT NULL,
                    z INT NOT NULL,
                    chunk_x INT NOT NULL,
                    chunk_z INT NOT NULL,
                    rotation INT NOT NULL DEFAULT 0,
                    min_x INT NOT NULL,
                    min_y INT NOT NULL,
                    min_z INT NOT NULL,
                    max_x INT NOT NULL,
                    max_y INT NOT NULL,
                    max_z INT NOT NULL,
                    wg_region VARCHAR(64),
                    undo_file VARCHAR(128),
                    created_at BIGINT NOT NULL
                );
            """);
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_struct_inst_world ON rc_structure_instances(world);");

            // Loot barrel candidate slots per structure instance (for random rotating refills on small structures)
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_structure_loot_slots (
                    structure_id INTEGER NOT NULL,
                    world VARCHAR(64) NOT NULL,
                    x INT NOT NULL,
                    y INT NOT NULL,
                    z INT NOT NULL,
                    PRIMARY KEY (world, x, y, z)
                );
            """);
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_loot_slots_struct ON rc_structure_loot_slots(structure_id);");

            // Structure-wide loot refill cycle timestamps (shared by all chests in each monument or small structure)
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_structure_refill (
                    structure_id INTEGER PRIMARY KEY,
                    next_refill_at BIGINT NOT NULL
                );
            """);

            // Safe idempotent column migrations for pre-0.9.0 databases
            ensureColumn(conn, "rc_clans", "xp", "BIGINT NOT NULL DEFAULT 0");
            ensureColumn(conn, "rc_clans", "points", "INT NOT NULL DEFAULT 0");
            ensureColumn(conn, "rc_members", "custom_role_id", "VARCHAR(36)");

            // Clan upgrade skill-tree levels
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_clan_upgrades (
                    clan_id VARCHAR(36) NOT NULL,
                    upgrade_id VARCHAR(48) NOT NULL,
                    level INT NOT NULL DEFAULT 0,
                    PRIMARY KEY (clan_id, upgrade_id),
                    FOREIGN KEY (clan_id) REFERENCES rc_clans(id) ON DELETE CASCADE
                );
            """);

            // Custom clan roles
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_clan_roles (
                    id VARCHAR(36) PRIMARY KEY,
                    clan_id VARCHAR(36) NOT NULL,
                    name VARCHAR(32) NOT NULL,
                    color VARCHAR(12) NOT NULL DEFAULT '#F2B233',
                    priority INT NOT NULL DEFAULT 50,
                    permissions TEXT NOT NULL DEFAULT '',
                    FOREIGN KEY (clan_id) REFERENCES rc_clans(id) ON DELETE CASCADE
                );
            """);
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_roles_clan ON rc_clan_roles(clan_id);");

            // Clan tasks / bounties
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_clan_tasks (
                    id VARCHAR(36) PRIMARY KEY,
                    clan_id VARCHAR(36) NOT NULL,
                    title VARCHAR(64) NOT NULL,
                    description TEXT NOT NULL DEFAULT '',
                    creator_uuid VARCHAR(36) NOT NULL,
                    creator_name VARCHAR(32) NOT NULL,
                    assignees TEXT NOT NULL DEFAULT '',
                    reward DOUBLE NOT NULL DEFAULT 0.0,
                    require_review BOOLEAN NOT NULL DEFAULT 0,
                    status VARCHAR(24) NOT NULL DEFAULT 'OPEN',
                    created_at BIGINT NOT NULL,
                    FOREIGN KEY (clan_id) REFERENCES rc_clans(id) ON DELETE CASCADE
                );
            """);
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_tasks_clan ON rc_clan_tasks(clan_id);");

            // Clan announcements
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_clan_announcements (
                    id VARCHAR(36) PRIMARY KEY,
                    clan_id VARCHAR(36) NOT NULL,
                    title VARCHAR(64) NOT NULL,
                    body TEXT NOT NULL DEFAULT '',
                    author_name VARCHAR(32) NOT NULL,
                    pinned BOOLEAN NOT NULL DEFAULT 0,
                    created_at BIGINT NOT NULL,
                    FOREIGN KEY (clan_id) REFERENCES rc_clans(id) ON DELETE CASCADE
                );
            """);
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_announcements_clan ON rc_clan_announcements(clan_id);");

            // Clan internal rules
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_clan_rules (
                    id VARCHAR(36) PRIMARY KEY,
                    clan_id VARCHAR(36) NOT NULL,
                    rule_order INT NOT NULL DEFAULT 1,
                    text TEXT NOT NULL,
                    FOREIGN KEY (clan_id) REFERENCES rc_clans(id) ON DELETE CASCADE
                );
            """);
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_rules_clan ON rc_clan_rules(clan_id);");

            // Container / Door Padlocks
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_locks (
                    world VARCHAR(64) NOT NULL,
                    x INT NOT NULL,
                    y INT NOT NULL,
                    z INT NOT NULL,
                    clan_id VARCHAR(36) NOT NULL,
                    owner_uuid VARCHAR(36) NOT NULL,
                    created_at BIGINT NOT NULL,
                    PRIMARY KEY (world, x, y, z),
                    FOREIGN KEY (clan_id) REFERENCES rc_clans(id) ON DELETE CASCADE
                );
            """);

            // Player Bounties (survives server restarts, claimable in all PvP)
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_bounties (
                    target_uuid VARCHAR(36) PRIMARY KEY,
                    amount DOUBLE NOT NULL,
                    updated_at BIGINT NOT NULL
                );
            """);

            // Placed Tactical Landmines (survives server restarts)
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_landmines (
                    id VARCHAR(36) PRIMARY KEY,
                    world VARCHAR(64) NOT NULL,
                    x INT NOT NULL,
                    y INT NOT NULL,
                    z INT NOT NULL,
                    clan_id VARCHAR(36) NOT NULL,
                    placer_uuid VARCHAR(36) NOT NULL,
                    armed_at BIGINT NOT NULL,
                    FOREIGN KEY (clan_id) REFERENCES rc_clans(id) ON DELETE CASCADE
                );
            """);

            // Dynamic Market supply/demand state (survives server restarts)
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rc_market_state (
                    item_id VARCHAR(64) PRIMARY KEY,
                    buys INT NOT NULL DEFAULT 0,
                    sells INT NOT NULL DEFAULT 0
                );
            """);

        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to initialize RustCraft SQLite schema", e);
            throw new RuntimeException("Database initialization failure", e);
        }
    }

    private void ensureColumn(Connection conn, String table, String column, String definition) throws SQLException {
        boolean exists = false;
        try (Statement s = conn.createStatement();
             ResultSet rs = s.executeQuery("PRAGMA table_info(" + table + ");")) {
            while (rs.next()) {
                if (column.equalsIgnoreCase(rs.getString("name"))) {
                    exists = true;
                    break;
                }
            }
        }
        if (!exists) {
            try (Statement s = conn.createStatement()) {
                s.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition + ";");
            }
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
        if (asyncExecutor.isShutdown()) {
            try {
                return CompletableFuture.completedFuture(supplier.get());
            } catch (Exception ex) {
                logger.log(Level.SEVERE, "Synchronous fallback database read/write error", ex);
                return CompletableFuture.completedFuture(null);
            }
        }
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
