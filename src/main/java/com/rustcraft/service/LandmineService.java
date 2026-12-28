package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.storage.SqliteClanRepository;
import com.rustcraft.ui.BlockVisualService;
import com.rustcraft.ui.HudService;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rust-style tactical Landmines placed inside clan territory:
 * - Persisted in SQLite across server restarts
 * - 3 second arming delay
 * - Renders a subtle 3D disc ItemDisplay on the ground for RP players
 * - Detonates when an ENEMY steps within 1.3 blocks (allies walk over safely)
 * - Allies can safely disarm & pick up their clan's mines via Shift+Right-Click (empty hand)
 * - Deals burst damage + knockback without destroying clan blocks
 */
public class LandmineService {
    public record PlacedMine(UUID id, Location location, UUID clanId, UUID placerUuid, long armedAtMillis) {}

    private final JavaPlugin plugin;
    private final ClanService clanService;
    private final LocalizationService localizationService;
    private final SqliteClanRepository repository;
    private final HudService hudService;
    private final BlockVisualService blockVisualService;

    private final Map<UUID, PlacedMine> activeMines = new ConcurrentHashMap<>();
    private BukkitTask scanTask;

    public LandmineService(JavaPlugin plugin, ClanService clanService, LocalizationService localizationService,
                           SqliteClanRepository repository, HudService hudService, BlockVisualService blockVisualService) {
        this.plugin = plugin;
        this.clanService = clanService;
        this.localizationService = localizationService;
        this.repository = repository;
        this.hudService = hudService;
        this.blockVisualService = blockVisualService;
    }

    public void initialize() {
        activeMines.clear();
        if (repository == null) return;
        List<SqliteClanRepository.LandmineRecord> loaded = repository.loadAllLandmines().join();
        if (loaded != null) {
            for (SqliteClanRepository.LandmineRecord rec : loaded) {
                World w = Bukkit.getWorld(rec.world());
                if (w == null) continue;
                Location loc = new Location(w, rec.x() + 0.5, rec.y(), rec.z() + 0.5);
                activeMines.put(rec.id(), new PlacedMine(rec.id(), loc, rec.clanId(), rec.placerUuid(), rec.armedAt()));
            }
        }
        plugin.getLogger().info("Loaded " + activeMines.size() + " persisted landmines.");
    }

    public void start() {
        if (scanTask != null) {
            scanTask.cancel();
            scanTask = null;
        }
        this.scanTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickMines, 10L, 5L);
    }

    public void stop() {
        if (scanTask != null) {
            scanTask.cancel();
            scanTask = null;
        }
        for (UUID id : new ArrayList<>(activeMines.keySet())) {
            if (blockVisualService != null) blockVisualService.removeLandmineVisual(id);
        }
        activeMines.clear();
    }

    public boolean placeMine(Player placer, Location blockCenterTop) {
        if (placer == null || blockCenterTop == null || blockCenterTop.getWorld() == null) return false;
        Clan playerClan = clanService.getClanByPlayer(placer.getUniqueId());
        Clan territoryClan = clanService.getClanAtLocation(blockCenterTop);
        if (playerClan == null || territoryClan == null || !playerClan.getId().equals(territoryClan.getId())) {
            localizationService.sendMessage(placer, "landmine-must-be-in-territory");
            return false;
        }
        Location snapped = new Location(blockCenterTop.getWorld(),
                blockCenterTop.getBlockX() + 0.5, blockCenterTop.getBlockY(), blockCenterTop.getBlockZ() + 0.5);
        for (PlacedMine existing : activeMines.values()) {
            Location el = existing.location();
            if (el.getWorld() != null && el.getWorld().equals(snapped.getWorld())
                    && el.getBlockX() == snapped.getBlockX()
                    && el.getBlockY() == snapped.getBlockY()
                    && el.getBlockZ() == snapped.getBlockZ()) {
                return false;
            }
        }
        UUID id = UUID.randomUUID();
        long armedAt = System.currentTimeMillis() + 3000L;
        PlacedMine mine = new PlacedMine(id, snapped, playerClan.getId(), placer.getUniqueId(), armedAt);
        activeMines.put(id, mine);
        if (repository != null) {
            repository.saveLandmine(new SqliteClanRepository.LandmineRecord(
                    id, snapped.getWorld().getName(), snapped.getBlockX(), snapped.getBlockY(), snapped.getBlockZ(),
                    playerClan.getId(), placer.getUniqueId(), armedAt));
        }
        if (blockVisualService != null) blockVisualService.spawnLandmineVisual(id, snapped);
        if (hudService != null) hudService.playSoundAt(snapped, "lock-click", 1.3f);
        localizationService.sendMessage(placer, "landmine-placed");
        return true;
    }

    /**
     * Allows a clan ally to safely disarm and pick up a landmine on or directly above the clicked block.
     */
    public boolean tryDisarmNear(Player ally, Location clickedBlockLoc) {
        if (ally == null || clickedBlockLoc == null || clickedBlockLoc.getWorld() == null) return false;
        Clan allyClan = clanService.getClanByPlayer(ally.getUniqueId());
        if (allyClan == null) return false;

        Location checkCenter = clickedBlockLoc.clone().add(0.5, 1.0, 0.5);
        for (PlacedMine mine : new ArrayList<>(activeMines.values())) {
            if (!mine.clanId().equals(allyClan.getId())) continue;
            if (!mine.location().getWorld().equals(clickedBlockLoc.getWorld())) continue;
            if (mine.location().distanceSquared(checkCenter) <= 1.5
                    || mine.location().distanceSquared(clickedBlockLoc.clone().add(0.5, 0.0, 0.5)) <= 1.5) {
                activeMines.remove(mine.id());
                if (repository != null) repository.deleteLandmine(mine.id());
                if (blockVisualService != null) blockVisualService.removeLandmineVisual(mine.id());
                if (hudService != null) hudService.playSoundAt(mine.location(), "lock-click", 0.9f);
                localizationService.sendMessage(ally, "landmine-disarmed");
                return true;
            }
        }
        return false;
    }

    public Collection<PlacedMine> getActiveMines() {
        return Collections.unmodifiableCollection(activeMines.values());
    }

    private void tickMines() {
        if (activeMines.isEmpty()) return;
        long now = System.currentTimeMillis();
        Collection<? extends Player> online = Bukkit.getOnlinePlayers();
        if (online.isEmpty()) return;

        List<Player> candidates = new ArrayList<>(online.size());
        List<Location> candidateLocs = new ArrayList<>(online.size());
        for (Player target : online) {
            if (!target.isOnline() || target.isDead()) continue;
            if (target.getGameMode() == GameMode.CREATIVE || target.getGameMode() == GameMode.SPECTATOR) continue;
            candidates.add(target);
            candidateLocs.add(target.getLocation());
        }
        if (candidates.isEmpty()) return;

        for (PlacedMine mine : activeMines.values()) {
            if (now < mine.armedAtMillis()) continue;
            Location loc = mine.location();
            World mineWorld = loc.getWorld();
            if (mineWorld == null) continue;
            if (!mineWorld.isChunkLoaded(Math.floorDiv(loc.getBlockX(), 16), Math.floorDiv(loc.getBlockZ(), 16))) {
                continue;
            }

            for (int i = 0; i < candidates.size(); i++) {
                Location tLoc = candidateLocs.get(i);
                if (!mineWorld.equals(tLoc.getWorld())) continue;
                if (tLoc.distanceSquared(loc) > 1.75) continue;

                Player target = candidates.get(i);
                // Safe for clan allies
                Clan targetClan = clanService.getClanByPlayer(target.getUniqueId());
                if (targetClan != null && targetClan.getId().equals(mine.clanId())) continue;

                detonate(mine, target);
                break;
            }
        }
    }

    public void purgeClan(UUID clanId) {
        if (clanId == null) return;
        for (PlacedMine mine : new ArrayList<>(activeMines.values())) {
            if (clanId.equals(mine.clanId())) {
                activeMines.remove(mine.id());
                if (repository != null) repository.deleteLandmine(mine.id());
                if (blockVisualService != null) blockVisualService.removeLandmineVisual(mine.id());
            }
        }
    }

    private void detonate(PlacedMine mine, Player victim) {
        activeMines.remove(mine.id());
        if (repository != null) repository.deleteLandmine(mine.id());
        if (blockVisualService != null) blockVisualService.removeLandmineVisual(mine.id());

        Location loc = mine.location();
        World world = loc.getWorld();
        if (world != null) {
            world.spawnParticle(Particle.EXPLOSION, loc, 2, 0.3, 0.3, 0.3, 0.05);
            world.spawnParticle(Particle.FLAME, loc, 16, 0.5, 0.3, 0.5, 0.08);
            world.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 1.2f);
        }

        // Tactical explosion without breaking clan territory blocks (credit placer if online)
        Player placer = Bukkit.getPlayer(mine.placerUuid());
        if (placer != null && placer.isOnline()) {
            victim.damage(10.0, placer);
        } else {
            victim.damage(10.0);
        }
        victim.setVelocity(new Vector(0, 0.65, 0));
        localizationService.sendMessage(victim, "landmine-triggered");
    }
}
