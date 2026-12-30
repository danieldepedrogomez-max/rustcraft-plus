package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.domain.service.BaseUpkeepCalculator;
import com.rustcraft.domain.service.ResupplyManager;
import com.rustcraft.domain.service.TerritoryValuationService;
import com.rustcraft.storage.SqliteClanRepository;
import com.rustcraft.ui.HudService;
import com.rustcraft.ui.WorldEffectsService;
import org.bukkit.Bukkit;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Rust-style Resupply & Dynamic Base Upkeep service:
 * - Captures thread-safe ChunkSnapshots across the ENTIRE territory radius (zero 24-block cap!)
 *   and counts wood/stone/metal blocks & containers asynchronously off the main thread.
 * - Respects resupply.require-activity-previous-cycle (exempts inactive clans from resource drain).
 * - Computes FULL protection duration from already-paid time + ALL materials stocked in the Clan Barrel.
 */
public class ResupplyService {
    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final LocalizationService localizationService;
    private final ClanService clanService;
    private final SqliteClanRepository repository;
    private final Logger logger;

    private EconomyService economyService;
    private ClanProgressionService progressionService;
    private HudService hudService;
    private WorldEffectsService worldEffectsService;

    private final Set<UUID> warnedExpiringSoon = ConcurrentHashMap.newKeySet();
    private final Map<UUID, BaseUpkeepCalculator.BaseFootprint> cachedFootprints = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> cachedFullCycles = new ConcurrentHashMap<>();
    /** End timestamp of the clan's already-paid current upkeep cycle (prevents losing time right after consuming 1 cycle). */
    private final Map<UUID, Long> paidCycleEndsAt = new ConcurrentHashMap<>();

    private Map<String, Integer> baseRequiredItems = new LinkedHashMap<>();
    private ResupplyManager resupplyManager;
    private TerritoryValuationService valuationService;
    private BukkitTask scheduledTask;

    public ResupplyService(JavaPlugin plugin, ConfigService configService, LocalizationService localizationService,
                           ClanService clanService, SqliteClanRepository repository) {
        this.plugin = plugin;
        this.configService = configService;
        this.localizationService = localizationService;
        this.clanService = clanService;
        this.repository = repository;
        this.logger = plugin.getLogger();
        reload();
    }

    public void setEconomyService(EconomyService economyService) { this.economyService = economyService; }
    public void setProgressionService(ClanProgressionService progressionService) { this.progressionService = progressionService; }
    public void setHudService(HudService hudService) { this.hudService = hudService; }
    public void setWorldEffectsService(WorldEffectsService worldEffectsService) { this.worldEffectsService = worldEffectsService; }

    public void reload() {
        Map<String, Integer> requiredItems = new LinkedHashMap<>();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("resupply.required-items");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                int val = sec.getInt(key);
                if (val > 0) {
                    requiredItems.put(key.toUpperCase(), val);
                }
            }
        }
        if (requiredItems.isEmpty()) {
            requiredItems.put("IRON_INGOT", 5);
            requiredItems.put("OAK_LOG", 16);
            requiredItems.put("COBBLESTONE", 16);
        }
        this.baseRequiredItems = requiredItems;

        this.resupplyManager = new ResupplyManager(
                requiredItems,
                configService.getResupplyCycleSeconds(),
                configService.isResupplyRequireActivity()
        );

        Map<String, Double> itemValuesConfig = new HashMap<>();
        ConfigurationSection valSec = plugin.getConfig().getConfigurationSection("economy.item-values");
        if (valSec != null) {
            for (String key : valSec.getKeys(false)) {
                double val = valSec.getDouble(key);
                if (val > 0) {
                    itemValuesConfig.put(key.toUpperCase(), val);
                }
            }
        }
        this.valuationService = new TerritoryValuationService(itemValuesConfig);
    }

    public void start() {
        if (scheduledTask != null) {
            scheduledTask.cancel();
        }
        // Check every 60 seconds (1200 ticks) on main thread
        scheduledTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkAllClansResupply, 1200L, 1200L);
    }

    public void stop() {
        if (scheduledTask != null) {
            scheduledTask.cancel();
            scheduledTask = null;
        }
    }

    public void purgeClan(UUID clanId) {
        if (clanId == null) return;
        warnedExpiringSoon.remove(clanId);
        cachedFootprints.remove(clanId);
        cachedFullCycles.remove(clanId);
        paidCycleEndsAt.remove(clanId);
    }

    public int getCachedFullCycles(UUID clanId) {
        return clanId != null ? cachedFullCycles.getOrDefault(clanId, 0) : 0;
    }

    public void checkAllClansResupply() {
        long now = System.currentTimeMillis();
        long cycleMillis = configService.getResupplyCycleSeconds() * 1000L;

        for (Clan clan : clanService.getAllClans()) {
            Territory territory = clan.getTerritory();
            if (territory == null) continue;

            // Trigger full-territory async ChunkSnapshot footprint refresh (non-blocking)
            triggerAsyncFootprintScan(clan);
            BaseUpkeepCalculator.BaseFootprint footprint = cachedFootprints.getOrDefault(
                    clan.getId(), new BaseUpkeepCalculator.BaseFootprint(0, 0, 0, 0));

            if (clan.isDragonEggProtected()) continue;

            Map<String, Integer> costPerCycle = getDynamicCostPerCycle(clan, footprint);
            Map<String, Integer> barrelContents = getChestContents(territory);
            // If the Clan Barrel's chunk is unloaded, skip upkeep evaluation to avoid falsely wiping protection!
            if (barrelContents == null) continue;
            BigDecimal territoryVal = valuationService.calculateTotalValue(barrelContents);
            clan.setCachedTerritoryValue(territoryVal);
            BaseUpkeepCalculator.UpkeepCoverage coverage = BaseUpkeepCalculator.calculateCoverage(
                    costPerCycle, barrelContents, configService.getResupplyCycleSeconds()
            );
            cachedFullCycles.put(clan.getId(), coverage.fullCyclesCovered());

            // Initialize already-paid cycle window without wiping pre-existing protection on server restart
            long paidUntil = paidCycleEndsAt.computeIfAbsent(clan.getId(), id -> {
                long existing = clan.getResupplyExpiresAt();
                if (existing > now) {
                    return Math.min(existing, now + cycleMillis);
                }
                return now;
            });

            // When the currently paid cycle has finished, check activity exemption or consume 1 cycle
            if (now >= paidUntil) {
                boolean exemptInactive = configService.isResupplyRequireActivity() && !wasClanActiveInLastCycle(clan, now, cycleMillis);
                if (exemptInactive) {
                    // Inactive clan exemption: roll protection forward without draining barrel
                    paidUntil = now + cycleMillis;
                    paidCycleEndsAt.put(clan.getId(), paidUntil);
                } else if (coverage.fullCyclesCovered() >= 1) {
                    consumeItemsFromChest(territory, costPerCycle);
                    paidUntil = now + cycleMillis;
                    paidCycleEndsAt.put(clan.getId(), paidUntil);
                    if (economyService != null) {
                        economyService.processTerritoryTax(clan, territoryVal, valuationService);
                    }
                    if (progressionService != null) {
                        progressionService.awardXp(clan, 10L, null);
                    }
                    // Recalculate remaining stock coverage after consuming 1 cycle
                    Map<String, Integer> refreshed = getChestContents(territory);
                    if (refreshed != null) {
                        barrelContents = refreshed;
                    }
                    coverage = BaseUpkeepCalculator.calculateCoverage(
                            costPerCycle, barrelContents, configService.getResupplyCycleSeconds()
                    );
                } else {
                    paidUntil = now;
                    paidCycleEndsAt.put(clan.getId(), now);
                }
            }

            // Total protection = remaining already-paid cycle + ALL stocked cycles inside the Clan Barrel!
            long paidRemaining = Math.max(0L, paidUntil - now);
            long totalCoveredMillis = paidRemaining + coverage.totalCoveredMillis();
            long newExpires = now + totalCoveredMillis;
            boolean wasProtected = clan.isProtectionActive(now);
            clan.setResupplyExpiresAt(newExpires);

            long remaining = newExpires - now;
            if (remaining > 0 && remaining <= 300_000L) {
                if (warnedExpiringSoon.add(clan.getId()) && hudService != null) {
                    hudService.onUpkeepWarningSoon(clan, remaining);
                }
            } else if (remaining > 300_000L) {
                warnedExpiringSoon.remove(clan.getId());
            } else if (remaining <= 0 && wasProtected) {
                warnedExpiringSoon.remove(clan.getId());
                clanService.broadcastToClan(clan, "resupply-status-expired");
                if (hudService != null) hudService.onUpkeepExpired(clan);
            }

            repository.saveClan(clan);
            if (worldEffectsService != null) worldEffectsService.updateHologram(clan);
            if (clanService.getDynmapHook() != null) clanService.getDynmapHook().updateTerritory(clan);
        }
    }

    /**
     * Recalculates total protection duration immediately from ALL materials currently inside the Clan Barrel.
     * Called whenever a member closes the Clan Barrel or inspects it with the Clan Hammer.
     */
    public BaseUpkeepCalculator.UpkeepCoverage recalculateTotalCoverage(Clan clan, boolean refreshVisuals) {
        BaseUpkeepCalculator.BaseFootprint footprint = getOrScanFootprint(clan, false);
        Map<String, Integer> costPerCycle = getDynamicCostPerCycle(clan, footprint);
        Map<String, Integer> contents = getChestContents(clan.getTerritory());
        if (contents == null) {
            return BaseUpkeepCalculator.calculateCoverage(
                    costPerCycle, Collections.emptyMap(), configService.getResupplyCycleSeconds()
            );
        }
        BaseUpkeepCalculator.UpkeepCoverage coverage = BaseUpkeepCalculator.calculateCoverage(
                costPerCycle, contents, configService.getResupplyCycleSeconds()
        );

        long now = System.currentTimeMillis();
        long cycleMillis = configService.getResupplyCycleSeconds() * 1000L;
        if (!clan.isDragonEggProtected()) {
            long paidUntil = paidCycleEndsAt.computeIfAbsent(clan.getId(), id -> {
                long existing = clan.getResupplyExpiresAt();
                return existing > now ? Math.min(existing, now + cycleMillis) : now;
            });
            long paidRemaining = Math.max(0L, paidUntil - now);
            long coveredUntil = now + paidRemaining + coverage.totalCoveredMillis();
            clan.setResupplyExpiresAt(coveredUntil);
            clan.setCachedTerritoryValue(valuationService.calculateTotalValue(contents));
            repository.saveClan(clan);
        }

        if (refreshVisuals) {
            if (worldEffectsService != null) worldEffectsService.updateHologram(clan);
            if (clanService.getDynmapHook() != null) clanService.getDynmapHook().updateTerritory(clan);
        }
        return coverage;
    }

    private boolean wasClanActiveInLastCycle(Clan clan, long now, long cycleMillis) {
        for (ClanMember m : clan.getMembers().values()) {
            Player online = Bukkit.getPlayer(m.getUniqueId());
            if (online != null && online.isOnline()) return true;
            if ((now - m.getLastSeen()) <= cycleMillis) return true;
        }
        return false;
    }

    public BaseUpkeepCalculator.BaseFootprint getOrScanFootprint(Clan clan, boolean forceRescan) {
        BaseUpkeepCalculator.BaseFootprint cached = cachedFootprints.get(clan.getId());
        if (forceRescan || cached == null) {
            triggerAsyncFootprintScan(clan);
        }
        return cached != null ? cached : new BaseUpkeepCalculator.BaseFootprint(0, 0, 0, 0);
    }

    /**
     * Captures thread-safe ChunkSnapshots for ALL loaded chunks across the clan's ENTIRE territory radius
     * on the main thread (microseconds), then counts built wood/stone/metal blocks and containers
     * asynchronously off the main thread so even a 135-block Lv10 base causes ZERO main-thread lag.
     */
    public void triggerAsyncFootprintScan(Clan clan) {
        if (clan == null) return;
        if (!Bukkit.isPrimaryThread()) {
            if (plugin.isEnabled()) {
                try {
                    Bukkit.getScheduler().runTask(plugin, () -> triggerAsyncFootprintScan(clan));
                } catch (org.bukkit.plugin.IllegalPluginAccessException ignored) {}
            }
            return;
        }
        Territory t = clan.getTerritory();
        if (t == null) return;
        World world = Bukkit.getWorld(t.getWorld());
        if (world == null) return;

        int minX = t.getCenterX() - t.getRadius();
        int maxX = t.getCenterX() + t.getRadius();
        int minZ = t.getCenterZ() - t.getRadius();
        int maxZ = t.getCenterZ() + t.getRadius();
        int minY = Math.max(world.getMinHeight(), t.getCenterY() - 16);
        int maxY = Math.min(world.getMaxHeight() - 1, t.getCenterY() + 32);

        int minCx = Math.floorDiv(minX, 16);
        int maxCx = Math.floorDiv(maxX, 16);
        int minCz = Math.floorDiv(minZ, 16);
        int maxCz = Math.floorDiv(maxZ, 16);

        List<ChunkSnapshot> snapshots = new ArrayList<>();
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (world.isChunkLoaded(cx, cz)) {
                    snapshots.add(world.getChunkAt(cx, cz).getChunkSnapshot(false, false, false));
                }
            }
        }
        if (snapshots.isEmpty()) return;

        UUID clanId = clan.getId();
        CompletableFuture.supplyAsync(() -> {
            int wood = 0, stone = 0, metal = 0, containers = 0;
            for (ChunkSnapshot snap : snapshots) {
                int baseX = snap.getX() * 16;
                int baseZ = snap.getZ() * 16;
                int startLx = Math.max(0, minX - baseX);
                int endLx = Math.min(15, maxX - baseX);
                int startLz = Math.max(0, minZ - baseZ);
                int endLz = Math.min(15, maxZ - baseZ);

                for (int lx = startLx; lx <= endLx; lx++) {
                    for (int lz = startLz; lz <= endLz; lz++) {
                        for (int y = minY; y <= maxY; y++) {
                            Material m = snap.getBlockType(lx, y, lz);
                            if (m.isAir()) continue;
                            String name = m.name();
                            if (m == Material.CHEST || m == Material.TRAPPED_CHEST || m == Material.BARREL || name.endsWith("SHULKER_BOX")) {
                                containers++;
                            } else if (name.endsWith("_PLANKS") || name.endsWith("_FENCE") || name.endsWith("_DOOR")
                                    || (name.endsWith("_SLAB") && (name.contains("OAK") || name.contains("SPRUCE") || name.contains("BIRCH") || name.contains("DARK_OAK") || name.contains("JUNGLE") || name.contains("ACACIA") || name.contains("CHERRY") || name.contains("MANGROVE") || name.contains("BAMBOO")))
                                    || (name.endsWith("_STAIRS") && (name.contains("OAK") || name.contains("SPRUCE") || name.contains("BIRCH") || name.contains("WOOD")))) {
                                wood++;
                            } else if (m == Material.COBBLESTONE || m == Material.STONE_BRICKS || m == Material.MOSSY_STONE_BRICKS
                                    || m == Material.DEEPSLATE_BRICKS || m == Material.DEEPSLATE_TILES || m == Material.BRICKS
                                    || m == Material.SMOOTH_STONE || m == Material.POLISHED_BLACKSTONE_BRICKS) {
                                stone++;
                            } else if (m == Material.IRON_BLOCK || m == Material.IRON_BARS || m == Material.IRON_DOOR
                                    || m == Material.OBSIDIAN || m == Material.CRYING_OBSIDIAN || m == Material.REINFORCED_DEEPSLATE
                                    || m == Material.COPPER_BLOCK || name.contains("CUT_COPPER")) {
                                metal++;
                            }
                        }
                    }
                }
            }
            return new BaseUpkeepCalculator.BaseFootprint(wood, stone, metal, containers);
        }).thenAccept(fp -> {
            cachedFootprints.put(clanId, fp);
            if (worldEffectsService != null && plugin.isEnabled()) {
                try {
                    Bukkit.getScheduler().runTask(plugin, () -> worldEffectsService.updateHologram(clan));
                } catch (org.bukkit.plugin.IllegalPluginAccessException ignored) {}
            }
        });
    }

    public Map<String, Integer> getDynamicCostPerCycle(Clan clan, BaseUpkeepCalculator.BaseFootprint footprint) {
        double discount = progressionService != null ? progressionService.getUpkeepDiscount(clan) : 0.0;
        if (clan != null && com.rustcraft.hook.RustCraftExpansion.getClanRank(clanService, clan.getId()) == 1) {
            discount = Math.min(0.75, discount + 0.10);
        }
        return BaseUpkeepCalculator.calculateCostPerCycle(baseRequiredItems, footprint, discount);
    }

    /**
     * Returns the item counts inside the Clan Barrel, or {@code null} if the chunk/world is not currently loaded
     * so callers do not confuse an unloaded barrel with an empty barrel.
     */
    public Map<String, Integer> getChestContents(Territory territory) {
        if (territory == null) return null;
        World world = Bukkit.getWorld(territory.getWorld());
        if (world == null) return null;
        if (!world.isChunkLoaded(Math.floorDiv(territory.getCenterX(), 16), Math.floorDiv(territory.getCenterZ(), 16))) {
            return null;
        }
        Block block = world.getBlockAt(territory.getCenterX(), territory.getCenterY(), territory.getCenterZ());
        if (block.getState() instanceof Container container) {
            Map<String, Integer> counts = new HashMap<>();
            for (ItemStack item : container.getInventory().getContents()) {
                if (item != null && item.getType() != Material.AIR) {
                    String name = item.getType().name();
                    counts.put(name, counts.getOrDefault(name, 0) + item.getAmount());
                }
            }
            return counts;
        }
        return Collections.emptyMap();
    }

    public void consumeItemsFromChest(Territory territory, Map<String, Integer> toConsume) {
        if (territory == null) return;
        World world = Bukkit.getWorld(territory.getWorld());
        if (world == null) return;
        Block block = world.getBlockAt(territory.getCenterX(), territory.getCenterY(), territory.getCenterZ());
        if (block.getState() instanceof Container container) {
            Inventory inv = container.getInventory();
            for (Map.Entry<String, Integer> entry : toConsume.entrySet()) {
                Material mat = Material.matchMaterial(entry.getKey());
                if (mat == null) continue;
                int rem = entry.getValue();
                for (int i = 0; i < inv.getSize() && rem > 0; i++) {
                    ItemStack is = inv.getItem(i);
                    if (is != null && is.getType() == mat) {
                        int amt = is.getAmount();
                        if (amt <= rem) {
                            rem -= amt;
                            inv.setItem(i, null);
                        } else {
                            is.setAmount(amt - rem);
                            rem = 0;
                        }
                    }
                }
            }
        }
    }

    /**
     * Quick deposit helper used by the Clan Hammer: moves matching upkeep materials
     * from the player's inventory into the Clan Barrel and recalculates full coverage.
     */
    public int quickDepositUpkeep(org.bukkit.entity.Player player, Clan clan) {
        Territory t = clan.getTerritory();
        if (t == null) return 0;
        World world = Bukkit.getWorld(t.getWorld());
        if (world == null) return 0;
        Block block = world.getBlockAt(t.getCenterX(), t.getCenterY(), t.getCenterZ());
        if (!(block.getState() instanceof Container container)) return 0;

        BaseUpkeepCalculator.BaseFootprint fp = getOrScanFootprint(clan, true);
        Map<String, Integer> cost = getDynamicCostPerCycle(clan, fp);
        int movedTotal = 0;
        Inventory pInv = player.getInventory();
        Inventory bInv = container.getInventory();

        for (int i = 0; i < pInv.getSize(); i++) {
            ItemStack item = pInv.getItem(i);
            if (item == null || item.getType().isAir()) continue;
            if (!cost.containsKey(item.getType().name())) continue;
            Map<Integer, ItemStack> leftover = bInv.addItem(item.clone());
            if (leftover.isEmpty()) {
                movedTotal += item.getAmount();
                pInv.setItem(i, null);
            } else {
                int remaining = leftover.values().stream().mapToInt(ItemStack::getAmount).sum();
                movedTotal += (item.getAmount() - remaining);
                item.setAmount(remaining);
            }
        }

        recalculateTotalCoverage(clan, true);
        return movedTotal;
    }

    public ResupplyNeedsReport getNeedsReport(Clan clan) {
        BaseUpkeepCalculator.BaseFootprint fp = getOrScanFootprint(clan, false);
        Map<String, Integer> costPerCycle = getDynamicCostPerCycle(clan, fp);
        Map<String, Integer> current = getChestContents(clan.getTerritory());
        boolean chunkLoaded = current != null;
        Map<String, Integer> safeCurrent = chunkLoaded ? current : Collections.emptyMap();
        BaseUpkeepCalculator.UpkeepCoverage coverage = BaseUpkeepCalculator.calculateCoverage(
                costPerCycle, safeCurrent, configService.getResupplyCycleSeconds()
        );

        if (chunkLoaded) {
            BigDecimal val = valuationService.calculateTotalValue(safeCurrent);
            clan.setCachedTerritoryValue(val);
            cachedFullCycles.put(clan.getId(), coverage.fullCyclesCovered());
        }

        long now = System.currentTimeMillis();
        long cycleMillis = configService.getResupplyCycleSeconds() * 1000L;
        long paidUntil = paidCycleEndsAt.getOrDefault(clan.getId(),
                clan.getResupplyExpiresAt() > now ? Math.min(clan.getResupplyExpiresAt(), now + cycleMillis) : now);
        long paidRemaining = Math.max(0L, paidUntil - now);
        long effectiveMillis = clan.isDragonEggProtected()
                ? Long.MAX_VALUE
                : (chunkLoaded ? paidRemaining + coverage.totalCoveredMillis() : Math.max(0L, clan.getResupplyExpiresAt() - now));
        boolean isActive = clan.isDragonEggProtected() || effectiveMillis > 0;

        return new ResupplyNeedsReport(
                isActive,
                clan.isDragonEggProtected(),
                clan.isDragonEggProtected() ? "∞" : formatRemainingTime(effectiveMillis),
                costPerCycle,
                safeCurrent,
                coverage.missingForOneCycle(),
                fp,
                coverage.fullCyclesCovered(),
                coverage.limitingMaterial(),
                effectiveMillis
        );
    }

    public BigDecimal calculateTerritoryValue(Clan clan) {
        Map<String, Integer> contents = getChestContents(clan.getTerritory());
        return contents != null ? valuationService.calculateTotalValue(contents) : clan.getCachedTerritoryValue();
    }

    public TerritoryValuationService getValuationService() { return valuationService; }
    public ResupplyManager getResupplyManager() { return resupplyManager; }

    public static String formatRemainingTime(long millis) {
        if (millis <= 0) return "0s";
        long seconds = millis / 1000L;
        long days = seconds / 86400L;
        long hours = (seconds % 86400L) / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long secs = seconds % 60L;
        if (days > 0) {
            return String.format("%dd %dh", days, hours);
        } else if (hours > 0) {
            return String.format("%dh %dm", hours, minutes);
        } else if (minutes > 0) {
            return String.format("%dm %ds", minutes, secs);
        } else {
            return secs + "s";
        }
    }

    public record ResupplyNeedsReport(
            boolean isProtected,
            boolean isDragonEggProtected,
            String remainingTimeString,
            Map<String, Integer> requiredItems,
            Map<String, Integer> currentItems,
            Map<String, Integer> missingItems,
            BaseUpkeepCalculator.BaseFootprint footprint,
            int fullCyclesCovered,
            String limitingMaterial,
            long totalCoveredMillis
    ) {}
}
