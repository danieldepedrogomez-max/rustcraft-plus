package com.rustcraft.storage;

import com.rustcraft.domain.model.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SqliteClanRepository {
    private final DatabaseManager databaseManager;
    private final Logger logger;

    public SqliteClanRepository(DatabaseManager databaseManager, Logger logger) {
        this.databaseManager = databaseManager;
        this.logger = logger;
    }

    public CompletableFuture<Map<UUID, Clan>> loadAllClans() {
        return databaseManager.supplyAsync(() -> {
            Map<UUID, Clan> clans = new HashMap<>();

            try (Connection conn = databaseManager.getConnection()) {
                // 1. Load Clans
                String selectClans = "SELECT id, name, tag, level, xp, points, created_at, balance, kills, war_wins, war_losses, resupply_expires_at, dragon_egg_protected FROM rc_clans;";
                try (PreparedStatement ps = conn.prepareStatement(selectClans);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID id = UUID.fromString(rs.getString("id"));
                        String name = rs.getString("name");
                        String tag = rs.getString("tag");
                        int level = rs.getInt("level");
                        long createdAt = rs.getLong("created_at");

                        Clan clan = new Clan(id, name, tag, level, createdAt);
                        clan.setXp(rs.getLong("xp"));
                        clan.setPoints(rs.getInt("points"));
                        clan.setBalance(rs.getDouble("balance"));
                        clan.setKills(rs.getInt("kills"));
                        clan.setWarWins(rs.getInt("war_wins"));
                        clan.setWarLosses(rs.getInt("war_losses"));
                        clan.setResupplyExpiresAt(rs.getLong("resupply_expires_at"));
                        clan.setDragonEggProtected(rs.getBoolean("dragon_egg_protected"));
                        clans.put(id, clan);
                    }
                }

                // 2. Load Custom Roles
                try (PreparedStatement ps = conn.prepareStatement("SELECT id, clan_id, name, color, priority, permissions FROM rc_clan_roles;");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID clanId = UUID.fromString(rs.getString("clan_id"));
                        Clan clan = clans.get(clanId);
                        if (clan != null) {
                            CustomClanRole role = new CustomClanRole(
                                    UUID.fromString(rs.getString("id")),
                                    clanId,
                                    rs.getString("name"),
                                    rs.getString("color"),
                                    rs.getInt("priority"),
                                    CustomClanRole.parsePermissions(rs.getString("permissions"))
                            );
                            clan.putCustomRole(role);
                        }
                    }
                }

                // 3. Load Members
                String selectMembers = "SELECT uuid, name, clan_id, role, custom_role_id, joined_at, last_seen FROM rc_members;";
                try (PreparedStatement ps = conn.prepareStatement(selectMembers);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID uuid = UUID.fromString(rs.getString("uuid"));
                        String name = rs.getString("name");
                        UUID clanId = UUID.fromString(rs.getString("clan_id"));
                        ClanRole role;
                        try {
                            role = ClanRole.valueOf(rs.getString("role"));
                        } catch (IllegalArgumentException ex) {
                            logger.warning("Invalid clan role '" + rs.getString("role") + "' for member " + uuid + "; defaulting to MEMBER.");
                            role = ClanRole.MEMBER;
                        }
                        String customRoleStr = rs.getString("custom_role_id");
                        UUID customRoleId = (customRoleStr != null && !customRoleStr.isBlank()) ? UUID.fromString(customRoleStr) : null;
                        long joinedAt = rs.getLong("joined_at");
                        long lastSeen = rs.getLong("last_seen");

                        Clan clan = clans.get(clanId);
                        if (clan != null) {
                            ClanMember member = new ClanMember(uuid, name, clanId, role, customRoleId, joinedAt, lastSeen);
                            clan.addMember(member);
                        }
                    }
                }

                // 4. Load Territories
                String selectTerritories = "SELECT clan_id, world, center_x, center_y, center_z, radius FROM rc_territories;";
                try (PreparedStatement ps = conn.prepareStatement(selectTerritories);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID clanId = UUID.fromString(rs.getString("clan_id"));
                        String world = rs.getString("world");
                        int cx = rs.getInt("center_x");
                        int cy = rs.getInt("center_y");
                        int cz = rs.getInt("center_z");
                        int radius = rs.getInt("radius");

                        Clan clan = clans.get(clanId);
                        if (clan != null) {
                            Territory territory = new Territory(clanId, world, cx, cy, cz, radius);
                            clan.setTerritory(territory);
                        }
                    }
                }

                // 5. Load Upgrades
                try (PreparedStatement ps = conn.prepareStatement("SELECT clan_id, upgrade_id, level FROM rc_clan_upgrades;");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID clanId = UUID.fromString(rs.getString("clan_id"));
                        Clan clan = clans.get(clanId);
                        if (clan != null) {
                            try {
                                ClanUpgradeType type = ClanUpgradeType.valueOf(rs.getString("upgrade_id"));
                                clan.setUpgradeLevel(type, rs.getInt("level"));
                            } catch (IllegalArgumentException ignored) {}
                        }
                    }
                }

                // 6. Load Tasks
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT id, clan_id, title, description, creator_uuid, creator_name, assignees, reward, require_review, status, created_at FROM rc_clan_tasks;");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID clanId = UUID.fromString(rs.getString("clan_id"));
                        Clan clan = clans.get(clanId);
                        if (clan != null) {
                            ClanTask.Status taskStatus;
                            try {
                                taskStatus = ClanTask.Status.valueOf(rs.getString("status"));
                            } catch (IllegalArgumentException ex) {
                                logger.warning("Invalid task status '" + rs.getString("status") + "' for task; defaulting to OPEN.");
                                taskStatus = ClanTask.Status.OPEN;
                            }
                            ClanTask task = new ClanTask(
                                    UUID.fromString(rs.getString("id")),
                                    clanId,
                                    rs.getString("title"),
                                    rs.getString("description"),
                                    UUID.fromString(rs.getString("creator_uuid")),
                                    rs.getString("creator_name"),
                                    rs.getDouble("reward"),
                                    rs.getBoolean("require_review"),
                                    taskStatus,
                                    rs.getLong("created_at")
                            );
                            task.loadSerializedAssignees(rs.getString("assignees"));
                            clan.putTask(task);
                        }
                    }
                }

                // 7. Load Announcements
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT id, clan_id, title, body, author_name, pinned, created_at FROM rc_clan_announcements;");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID clanId = UUID.fromString(rs.getString("clan_id"));
                        Clan clan = clans.get(clanId);
                        if (clan != null) {
                            clan.putAnnouncement(new ClanAnnouncement(
                                    UUID.fromString(rs.getString("id")),
                                    clanId,
                                    rs.getString("title"),
                                    rs.getString("body"),
                                    rs.getString("author_name"),
                                    rs.getBoolean("pinned"),
                                    rs.getLong("created_at")
                            ));
                        }
                    }
                }

                // 8. Load Rules
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT id, clan_id, rule_order, text FROM rc_clan_rules;");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID clanId = UUID.fromString(rs.getString("clan_id"));
                        Clan clan = clans.get(clanId);
                        if (clan != null) {
                            clan.putRule(new ClanRule(
                                    UUID.fromString(rs.getString("id")),
                                    clanId,
                                    rs.getInt("rule_order"),
                                    rs.getString("text")
                            ));
                        }
                    }
                }

            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to load clans from SQLite", e);
            }

            return clans;
        });
    }

    public CompletableFuture<Void> saveClan(Clan clan) {
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT INTO rc_clans (id, name, tag, level, xp, points, created_at, balance, kills, war_wins, war_losses, resupply_expires_at, dragon_egg_protected)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    name = excluded.name,
                    tag = excluded.tag,
                    level = excluded.level,
                    xp = excluded.xp,
                    points = excluded.points,
                    balance = excluded.balance,
                    kills = excluded.kills,
                    war_wins = excluded.war_wins,
                    war_losses = excluded.war_losses,
                    resupply_expires_at = excluded.resupply_expires_at,
                    dragon_egg_protected = excluded.dragon_egg_protected;
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, clan.getId().toString());
                ps.setString(2, clan.getName());
                ps.setString(3, clan.getTag());
                ps.setInt(4, clan.getLevel());
                ps.setLong(5, clan.getXp());
                ps.setInt(6, clan.getPoints());
                ps.setLong(7, clan.getCreatedAt());
                ps.setDouble(8, clan.getBalance());
                ps.setInt(9, clan.getKills());
                ps.setInt(10, clan.getWarWins());
                ps.setInt(11, clan.getWarLosses());
                ps.setLong(12, clan.getResupplyExpiresAt());
                ps.setBoolean(13, clan.isDragonEggProtected());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save clan " + clan.getName(), e);
            }
        });
    }

    public CompletableFuture<Void> deleteClan(UUID clanId) {
        return databaseManager.runAsync(() -> {
            try (Connection conn = databaseManager.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM rc_territories WHERE clan_id = ?;")) {
                        ps.setString(1, clanId.toString());
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM rc_members WHERE clan_id = ?;")) {
                        ps.setString(1, clanId.toString());
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM rc_clans WHERE id = ?;")) {
                        ps.setString(1, clanId.toString());
                        ps.executeUpdate();
                    }
                    conn.commit();
                } catch (SQLException ex) {
                    conn.rollback();
                    throw ex;
                } finally {
                    conn.setAutoCommit(true);
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete clan " + clanId, e);
            }
        });
    }

    public CompletableFuture<Void> saveMember(ClanMember member) {
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT INTO rc_members (uuid, name, clan_id, role, custom_role_id, joined_at, last_seen)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(uuid) DO UPDATE SET
                    name = excluded.name,
                    clan_id = excluded.clan_id,
                    role = excluded.role,
                    custom_role_id = excluded.custom_role_id,
                    last_seen = excluded.last_seen;
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, member.getUniqueId().toString());
                ps.setString(2, member.getName());
                ps.setString(3, member.getClanId().toString());
                ps.setString(4, member.getRole().name());
                ps.setString(5, member.getCustomRoleId() != null ? member.getCustomRoleId().toString() : null);
                ps.setLong(6, member.getJoinedAt());
                ps.setLong(7, member.getLastSeen());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save member " + member.getName(), e);
            }
        });
    }

    public CompletableFuture<Void> deleteMember(UUID memberUuid) {
        return databaseManager.runAsync(() -> {
            String sql = "DELETE FROM rc_members WHERE uuid = ?;";
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, memberUuid.toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete member " + memberUuid, e);
            }
        });
    }

    public CompletableFuture<Void> saveTerritory(Territory territory) {
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT INTO rc_territories (clan_id, world, center_x, center_y, center_z, radius)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(clan_id) DO UPDATE SET
                    world = excluded.world,
                    center_x = excluded.center_x,
                    center_y = excluded.center_y,
                    center_z = excluded.center_z,
                    radius = excluded.radius;
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, territory.getClanId().toString());
                ps.setString(2, territory.getWorld());
                ps.setInt(3, territory.getCenterX());
                ps.setInt(4, territory.getCenterY());
                ps.setInt(5, territory.getCenterZ());
                ps.setInt(6, territory.getRadius());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save territory for clan " + territory.getClanId(), e);
            }
        });
    }

    public CompletableFuture<Void> deleteTerritory(UUID clanId) {
        return databaseManager.runAsync(() -> {
            String sql = "DELETE FROM rc_territories WHERE clan_id = ?;";
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, clanId.toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete territory for clan " + clanId, e);
            }
        });
    }

    public CompletableFuture<Map<UUID, com.rustcraft.domain.model.ClanWar>> loadAllWars() {
        return databaseManager.supplyAsync(() -> {
            Map<UUID, com.rustcraft.domain.model.ClanWar> wars = new HashMap<>();
            String sql = "SELECT id, attacker_clan_id, defender_clan_id, started_at, duration_millis, attacker_kills, defender_kills, active FROM rc_wars WHERE active = 1;";
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UUID id = UUID.fromString(rs.getString("id"));
                    UUID attackerId = UUID.fromString(rs.getString("attacker_clan_id"));
                    UUID defenderId = UUID.fromString(rs.getString("defender_clan_id"));
                    long startedAt = rs.getLong("started_at");
                    long durationMillis = rs.getLong("duration_millis");
                    int atkKills = rs.getInt("attacker_kills");
                    int defKills = rs.getInt("defender_kills");
                    boolean active = rs.getBoolean("active");

                    com.rustcraft.domain.model.ClanWar war = new com.rustcraft.domain.model.ClanWar(id, attackerId, defenderId, startedAt, durationMillis);
                    war.setAttackerKills(atkKills);
                    war.setDefenderKills(defKills);
                    war.setActive(active);
                    wars.put(id, war);
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to load wars from SQLite", e);
            }
            return wars;
        });
    }

    public CompletableFuture<Void> saveWar(com.rustcraft.domain.model.ClanWar war) {
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT INTO rc_wars (id, attacker_clan_id, defender_clan_id, started_at, duration_millis, attacker_kills, defender_kills, active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    attacker_kills = excluded.attacker_kills,
                    defender_kills = excluded.defender_kills,
                    active = excluded.active;
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, war.getId().toString());
                ps.setString(2, war.getAttackerClanId().toString());
                ps.setString(3, war.getDefenderClanId().toString());
                ps.setLong(4, war.getStartedAt());
                ps.setLong(5, war.getDurationMillis());
                ps.setInt(6, war.getAttackerKills());
                ps.setInt(7, war.getDefenderKills());
                ps.setBoolean(8, war.isActive());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save war " + war.getId(), e);
            }
        });
    }

    public CompletableFuture<Void> deleteWar(UUID warId) {
        return databaseManager.runAsync(() -> {
            String sql = "DELETE FROM rc_wars WHERE id = ?;";
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, warId.toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete war " + warId, e);
            }
        });
    }

    public CompletableFuture<Map<String, List<long[]>>> loadGeneratedStructures() {
        return databaseManager.supplyAsync(() -> {
            Map<String, List<long[]>> byWorld = new HashMap<>();
            String sql = "SELECT world, chunk_x, chunk_z FROM rc_structures;";
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String world = rs.getString("world");
                    int cx = rs.getInt("chunk_x");
                    int cz = rs.getInt("chunk_z");
                    byWorld.computeIfAbsent(world, k -> new ArrayList<>()).add(new long[]{cx, cz});
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to load generated structures from SQLite", e);
            }
            return byWorld;
        });
    }

    public record StructureRecord(String world, int chunkX, int chunkZ, String type) {}

    public CompletableFuture<List<StructureRecord>> loadGeneratedStructureRecords() {
        return databaseManager.supplyAsync(() -> {
            List<StructureRecord> list = new ArrayList<>();
            String sql = "SELECT world, chunk_x, chunk_z, type FROM rc_structures;";
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new StructureRecord(
                            rs.getString("world"),
                            rs.getInt("chunk_x"),
                            rs.getInt("chunk_z"),
                            rs.getString("type")
                    ));
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to load generated structure records from SQLite", e);
            }
            return list;
        });
    }

    public CompletableFuture<Void> saveGeneratedStructure(String world, int chunkX, int chunkZ, String type) {
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT OR IGNORE INTO rc_structures (world, chunk_x, chunk_z, type)
                VALUES (?, ?, ?, ?);
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, world);
                ps.setInt(2, chunkX);
                ps.setInt(3, chunkZ);
                ps.setString(4, type);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save structure at " + world + " (" + chunkX + ", " + chunkZ + ")", e);
            }
        });
    }

    public CompletableFuture<List<StructureInstance>> loadAllStructureInstances() {
        return databaseManager.supplyAsync(() -> {
            List<StructureInstance> list = new ArrayList<>();
            String sql = """
                SELECT id, world, category, type, variant, x, y, z, chunk_x, chunk_z, rotation,
                       min_x, min_y, min_z, max_x, max_y, max_z, wg_region, undo_file, created_at
                FROM rc_structure_instances
                ORDER BY id ASC;
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StructureCategory cat;
                    try {
                        cat = StructureCategory.valueOf(rs.getString("category").toUpperCase(Locale.ROOT));
                    } catch (Exception e) {
                        cat = StructureCategory.SMALL;
                    }
                    list.add(new StructureInstance(
                            rs.getLong("id"),
                            rs.getString("world"),
                            cat,
                            rs.getString("type"),
                            rs.getString("variant"),
                            rs.getInt("x"),
                            rs.getInt("y"),
                            rs.getInt("z"),
                            rs.getInt("chunk_x"),
                            rs.getInt("chunk_z"),
                            rs.getInt("rotation"),
                            rs.getInt("min_x"),
                            rs.getInt("min_y"),
                            rs.getInt("min_z"),
                            rs.getInt("max_x"),
                            rs.getInt("max_y"),
                            rs.getInt("max_z"),
                            rs.getString("wg_region"),
                            rs.getString("undo_file"),
                            rs.getLong("created_at")
                    ));
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to load structure instances from SQLite", e);
            }
            return list;
        });
    }

    public CompletableFuture<Long> saveStructureInstance(StructureInstance inst) {
        return databaseManager.supplyAsync(() -> {
            String sql = """
                INSERT INTO rc_structure_instances
                (world, category, type, variant, x, y, z, chunk_x, chunk_z, rotation,
                 min_x, min_y, min_z, max_x, max_y, max_z, wg_region, undo_file, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, inst.world());
                ps.setString(2, inst.category().name());
                ps.setString(3, inst.type());
                ps.setString(4, inst.variant() != null ? inst.variant() : "default");
                ps.setInt(5, inst.x());
                ps.setInt(6, inst.y());
                ps.setInt(7, inst.z());
                ps.setInt(8, inst.chunkX());
                ps.setInt(9, inst.chunkZ());
                ps.setInt(10, inst.rotation());
                ps.setInt(11, inst.minX());
                ps.setInt(12, inst.minY());
                ps.setInt(13, inst.minZ());
                ps.setInt(14, inst.maxX());
                ps.setInt(15, inst.maxY());
                ps.setInt(16, inst.maxZ());
                ps.setString(17, inst.wgRegion());
                ps.setString(18, inst.undoFile());
                ps.setLong(19, inst.createdAt());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        return keys.getLong(1);
                    }
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to insert structure instance " + inst.type(), e);
            }
            return -1L;
        });
    }

    public CompletableFuture<Void> updateStructureInstanceRegion(long id, String wgRegion) {
        return databaseManager.runAsync(() -> {
            String sql = "UPDATE rc_structure_instances SET wg_region = ? WHERE id = ?;";
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, wgRegion);
                ps.setLong(2, id);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to update WG region for structure #" + id, e);
            }
        });
    }

    public CompletableFuture<Void> deleteStructureInstance(long id) {
        return databaseManager.runAsync(() -> {
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM rc_structure_instances WHERE id = ?;")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete structure instance #" + id, e);
            }
        });
    }

    public CompletableFuture<Void> deleteGeneratedStructure(String world, int chunkX, int chunkZ) {
        return databaseManager.runAsync(() -> {
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM rc_structures WHERE world = ? AND chunk_x = ? AND chunk_z = ?;")) {
                ps.setString(1, world);
                ps.setInt(2, chunkX);
                ps.setInt(3, chunkZ);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete legacy structure record at " + world + " (" + chunkX + "," + chunkZ + ")", e);
            }
        });
    }

    public record LootSlotRecord(long structureId, String world, int x, int y, int z) {}

    public CompletableFuture<Map<Long, List<LootSlotRecord>>> loadAllStructureLootSlots() {
        return databaseManager.supplyAsync(() -> {
            Map<Long, List<LootSlotRecord>> map = new HashMap<>();
            String sql = "SELECT structure_id, world, x, y, z FROM rc_structure_loot_slots;";
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long sid = rs.getLong("structure_id");
                    map.computeIfAbsent(sid, k -> new ArrayList<>())
                            .add(new LootSlotRecord(sid, rs.getString("world"), rs.getInt("x"), rs.getInt("y"), rs.getInt("z")));
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to load structure loot slots from SQLite", e);
            }
            return map;
        });
    }

    public CompletableFuture<Void> saveStructureLootSlots(long structureId, List<LootSlotRecord> slots) {
        return databaseManager.runAsync(() -> {
            if (slots == null || slots.isEmpty()) return;
            String sql = """
                INSERT OR REPLACE INTO rc_structure_loot_slots (structure_id, world, x, y, z)
                VALUES (?, ?, ?, ?, ?);
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                for (LootSlotRecord s : slots) {
                    ps.setLong(1, structureId);
                    ps.setString(2, s.world());
                    ps.setInt(3, s.x());
                    ps.setInt(4, s.y());
                    ps.setInt(5, s.z());
                    ps.addBatch();
                }
                ps.executeBatch();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save loot slots for structure #" + structureId, e);
            }
        });
    }

    public CompletableFuture<Void> deleteStructureLootSlots(long structureId) {
        return databaseManager.runAsync(() -> {
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM rc_structure_loot_slots WHERE structure_id = ?;")) {
                ps.setLong(1, structureId);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete loot slots for structure #" + structureId, e);
            }
        });
    }

    public CompletableFuture<Map<Long, Long>> loadAllStructureRefillTimes() {
        return databaseManager.supplyAsync(() -> {
            Map<Long, Long> map = new HashMap<>();
            String sql = "SELECT structure_id, next_refill_at FROM rc_structure_refill;";
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.put(rs.getLong("structure_id"), rs.getLong("next_refill_at"));
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to load structure refill times from SQLite", e);
            }
            return map;
        });
    }

    public CompletableFuture<Void> saveStructureRefillTime(long structureId, long nextRefillAt) {
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT OR REPLACE INTO rc_structure_refill (structure_id, next_refill_at)
                VALUES (?, ?);
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, structureId);
                ps.setLong(2, nextRefillAt);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save refill time for structure #" + structureId, e);
            }
        });
    }

    public CompletableFuture<Void> deleteStructureRefillTime(long structureId) {
        return databaseManager.runAsync(() -> {
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM rc_structure_refill WHERE structure_id = ?;")) {
                ps.setLong(1, structureId);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete refill time for structure #" + structureId, e);
            }
        });
    }

    // ==================== UPGRADES ====================

    public CompletableFuture<Void> saveUpgrade(UUID clanId, ClanUpgradeType type, int level) {
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT INTO rc_clan_upgrades (clan_id, upgrade_id, level)
                VALUES (?, ?, ?)
                ON CONFLICT(clan_id, upgrade_id) DO UPDATE SET level = excluded.level;
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, clanId.toString());
                ps.setString(2, type.name());
                ps.setInt(3, level);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save upgrade " + type + " for clan " + clanId, e);
            }
        });
    }

    // ==================== CUSTOM ROLES ====================

    public CompletableFuture<Void> saveCustomRole(CustomClanRole role) {
        final String id = role.getId().toString();
        final String clanId = role.getClanId().toString();
        final String name = role.getName();
        final String colorHex = role.getColorHex();
        final int priority = role.getPriority();
        final String serializedPerms = role.serializePermissions();
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT INTO rc_clan_roles (id, clan_id, name, color, priority, permissions)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    name = excluded.name,
                    color = excluded.color,
                    priority = excluded.priority,
                    permissions = excluded.permissions;
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                ps.setString(2, clanId);
                ps.setString(3, name);
                ps.setString(4, colorHex);
                ps.setInt(5, priority);
                ps.setString(6, serializedPerms);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save custom role " + name, e);
            }
        });
    }

    public CompletableFuture<Void> deleteCustomRole(UUID roleId) {
        final String id = roleId.toString();
        return databaseManager.runAsync(() -> {
            try (Connection conn = databaseManager.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    try (PreparedStatement clear = conn.prepareStatement("UPDATE rc_members SET custom_role_id = NULL WHERE custom_role_id = ?;")) {
                        clear.setString(1, id);
                        clear.executeUpdate();
                    }
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM rc_clan_roles WHERE id = ?;")) {
                        ps.setString(1, id);
                        ps.executeUpdate();
                    }
                    conn.commit();
                } catch (SQLException ex) {
                    try { conn.rollback(); } catch (SQLException ignored) {}
                    throw ex;
                } finally {
                    try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete custom role " + roleId, e);
            }
        });
    }

    // ==================== TASKS ====================

    public CompletableFuture<Void> saveTask(ClanTask task) {
        final String id = task.getId().toString();
        final String clanId = task.getClanId().toString();
        final String title = task.getTitle();
        final String description = task.getDescription();
        final String creatorUuid = task.getCreatorUuid().toString();
        final String creatorName = task.getCreatorName();
        final String serializedAssignees = task.serializeAssignees();
        final double reward = task.getReward();
        final boolean requireReview = task.isRequireReview();
        final String status = task.getStatus().name();
        final long createdAt = task.getCreatedAt();
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT INTO rc_clan_tasks (id, clan_id, title, description, creator_uuid, creator_name, assignees, reward, require_review, status, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    assignees = excluded.assignees,
                    status = excluded.status;
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                ps.setString(2, clanId);
                ps.setString(3, title);
                ps.setString(4, description);
                ps.setString(5, creatorUuid);
                ps.setString(6, creatorName);
                ps.setString(7, serializedAssignees);
                ps.setDouble(8, reward);
                ps.setBoolean(9, requireReview);
                ps.setString(10, status);
                ps.setLong(11, createdAt);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save clan task " + title, e);
            }
        });
    }

    public CompletableFuture<Void> deleteTask(UUID taskId) {
        return databaseManager.runAsync(() -> {
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM rc_clan_tasks WHERE id = ?;")) {
                ps.setString(1, taskId.toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete clan task " + taskId, e);
            }
        });
    }

    // ==================== ANNOUNCEMENTS ====================

    public CompletableFuture<Void> saveAnnouncement(ClanAnnouncement a) {
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT INTO rc_clan_announcements (id, clan_id, title, body, author_name, pinned, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    title = excluded.title,
                    body = excluded.body,
                    pinned = excluded.pinned;
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, a.getId().toString());
                ps.setString(2, a.getClanId().toString());
                ps.setString(3, a.getTitle());
                ps.setString(4, a.getBody());
                ps.setString(5, a.getAuthorName());
                ps.setBoolean(6, a.isPinned());
                ps.setLong(7, a.getCreatedAt());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save announcement " + a.getTitle(), e);
            }
        });
    }

    public CompletableFuture<Void> deleteAnnouncement(UUID id) {
        return databaseManager.runAsync(() -> {
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM rc_clan_announcements WHERE id = ?;")) {
                ps.setString(1, id.toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete announcement " + id, e);
            }
        });
    }

    // ==================== RULES ====================

    public CompletableFuture<Void> saveRule(ClanRule rule) {
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT INTO rc_clan_rules (id, clan_id, rule_order, text)
                VALUES (?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    rule_order = excluded.rule_order,
                    text = excluded.text;
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, rule.getId().toString());
                ps.setString(2, rule.getClanId().toString());
                ps.setInt(3, rule.getOrder());
                ps.setString(4, rule.getText());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save rule " + rule.getId(), e);
            }
        });
    }

    public CompletableFuture<Void> deleteRule(UUID ruleId) {
        return databaseManager.runAsync(() -> {
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM rc_clan_rules WHERE id = ?;")) {
                ps.setString(1, ruleId.toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete rule " + ruleId, e);
            }
        });
    }

    // ==================== CONTAINER LOCKS ====================

    public CompletableFuture<List<ContainerLock>> loadAllLocks() {
        return databaseManager.supplyAsync(() -> {
            List<ContainerLock> locks = new ArrayList<>();
            String sql = "SELECT world, x, y, z, clan_id, owner_uuid, created_at FROM rc_locks;";
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    locks.add(new ContainerLock(
                            rs.getString("world"),
                            rs.getInt("x"),
                            rs.getInt("y"),
                            rs.getInt("z"),
                            UUID.fromString(rs.getString("clan_id")),
                            UUID.fromString(rs.getString("owner_uuid")),
                            rs.getLong("created_at")
                    ));
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to load container locks from SQLite", e);
            }
            return locks;
        });
    }

    public CompletableFuture<Void> saveLock(ContainerLock lock) {
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT INTO rc_locks (world, x, y, z, clan_id, owner_uuid, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(world, x, y, z) DO UPDATE SET
                    clan_id = excluded.clan_id,
                    owner_uuid = excluded.owner_uuid;
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, lock.world());
                ps.setInt(2, lock.x());
                ps.setInt(3, lock.y());
                ps.setInt(4, lock.z());
                ps.setString(5, lock.clanId().toString());
                ps.setString(6, lock.ownerUuid().toString());
                ps.setLong(7, lock.createdAt());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save lock at " + lock.key(), e);
            }
        });
    }

    public CompletableFuture<Void> deleteLock(String world, int x, int y, int z) {
        return databaseManager.runAsync(() -> {
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM rc_locks WHERE world = ? AND x = ? AND y = ? AND z = ?;")) {
                ps.setString(1, world);
                ps.setInt(2, x);
                ps.setInt(3, y);
                ps.setInt(4, z);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete lock at " + world + ":" + x + ":" + y + ":" + z, e);
            }
        });
    }

    // ==================== BOUNTIES ====================

    public CompletableFuture<Map<UUID, Double>> loadAllBounties() {
        return databaseManager.supplyAsync(() -> {
            Map<UUID, Double> map = new HashMap<>();
            String sql = "SELECT target_uuid, amount FROM rc_bounties;";
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    double amt = rs.getDouble("amount");
                    if (amt > 0) {
                        map.put(UUID.fromString(rs.getString("target_uuid")), amt);
                    }
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to load bounties from SQLite", e);
            }
            return map;
        });
    }

    public CompletableFuture<Void> saveBounty(UUID targetUuid, double amount) {
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT INTO rc_bounties (target_uuid, amount, updated_at)
                VALUES (?, ?, ?)
                ON CONFLICT(target_uuid) DO UPDATE SET
                    amount = excluded.amount,
                    updated_at = excluded.updated_at;
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, targetUuid.toString());
                ps.setDouble(2, amount);
                ps.setLong(3, System.currentTimeMillis());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save bounty for " + targetUuid, e);
            }
        });
    }

    public CompletableFuture<Void> deleteBounty(UUID targetUuid) {
        return databaseManager.runAsync(() -> {
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM rc_bounties WHERE target_uuid = ?;")) {
                ps.setString(1, targetUuid.toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete bounty for " + targetUuid, e);
            }
        });
    }

    // ==================== LANDMINES ====================

    public record LandmineRecord(UUID id, String world, int x, int y, int z, UUID clanId, UUID placerUuid, long armedAt) {}

    public CompletableFuture<List<LandmineRecord>> loadAllLandmines() {
        return databaseManager.supplyAsync(() -> {
            List<LandmineRecord> list = new ArrayList<>();
            String sql = "SELECT id, world, x, y, z, clan_id, placer_uuid, armed_at FROM rc_landmines;";
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new LandmineRecord(
                            UUID.fromString(rs.getString("id")),
                            rs.getString("world"),
                            rs.getInt("x"),
                            rs.getInt("y"),
                            rs.getInt("z"),
                            UUID.fromString(rs.getString("clan_id")),
                            UUID.fromString(rs.getString("placer_uuid")),
                            rs.getLong("armed_at")
                    ));
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to load landmines from SQLite", e);
            }
            return list;
        });
    }

    public CompletableFuture<Void> saveLandmine(LandmineRecord rec) {
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT OR REPLACE INTO rc_landmines (id, world, x, y, z, clan_id, placer_uuid, armed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?);
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, rec.id().toString());
                ps.setString(2, rec.world());
                ps.setInt(3, rec.x());
                ps.setInt(4, rec.y());
                ps.setInt(5, rec.z());
                ps.setString(6, rec.clanId().toString());
                ps.setString(7, rec.placerUuid().toString());
                ps.setLong(8, rec.armedAt());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save landmine " + rec.id(), e);
            }
        });
    }

    public CompletableFuture<Void> deleteLandmine(UUID id) {
        return databaseManager.runAsync(() -> {
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM rc_landmines WHERE id = ?;")) {
                ps.setString(1, id.toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete landmine " + id, e);
            }
        });
    }

    // ==================== DYNAMIC MARKET STATE ====================

    public record MarketStateRecord(String itemId, int buys, int sells) {}

    public CompletableFuture<Map<String, MarketStateRecord>> loadMarketState() {
        return databaseManager.supplyAsync(() -> {
            Map<String, MarketStateRecord> map = new HashMap<>();
            String sql = "SELECT item_id, buys, sells FROM rc_market_state;";
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String id = rs.getString("item_id").toUpperCase(Locale.ROOT);
                    map.put(id, new MarketStateRecord(id, rs.getInt("buys"), rs.getInt("sells")));
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to load market state from SQLite", e);
            }
            return map;
        });
    }

    public CompletableFuture<Void> saveMarketState(String itemId, int buys, int sells) {
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT INTO rc_market_state (item_id, buys, sells)
                VALUES (?, ?, ?)
                ON CONFLICT(item_id) DO UPDATE SET
                    buys = excluded.buys,
                    sells = excluded.sells;
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, itemId.toUpperCase(Locale.ROOT));
                ps.setInt(2, buys);
                ps.setInt(3, sells);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save market state for " + itemId, e);
            }
        });
    }
}

