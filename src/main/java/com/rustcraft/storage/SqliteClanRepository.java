package com.rustcraft.storage;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.domain.model.Territory;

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
                String selectClans = "SELECT id, name, tag, level, created_at, balance, kills, war_wins, war_losses, resupply_expires_at, dragon_egg_protected FROM rc_clans;";
                try (PreparedStatement ps = conn.prepareStatement(selectClans);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID id = UUID.fromString(rs.getString("id"));
                        String name = rs.getString("name");
                        String tag = rs.getString("tag");
                        int level = rs.getInt("level");
                        long createdAt = rs.getLong("created_at");

                        Clan clan = new Clan(id, name, tag, level, createdAt);
                        clan.setBalance(rs.getDouble("balance"));
                        clan.setKills(rs.getInt("kills"));
                        clan.setWarWins(rs.getInt("war_wins"));
                        clan.setWarLosses(rs.getInt("war_losses"));
                        clan.setResupplyExpiresAt(rs.getLong("resupply_expires_at"));
                        clan.setDragonEggProtected(rs.getBoolean("dragon_egg_protected"));
                        clans.put(id, clan);
                    }
                }

                // 2. Load Members
                String selectMembers = "SELECT uuid, name, clan_id, role, joined_at, last_seen FROM rc_members;";
                try (PreparedStatement ps = conn.prepareStatement(selectMembers);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID uuid = UUID.fromString(rs.getString("uuid"));
                        String name = rs.getString("name");
                        UUID clanId = UUID.fromString(rs.getString("clan_id"));
                        ClanRole role = ClanRole.valueOf(rs.getString("role"));
                        long joinedAt = rs.getLong("joined_at");
                        long lastSeen = rs.getLong("last_seen");

                        Clan clan = clans.get(clanId);
                        if (clan != null) {
                            ClanMember member = new ClanMember(uuid, name, clanId, role, joinedAt, lastSeen);
                            clan.addMember(member);
                        }
                    }
                }

                // 3. Load Territories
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

            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to load clans from SQLite", e);
            }

            return clans;
        });
    }

    public CompletableFuture<Void> saveClan(Clan clan) {
        return databaseManager.runAsync(() -> {
            String sql = """
                INSERT INTO rc_clans (id, name, tag, level, created_at, balance, kills, war_wins, war_losses, resupply_expires_at, dragon_egg_protected)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    name = excluded.name,
                    tag = excluded.tag,
                    level = excluded.level,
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
                ps.setLong(5, clan.getCreatedAt());
                ps.setDouble(6, clan.getBalance());
                ps.setInt(7, clan.getKills());
                ps.setInt(8, clan.getWarWins());
                ps.setInt(9, clan.getWarLosses());
                ps.setLong(10, clan.getResupplyExpiresAt());
                ps.setBoolean(11, clan.isDragonEggProtected());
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
                INSERT INTO rc_members (uuid, name, clan_id, role, joined_at, last_seen)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(uuid) DO UPDATE SET
                    name = excluded.name,
                    clan_id = excluded.clan_id,
                    role = excluded.role,
                    last_seen = excluded.last_seen;
            """;
            try (Connection conn = databaseManager.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, member.getUniqueId().toString());
                ps.setString(2, member.getName());
                ps.setString(3, member.getClanId().toString());
                ps.setString(4, member.getRole().name());
                ps.setLong(5, member.getJoinedAt());
                ps.setLong(6, member.getLastSeen());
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
}
