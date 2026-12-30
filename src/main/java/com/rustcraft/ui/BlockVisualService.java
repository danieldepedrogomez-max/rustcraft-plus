package com.rustcraft.ui;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ContainerLock;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.service.ClanService;
import com.rustcraft.service.ConfigService;
import com.rustcraft.service.LockService;
import com.rustcraft.service.StructureService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Renders 3D custom block models using non-persistent per-player ItemDisplays:
 * - Clan Chest: Tool Cupboard armor shell (green=protected, red=expired, purple=Dragon Egg)
 * - Structure Loot Chests: Military Crate (advanced) & Scrap Crate (common), hidden while looted
 * - Planted C4: 3D tactical C4 block following primed TNT
 *
 * Uses setVisibleByDefault(false) + player.showEntity(...) ONLY for players who have accepted
 * the RustCraft+ Resource Pack, ensuring zero visual glitches for vanilla players.
 */
public class BlockVisualService implements Listener {
    private static final double LOOT_RENDER_DIST_SQ = 32.0 * 32.0;

    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final ClanService clanService;
    private final StructureService structureService;
    private final ResourcePackService resourcePackService;

    private final Map<UUID, ItemDisplay> clanChestDisplays = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> clanChestModelState = new ConcurrentHashMap<>();
    private final Map<Location, ItemDisplay> lootCrateDisplays = new ConcurrentHashMap<>();
    private final Map<String, ItemDisplay> lockDisplays = new ConcurrentHashMap<>();
    private final Map<UUID, ItemDisplay> landmineDisplays = new ConcurrentHashMap<>();
    private final Map<TNTPrimed, ItemDisplay> activeC4Displays = new ConcurrentHashMap<>();
    private final Set<ItemDisplay> tempAirdropDisplays = ConcurrentHashMap.newKeySet();
    private LockService lockService;
    private com.rustcraft.service.LandmineService landmineService;

    private BukkitTask refreshTask;

    public BlockVisualService(JavaPlugin plugin, ConfigService configService, ClanService clanService,
                              StructureService structureService, ResourcePackService resourcePackService) {
        this.plugin = plugin;
        this.configService = configService;
        this.clanService = clanService;
        this.structureService = structureService;
        this.resourcePackService = resourcePackService;
    }

    public void setLockService(LockService lockService) {
        this.lockService = lockService;
    }

    public void setLandmineService(com.rustcraft.service.LandmineService landmineService) {
        this.landmineService = landmineService;
    }

    public void start() {
        stop();
        // Refresh Clan Chest & nearby Loot Crate 3D displays every 3 seconds (60 ticks)
        this.refreshTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickAllVisuals, 40L, 60L);
    }

    public void stop() {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }
        removeAllClanDisplays();
        removeAllLootDisplays();
        removeAllLockDisplays();
        for (ItemDisplay d : landmineDisplays.values()) {
            if (d != null && d.isValid()) d.remove();
        }
        landmineDisplays.clear();
        for (ItemDisplay d : activeC4Displays.values()) {
            if (d != null && d.isValid()) d.remove();
        }
        activeC4Displays.clear();
        for (ItemDisplay d : tempAirdropDisplays) {
            if (d != null && d.isValid()) d.remove();
        }
        tempAirdropDisplays.clear();
    }

    public void refreshAll() {
        removeAllClanDisplays();
        removeAllLootDisplays();
        removeAllLockDisplays();
        if (configService.isRpCustomBlockModels()) {
            tickAllVisuals();
        }
    }

    private void tickAllVisuals() {
        if (!configService.isRpCustomBlockModels()) {
            if (!clanChestDisplays.isEmpty()) removeAllClanDisplays();
            if (!lootCrateDisplays.isEmpty()) removeAllLootDisplays();
            if (!lockDisplays.isEmpty()) removeAllLockDisplays();
            return;
        }
        // Avoid spawning ItemDisplays or sampling neighbor brightness when zero online players have the RP loaded
        boolean anyRpOnline = false;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (resourcePackService == null || resourcePackService.useCustomBlockModels(p.getUniqueId())) {
                anyRpOnline = true;
                break;
            }
        }
        if (!anyRpOnline) {
            return;
        }

        // 1. Sync Clan Chest 3D Tool Cupboards (loaded chunks only)
        Set<UUID> validClanIds = new HashSet<>();
        for (Clan clan : clanService.getAllClans()) {
            validClanIds.add(clan.getId());
            updateClanChestVisual(clan);
        }
        for (UUID oldId : new ArrayList<>(clanChestDisplays.keySet())) {
            if (!validClanIds.contains(oldId)) {
                removeClanChestVisual(oldId);
            }
        }

        // 2. Sync Loot Chest 3D Crates (only when ready & an RP-enabled player is within 32 blocks)
        tickLootCrateVisuals();

        // 3. Sync Padlocks on loaded chests/barrels
        if (lockService != null) {
            for (ContainerLock lock : lockService.getAllLocks()) {
                updateLockVisual(lock);
            }
        }

        // 4. Sync persisted Landmines on loaded chunks (restores 3D visuals after restart / chunk reload)
        if (landmineService != null) {
            for (com.rustcraft.service.LandmineService.PlacedMine mine : landmineService.getActiveMines()) {
                Location mLoc = mine.location();
                if (mLoc.getWorld() == null) continue;
                if (!mLoc.getWorld().isChunkLoaded(Math.floorDiv(mLoc.getBlockX(), 16), Math.floorDiv(mLoc.getBlockZ(), 16))) continue;
                ItemDisplay existing = landmineDisplays.get(mine.id());
                if (existing == null || !existing.isValid()) {
                    spawnLandmineVisual(mine.id(), mLoc);
                } else {
                    syncDisplayVisibility(existing);
                }
            }
        }
    }

    public void updateLockVisual(ContainerLock lock) {
        if (lock == null || !configService.isRpCustomBlockModels()) return;
        World world = Bukkit.getWorld(lock.world());
        if (world == null || !world.isChunkLoaded(Math.floorDiv(lock.x(), 16), Math.floorDiv(lock.z(), 16))) return;

        Location loc = new Location(world, lock.x() + 0.5, lock.y() + 1.18, lock.z() + 0.5);
        ItemDisplay existing = lockDisplays.get(lock.key());
        if (existing == null || !existing.isValid()) {
            ItemDisplay created = spawnPerPlayerBlockDisplay(world, loc, CustomModelIds.PADLOCK_3D, 0.45f);
            lockDisplays.put(lock.key(), created);
        } else {
            syncDisplayVisibility(existing);
        }
    }

    public void removeLockVisual(String key) {
        ItemDisplay d = lockDisplays.remove(key);
        if (d != null && d.isValid()) d.remove();
    }

    public void spawnLandmineVisual(UUID mineId, Location loc) {
        if (mineId == null || loc == null || loc.getWorld() == null || !configService.isRpCustomBlockModels()) return;
        // FIXED ItemDisplay centers model Y=8 at entity origin; model base is Y=0 so offset = 0.5 * scale (+0.005 anti-zfight)
        float scale = 0.65f;
        Location ground = loc.clone().add(0, (0.5 * scale) + 0.005, 0);
        ItemDisplay d = spawnPerPlayerBlockDisplay(loc.getWorld(), ground, CustomModelIds.LANDMINE_3D, scale);
        landmineDisplays.put(mineId, d);
    }

    public void removeLandmineVisual(UUID mineId) {
        ItemDisplay d = landmineDisplays.remove(mineId);
        if (d != null && d.isValid()) d.remove();
    }

    public void spawnTemporaryMilitaryCrate(Location blockLoc, int durationSeconds) {
        if (blockLoc == null || blockLoc.getWorld() == null || !configService.isRpCustomBlockModels()) return;
        World world = blockLoc.getWorld();
        int bx = blockLoc.getBlockX();
        int by = blockLoc.getBlockY();
        int bz = blockLoc.getBlockZ();
        Location center = new Location(world, bx + 0.5, by + 0.5, bz + 0.5);
        ItemDisplay display = spawnPerPlayerBlockDisplay(world, center, CustomModelIds.LOOT_CRATE_MILITARY, 1.002f);
        tempAirdropDisplays.add(display);

        final int[] remainingSeconds = {durationSeconds};
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            remainingSeconds[0]--;
            boolean expired = remainingSeconds[0] <= 0 || !display.isValid();
            boolean crateGone = false;
            if (!expired && world.isChunkLoaded(bx >> 4, bz >> 4)) {
                Block block = world.getBlockAt(bx, by, bz);
                if (block.getType() != Material.BARREL) {
                    crateGone = true;
                } else if (block.getState() instanceof org.bukkit.block.Container container && container.getInventory().isEmpty()) {
                    crateGone = true;
                }
            }
            if (expired || crateGone) {
                tempAirdropDisplays.remove(display);
                if (display.isValid()) display.remove();
                task.cancel();
            } else {
                syncDisplayVisibility(display);
            }
        }, 20L, 20L);
    }

    public void updateClanChestVisual(Clan clan) {
        if (clan == null || !configService.isRpCustomBlockModels()) return;
        Territory t = clan.getTerritory();
        if (t == null) {
            removeClanChestVisual(clan.getId());
            return;
        }
        World world = Bukkit.getWorld(t.getWorld());
        if (world == null) return;
        if (!world.isChunkLoaded(Math.floorDiv(t.getCenterX(), 16), Math.floorDiv(t.getCenterZ(), 16))) {
            return;
        }

        // Ensure solid invisible BARRIER hitbox on the upper half (y + 1) of the 2-block Tool Cupboard
        clanService.ensureClanChestTopHitbox(t);

        int desiredCmd = resolveClanChestCmd(clan);
        Location center = new Location(world, t.getCenterX() + 0.5, t.getCenterY() + 0.5, t.getCenterZ() + 0.5);
        ItemDisplay display = clanChestDisplays.get(clan.getId());

        if (display == null || !display.isValid() || !display.getWorld().equals(world)
                || display.getLocation().distanceSquared(center) > 0.25) {
            removeClanChestVisual(clan.getId());
            display = spawnPerPlayerBlockDisplay(world, center, desiredCmd, 1.002f);
            clanChestDisplays.put(clan.getId(), display);
            clanChestModelState.put(clan.getId(), desiredCmd);
        } else {
            Integer prevCmd = clanChestModelState.get(clan.getId());
            if (prevCmd == null || prevCmd != desiredCmd) {
                display.setItemStack(createModelItem(desiredCmd));
                clanChestModelState.put(clan.getId(), desiredCmd);
            }
            display.setBrightness(sampleSurroundingBrightness(world, t.getCenterX(), t.getCenterY(), t.getCenterZ()));
            syncDisplayVisibility(display);
        }
    }

    public void removeClanChestVisual(UUID clanId) {
        if (clanId == null) return;
        clanChestModelState.remove(clanId);
        ItemDisplay display = clanChestDisplays.remove(clanId);
        if (display != null && display.isValid()) {
            display.remove();
        }
    }

    private int resolveClanChestCmd(Clan clan) {
        if (clan.isDragonEggProtected()) {
            return CustomModelIds.CLAN_CHEST_DRAGON;
        }
        if (clan.isProtectionActive(System.currentTimeMillis())) {
            return CustomModelIds.CLAN_CHEST_PROTECTED;
        }
        return CustomModelIds.CLAN_CHEST_EXPIRED;
    }

    private void tickLootCrateVisuals() {
        if (structureService == null) return;
        structureService.tickExpiredSmallCycles();
        long now = System.currentTimeMillis();

        List<Player> rpPlayers = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (resourcePackService.useCustomBlockModels(p.getUniqueId())) {
                rpPlayers.add(p);
            }
        }

        if (rpPlayers.isEmpty()) {
            if (!lootCrateDisplays.isEmpty()) removeAllLootDisplays();
            return;
        }

        Set<Location> activeLocations = new HashSet<>();
        for (Map.Entry<Location, StructureService.LootChestState> entry : structureService.getTrackedLootChests().entrySet()) {
            Location blockLoc = entry.getKey();
            StructureService.LootChestState state = entry.getValue();
            if (blockLoc == null || blockLoc.getWorld() == null) continue;
            if (!blockLoc.getWorld().isChunkLoaded(blockLoc.getBlockX() >> 4, blockLoc.getBlockZ() >> 4)) {
                removeLootDisplay(blockLoc);
                continue;
            }

            // Hide 3D crate overlay while chest is looted so players immediately see it's empty
            boolean ready = !state.looted || now >= state.nextRefillTime;
            if (!ready) {
                removeLootDisplay(blockLoc);
                continue;
            }

            Location center = blockLoc.clone().add(0.5, 0.5, 0.5);
            boolean anyNearby = false;
            for (Player p : rpPlayers) {
                if (p.getWorld().equals(blockLoc.getWorld())
                        && p.getLocation().distanceSquared(center) <= LOOT_RENDER_DIST_SQ) {
                    anyNearby = true;
                    break;
                }
            }
            if (!anyNearby) {
                removeLootDisplay(blockLoc);
                continue;
            }

            activeLocations.add(blockLoc);
            int cmd = switch (state.tier) {
                case COMMON -> CustomModelIds.LOOT_CRATE_COMMON;
                case MEDICAL -> CustomModelIds.LOOT_CRATE_MEDICAL;
                case MILITARY -> CustomModelIds.LOOT_CRATE_MILITARY;
                case ELITE -> CustomModelIds.LOOT_CRATE_ELITE;
            };
            ItemDisplay existing = lootCrateDisplays.get(blockLoc);
            if (existing == null || !existing.isValid()) {
                ItemDisplay created = spawnPerPlayerBlockDisplay(blockLoc.getWorld(), center, cmd, 1.002f);
                lootCrateDisplays.put(blockLoc, created);
            } else {
                existing.setBrightness(sampleSurroundingBrightness(blockLoc.getWorld(),
                        blockLoc.getBlockX(), blockLoc.getBlockY(), blockLoc.getBlockZ()));
                syncDisplayVisibility(existing);
            }
        }

        for (Location oldLoc : new ArrayList<>(lootCrateDisplays.keySet())) {
            if (!activeLocations.contains(oldLoc)) {
                removeLootDisplay(oldLoc);
            }
        }
    }

    public void hideLootCrateVisual(Location blockLoc) {
        if (blockLoc != null) {
            removeLootDisplay(blockLoc);
        }
    }

    private void removeLootDisplay(Location loc) {
        ItemDisplay d = lootCrateDisplays.remove(loc);
        if (d != null && d.isValid()) d.remove();
    }

    public void attachC4Model(TNTPrimed tnt) {
        if (tnt == null || !tnt.isValid() || !configService.isRpCustomBlockModels()) return;
        World world = tnt.getWorld();
        float scale = 0.85f;
        double yOffset = 0.5 * scale; // c4_planted base sits flush at Y=0 -> rests cleanly on block surface
        Location startLoc = tnt.getLocation().clone().add(0, yOffset, 0);

        ItemDisplay display = spawnPerPlayerBlockDisplay(world, startLoc, CustomModelIds.C4_PLANTED, scale);
        activeC4Displays.put(tnt, display);
        syncC4Visibility(tnt, display);

        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!tnt.isValid() || tnt.isDead() || tnt.getFuseTicks() <= 0) {
                activeC4Displays.remove(tnt);
                if (display.isValid()) display.remove();
                task.cancel();
                return;
            }
            if (display.isValid()) {
                display.teleport(tnt.getLocation().clone().add(0, yOffset, 0));
                syncC4Visibility(tnt, display);
            }
        }, 0L, 2L);
    }

    private void syncC4Visibility(TNTPrimed tnt, ItemDisplay display) {
        if (tnt == null || !tnt.isValid() || display == null || !display.isValid() || resourcePackService == null) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (resourcePackService.useCustomBlockModels(p.getUniqueId())) {
                p.hideEntity(plugin, tnt);
                p.showEntity(plugin, display);
            } else {
                p.showEntity(plugin, tnt);
                p.hideEntity(plugin, display);
            }
        }
    }

    /**
     * Reveals all active 3D ItemDisplays to a player right after they load the Resource Pack.
     */
    public void syncVisibilityForPlayer(Player player) {
        if (player == null || !player.isOnline()) return;
        boolean show = resourcePackService.useCustomBlockModels(player.getUniqueId());
        for (ItemDisplay d : clanChestDisplays.values()) {
            if (d != null && d.isValid()) {
                if (show) player.showEntity(plugin, d);
                else player.hideEntity(plugin, d);
            }
        }
        for (ItemDisplay d : lootCrateDisplays.values()) {
            if (d != null && d.isValid()) {
                if (show) player.showEntity(plugin, d);
                else player.hideEntity(plugin, d);
            }
        }
        for (ItemDisplay d : lockDisplays.values()) {
            if (d != null && d.isValid()) {
                if (show) player.showEntity(plugin, d);
                else player.hideEntity(plugin, d);
            }
        }
        for (ItemDisplay d : landmineDisplays.values()) {
            if (d != null && d.isValid()) {
                if (show) player.showEntity(plugin, d);
                else player.hideEntity(plugin, d);
            }
        }
        for (Map.Entry<TNTPrimed, ItemDisplay> e : activeC4Displays.entrySet()) {
            TNTPrimed tnt = e.getKey();
            ItemDisplay d = e.getValue();
            if (d != null && d.isValid()) {
                if (show) player.showEntity(plugin, d);
                else player.hideEntity(plugin, d);
            }
            if (tnt != null && tnt.isValid()) {
                if (show) player.hideEntity(plugin, tnt);
                else player.showEntity(plugin, tnt);
            }
        }
        if (show) {
            tickLootCrateVisuals();
        }
    }

    private ItemDisplay spawnPerPlayerBlockDisplay(World world, Location center, int cmd, float scale) {
        Display.Brightness brightness = sampleSurroundingBrightness(world,
                center.getBlockX(), center.getBlockY(), center.getBlockZ());
        ItemDisplay display = world.spawn(center, ItemDisplay.class, id -> {
            id.setPersistent(false);
            id.setVisibleByDefault(false);
            id.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            id.setItemStack(createModelItem(cmd));
            id.setBrightness(brightness);
            id.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f),
                    new AxisAngle4f(0f, 0f, 1f, 0f),
                    new Vector3f(scale, scale, scale),
                    new AxisAngle4f(0f, 0f, 1f, 0f)
            ));
        });
        syncDisplayVisibility(display);
        return display;
    }

    /**
     * Samples the ambient block & sky light of neighboring air blocks so ItemDisplays
     * sitting inside solid blocks (Barrel/Chest) render with true natural lighting
     * instead of pitch-black light level 0.
     */
    private static Display.Brightness sampleSurroundingBrightness(World world, int bx, int by, int bz) {
        int maxBlock = 4; // subtle floor so LED console remains legible in dark bunkers
        int maxSky = 0;
        int[][] offsets = {
                {0, 1, 0}, {0, 2, 0},
                {1, 0, 0}, {-1, 0, 0},
                {0, 0, 1}, {0, 0, -1},
                {1, 1, 0}, {-1, 1, 0},
                {0, 1, 1}, {0, 1, -1}
        };
        for (int[] off : offsets) {
            int y = by + off[1];
            if (y < world.getMinHeight() || y >= world.getMaxHeight()) continue;
            int nx = bx + off[0];
            int nz = bz + off[2];
            if (!world.isChunkLoaded(nx >> 4, nz >> 4)) continue;
            Block neighbor = world.getBlockAt(nx, y, nz);
            if (!neighbor.getType().isOccluding()) {
                maxBlock = Math.max(maxBlock, neighbor.getLightFromBlocks());
                maxSky = Math.max(maxSky, neighbor.getLightFromSky());
            }
        }
        return new Display.Brightness(Math.min(15, maxBlock), Math.min(15, maxSky));
    }

    private void syncDisplayVisibility(ItemDisplay display) {
        if (display == null || !display.isValid() || resourcePackService == null) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (resourcePackService.useCustomBlockModels(p.getUniqueId())) {
                p.showEntity(plugin, display);
            } else {
                p.hideEntity(plugin, display);
            }
        }
    }

    public static ItemStack createModelItem(int cmd) {
        ItemStack stack = new ItemStack(Material.PAPER, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            applyCustomModelData(meta, cmd);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public static void applyCustomModelData(ItemMeta meta, int cmd) {
        if (meta == null) return;
        CustomModelDataComponent comp = meta.getCustomModelDataComponent();
        comp.setFloats(List.of((float) cmd));
        meta.setCustomModelDataComponent(comp);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!configService.isRpCustomBlockModels()) return;
        String worldName = event.getWorld().getName();
        int cx = event.getChunk().getX();
        int cz = event.getChunk().getZ();
        for (Clan clan : clanService.getAllClans()) {
            Territory t = clan.getTerritory();
            if (t != null && t.getWorld().equalsIgnoreCase(worldName)
                    && Math.floorDiv(t.getCenterX(), 16) == cx
                    && Math.floorDiv(t.getCenterZ(), 16) == cz) {
                updateClanChestVisual(clan);
            }
        }
        // Immediately restore 3D visuals for rehydrated loot crates in this chunk
        if (structureService != null) {
            long now = System.currentTimeMillis();
            for (Map.Entry<Location, StructureService.LootChestState> entry : structureService.getTrackedLootChests().entrySet()) {
                Location blockLoc = entry.getKey();
                StructureService.LootChestState state = entry.getValue();
                if (blockLoc == null || blockLoc.getWorld() == null) continue;
                if (!blockLoc.getWorld().getName().equalsIgnoreCase(worldName)) continue;
                if ((blockLoc.getBlockX() >> 4) != cx || (blockLoc.getBlockZ() >> 4) != cz) continue;
                boolean ready = !state.looted || now >= state.nextRefillTime;
                if (!ready) {
                    removeLootDisplay(blockLoc);
                    continue;
                }
                Location center = blockLoc.clone().add(0.5, 0.5, 0.5);
                boolean anyNearby = false;
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (resourcePackService.useCustomBlockModels(p.getUniqueId())
                            && p.getWorld().equals(blockLoc.getWorld())
                            && p.getLocation().distanceSquared(center) <= LOOT_RENDER_DIST_SQ) {
                        anyNearby = true;
                        break;
                    }
                }
                if (!anyNearby) continue;
                int cmd = switch (state.tier) {
                    case COMMON -> CustomModelIds.LOOT_CRATE_COMMON;
                    case MEDICAL -> CustomModelIds.LOOT_CRATE_MEDICAL;
                    case MILITARY -> CustomModelIds.LOOT_CRATE_MILITARY;
                    case ELITE -> CustomModelIds.LOOT_CRATE_ELITE;
                };
                ItemDisplay existing = lootCrateDisplays.get(blockLoc);
                if (existing == null || !existing.isValid()) {
                    ItemDisplay created = spawnPerPlayerBlockDisplay(blockLoc.getWorld(), center, cmd, 1.002f);
                    lootCrateDisplays.put(blockLoc, created);
                } else {
                    existing.setBrightness(sampleSurroundingBrightness(blockLoc.getWorld(),
                            blockLoc.getBlockX(), blockLoc.getBlockY(), blockLoc.getBlockZ()));
                    syncDisplayVisibility(existing);
                }
            }
        }
        // Restore lock & landmine visuals inside the newly loaded chunk
        if (lockService != null) {
            for (ContainerLock lock : lockService.getAllLocks()) {
                if (lock.world().equalsIgnoreCase(worldName)
                        && Math.floorDiv(lock.x(), 16) == cx
                        && Math.floorDiv(lock.z(), 16) == cz) {
                    updateLockVisual(lock);
                }
            }
        }
        if (landmineService != null) {
            for (com.rustcraft.service.LandmineService.PlacedMine mine : landmineService.getActiveMines()) {
                Location mLoc = mine.location();
                if (mLoc.getWorld() != null && mLoc.getWorld().getName().equalsIgnoreCase(worldName)
                        && (mLoc.getBlockX() >> 4) == cx && (mLoc.getBlockZ() >> 4) == cz) {
                    ItemDisplay existing = landmineDisplays.get(mine.id());
                    if (existing == null || !existing.isValid()) {
                        spawnLandmineVisual(mine.id(), mLoc);
                    } else {
                        syncDisplayVisibility(existing);
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        String worldName = event.getWorld().getName();
        int cx = event.getChunk().getX();
        int cz = event.getChunk().getZ();

        for (Location loc : new ArrayList<>(lootCrateDisplays.keySet())) {
            if (loc.getWorld() != null && loc.getWorld().getName().equalsIgnoreCase(worldName)
                    && (loc.getBlockX() >> 4) == cx && (loc.getBlockZ() >> 4) == cz) {
                removeLootDisplay(loc);
            }
        }
        for (Map.Entry<UUID, ItemDisplay> e : new ArrayList<>(clanChestDisplays.entrySet())) {
            ItemDisplay d = e.getValue();
            if (d != null && d.getWorld().getName().equalsIgnoreCase(worldName)
                    && (d.getLocation().getBlockX() >> 4) == cx && (d.getLocation().getBlockZ() >> 4) == cz) {
                clanChestDisplays.remove(e.getKey());
                clanChestModelState.remove(e.getKey());
                if (d.isValid()) d.remove();
            }
        }
        for (Map.Entry<String, ItemDisplay> e : new ArrayList<>(lockDisplays.entrySet())) {
            ItemDisplay d = e.getValue();
            if (d != null && d.getWorld().getName().equalsIgnoreCase(worldName)
                    && (d.getLocation().getBlockX() >> 4) == cx && (d.getLocation().getBlockZ() >> 4) == cz) {
                lockDisplays.remove(e.getKey());
                if (d.isValid()) d.remove();
            }
        }
        for (Map.Entry<UUID, ItemDisplay> e : new ArrayList<>(landmineDisplays.entrySet())) {
            ItemDisplay d = e.getValue();
            if (d != null && d.getWorld().getName().equalsIgnoreCase(worldName)
                    && (d.getLocation().getBlockX() >> 4) == cx && (d.getLocation().getBlockZ() >> 4) == cz) {
                landmineDisplays.remove(e.getKey());
                if (d.isValid()) d.remove();
            }
        }
    }

    private void removeAllClanDisplays() {
        for (Clan clan : clanService.getAllClans()) {
            clanService.clearClanChestTopHitbox(clan.getTerritory());
        }
        for (ItemDisplay d : clanChestDisplays.values()) {
            if (d != null && d.isValid()) d.remove();
        }
        clanChestDisplays.clear();
        clanChestModelState.clear();
    }

    private void removeAllLootDisplays() {
        for (ItemDisplay d : lootCrateDisplays.values()) {
            if (d != null && d.isValid()) d.remove();
        }
        lootCrateDisplays.clear();
    }

    private void removeAllLockDisplays() {
        for (ItemDisplay d : lockDisplays.values()) {
            if (d != null && d.isValid()) d.remove();
        }
        lockDisplays.clear();
    }
}
