package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.LootCrateTier;
import com.rustcraft.domain.model.LootEntry;
import com.rustcraft.domain.model.LootTable;
import com.rustcraft.domain.model.StructureCategory;
import com.rustcraft.domain.model.StructureInstance;
import com.rustcraft.domain.model.StructureType;
import com.rustcraft.domain.service.StructureDistributionValidator;
import com.rustcraft.hook.WorldEditHook;
import com.rustcraft.hook.WorldGuardHook;
import com.rustcraft.storage.SqliteClanRepository;
import com.rustcraft.ui.BlockVisualService;
import com.rustcraft.ui.FloatingTitleService;
import com.rustcraft.ui.HudService;
import com.rustcraft.ui.TerritoryIndex;
import com.rustcraft.ui.WorldEffectsService;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Directional;
import org.bukkit.block.sign.Side;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionType;

import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Logger;
import java.util.random.RandomGenerator;

/**
 * Schematic-driven post-apocalyptic structure engine for PipirodMC (Paper 26.3):
 * - Loads .schem variants via WorldEdit 7.4.6 with random/explicit 0/90/180/270 deg rotations
 * - Validates terrain (no water, no extreme slopes) and adapts foundations automatically
 * - Converts loot marker blocks (*_GLAZED_TERRACOTTA) & [LOOT:<TIER>] signs into tiered BARREL crates
 * - Scales loot by radial distance from spawn while keeping respawn & ADVANCED_KEY mechanics
 * - Protects Block 2 monuments via WorldGuard (no build/break, PvP & chests allowed)
 * - Persists exact positions, bounds, WG regions & undo snapshots in SQLite (rustcraft.db)
 */
public class StructureService implements Listener {

    private static final int[] CARDINAL_ROTATIONS = {0, 90, 180, 270};

    public record PasteResult(boolean success, StructureInstance instance, int cratesConverted, String message) {}
    public record StructureLootStatus(boolean cycleActive, boolean hasActiveLoot, long remainingMillis) {}

    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final ClanService clanService;
    private final SqliteClanRepository repository;
    private final Logger logger;
    private final RandomGenerator random = RandomGenerator.getDefault();

    private final NamespacedKey lootTierKey;
    private final NamespacedKey lootNextRefillKey;
    private final NamespacedKey lootStructureIdKey;
    private final NamespacedKey lootActiveKey;
    private final NamespacedKey discoveredStructuresKey;

    private HudService hudService;
    private WorldEffectsService worldEffectsService;
    private BlockVisualService blockVisualService;
    private FloatingTitleService floatingTitleService;
    private SpecialItemService specialItemService;
    private LocalizationService localizationService;
    private ClanProgressionService progressionService;
    private WorldEditHook worldEditHook;
    private WorldGuardHook worldGuardHook;

    private final Map<StructureType, Double> structureChances = new EnumMap<>(StructureType.class);
    private final Map<String, List<long[]>> generatedChunksByWorld = new ConcurrentHashMap<>();
    private final Map<String, List<int[]>> generatedCoordsByWorld = new ConcurrentHashMap<>();
    private final Map<String, Map<Long, StructureType>> structureTypesByChunk = new ConcurrentHashMap<>();
    private final Map<String, Map<Long, List<StructureInstance>>> structuresByChunk = new ConcurrentHashMap<>();
    private final Map<Long, List<SqliteClanRepository.LootSlotRecord>> lootSlotsByStructure = new ConcurrentHashMap<>();
    private final Map<Long, Long> smallNextCycleMillis = new ConcurrentHashMap<>();
    private final Map<Long, Long> monumentNextCycleMillis = new ConcurrentHashMap<>();
    private final List<StructureInstance> structureInstances = Collections.synchronizedList(new ArrayList<>());
    private final List<SqliteClanRepository.StructureRecord> structureRecords = Collections.synchronizedList(new ArrayList<>());

    private final Map<String, LootChestState> lootChests = new ConcurrentHashMap<>();
    private final Map<Location, LootChestState> lootChestLocations = new ConcurrentHashMap<>();

    private final Map<LootCrateTier, LootTable> lootTables = new EnumMap<>(LootCrateTier.class);
    private final Map<LootCrateTier, Long> respawnMillisByTier = new EnumMap<>(LootCrateTier.class);

    // Config parameters
    private int minDistanceChunks;
    private int minDistanceBlocks;
    private int minDistanceFromMonuments;
    private int maxPerRegion;
    private int spawnExclusionRadius;
    private int worldBorderRadius;
    private int maxSlope;
    private int foundationMaxDepth;
    private int monumentPasteBlocksPerTick;
    private int ring1Radius;
    private int ring2Radius;
    private double ring1Mult;
    private double ring2Mult;
    private double ring3Mult;
    private boolean randomGenerationEnabled;
    private boolean protectSmallStructures;
    private long smallRefillMillis;
    private long monumentRefillMillis;
    private int smallMaxActiveCrates;
    private double smallCountWeight1;
    private double smallCountWeight2;
    private double smallCountWeight3;
    private double smallTierCommonWeight;
    private double smallTierMedicalWeight;
    private double smallTierMilitaryWeight;

    public StructureService(JavaPlugin plugin, ConfigService configService, ClanService clanService, SqliteClanRepository repository) {
        this.plugin = plugin;
        this.configService = configService;
        this.clanService = clanService;
        this.repository = repository;
        this.logger = plugin.getLogger();
        this.lootTierKey = new NamespacedKey(plugin, "rc_loot_tier");
        this.lootNextRefillKey = new NamespacedKey(plugin, "rc_loot_next_refill");
        this.lootStructureIdKey = new NamespacedKey(plugin, "rc_loot_structure_id");
        this.lootActiveKey = new NamespacedKey(plugin, "rc_loot_active");
        this.discoveredStructuresKey = new NamespacedKey(plugin, "rc_discovered_structures");
        initialize();
        reload();
    }

    public StructureService(JavaPlugin plugin, ConfigService configService) {
        this(plugin, configService, null, null);
    }

    public void setHudService(HudService hudService) { this.hudService = hudService; }
    public void setWorldEffectsService(WorldEffectsService worldEffectsService) { this.worldEffectsService = worldEffectsService; }
    public void setBlockVisualService(BlockVisualService blockVisualService) { this.blockVisualService = blockVisualService; }
    public void setFloatingTitleService(FloatingTitleService floatingTitleService) { this.floatingTitleService = floatingTitleService; }
    public void setSpecialItemService(SpecialItemService specialItemService) { this.specialItemService = specialItemService; }
    public void setLocalizationService(LocalizationService localizationService) { this.localizationService = localizationService; }
    public void setProgressionService(ClanProgressionService progressionService) { this.progressionService = progressionService; }
    public void setWorldEditHook(WorldEditHook worldEditHook) { this.worldEditHook = worldEditHook; }
    public void setWorldGuardHook(WorldGuardHook worldGuardHook) { this.worldGuardHook = worldGuardHook; }

    private void initialize() {
        if (repository == null) return;

        // 1. Load full structure instances from rc_structure_instances
        List<StructureInstance> loadedInstances = repository.loadAllStructureInstances().join();
        if (loadedInstances != null) {
            for (StructureInstance inst : loadedInstances) {
                indexInstanceInMemory(inst);
            }
        }

        // 1b. Load loot barrel candidate slots per structure
        Map<Long, List<SqliteClanRepository.LootSlotRecord>> loadedSlots = repository.loadAllStructureLootSlots().join();
        if (loadedSlots != null) {
            lootSlotsByStructure.putAll(loadedSlots);
        }

        // 1c. Load structure-wide refill cycle timestamps
        Map<Long, Long> loadedRefills = repository.loadAllStructureRefillTimes().join();
        if (loadedRefills != null) {
            for (Map.Entry<Long, Long> entry : loadedRefills.entrySet()) {
                long sid = entry.getKey();
                long nextAt = entry.getValue();
                if (lootSlotsByStructure.containsKey(sid)) {
                    smallNextCycleMillis.put(sid, nextAt);
                } else {
                    monumentNextCycleMillis.put(sid, nextAt);
                }
            }
        }

        // 2. Also load legacy rc_structures chunks not already indexed
        List<SqliteClanRepository.StructureRecord> legacy = repository.loadGeneratedStructureRecords().join();
        if (legacy != null) {
            for (SqliteClanRepository.StructureRecord rec : legacy) {
                String wKey = rec.world().toLowerCase(Locale.ROOT);
                long cKey = TerritoryIndex.chunkKey(rec.chunkX(), rec.chunkZ());
                Map<Long, StructureType> map = structureTypesByChunk.computeIfAbsent(wKey, k -> new ConcurrentHashMap<>());
                if (!map.containsKey(cKey)) {
                    StructureType parsed = StructureType.parse(rec.type());
                    map.put(cKey, parsed != null ? parsed : StructureType.ABANDONED_CAMP);
                    generatedChunksByWorld.computeIfAbsent(rec.world(), k -> Collections.synchronizedList(new ArrayList<>()))
                            .add(new long[]{rec.chunkX(), rec.chunkZ()});
                    generatedCoordsByWorld.computeIfAbsent(rec.world(), k -> Collections.synchronizedList(new ArrayList<>()))
                            .add(new int[]{rec.chunkX() * 16 + 8, rec.chunkZ() * 16 + 8});
                    structureRecords.add(rec);
                }
            }
        }
        logger.info("[Structures] Loaded " + structureInstances.size() + " structure instances (" + structureRecords.size() + " total records).");
    }

    private void indexInstanceInMemory(StructureInstance inst) {
        structureInstances.add(inst);
        generatedChunksByWorld.computeIfAbsent(inst.world(), k -> Collections.synchronizedList(new ArrayList<>()))
                .add(new long[]{inst.chunkX(), inst.chunkZ()});
        generatedCoordsByWorld.computeIfAbsent(inst.world(), k -> Collections.synchronizedList(new ArrayList<>()))
                .add(new int[]{inst.x(), inst.z()});
        String wKey = inst.world().toLowerCase(Locale.ROOT);
        StructureType t = StructureType.parse(inst.type());
        if (t != null) {
            structureTypesByChunk.computeIfAbsent(wKey, k -> new ConcurrentHashMap<>())
                    .put(TerritoryIndex.chunkKey(inst.chunkX(), inst.chunkZ()), t);
        }
        // Index every overlapping chunk for O(1) block protection lookup
        Map<Long, List<StructureInstance>> chunkMap = structuresByChunk.computeIfAbsent(wKey, k -> new ConcurrentHashMap<>());
        int minCx = Math.floorDiv(inst.minX() - 2, 16);
        int maxCx = Math.floorDiv(inst.maxX() + 2, 16);
        int minCz = Math.floorDiv(inst.minZ() - 2, 16);
        int maxCz = Math.floorDiv(inst.maxZ() + 2, 16);
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                chunkMap.computeIfAbsent(TerritoryIndex.chunkKey(cx, cz), k -> Collections.synchronizedList(new ArrayList<>()))
                        .add(inst);
            }
        }
        structureRecords.add(new SqliteClanRepository.StructureRecord(inst.world(), inst.chunkX(), inst.chunkZ(), inst.type()));
    }

    public void reload() {
        structureChances.clear();
        for (StructureType type : StructureType.values()) {
            if (!type.isSmall()) {
                structureChances.put(type, 0.0);
                continue;
            }
            double c = plugin.getConfig().getDouble("structures.chances." + type.getKey(), type.getDefaultChance());
            structureChances.put(type, Math.max(0.0, Math.min(1.0, c)));
        }

        List<String> warnings = StructureDistributionValidator.validateProbabilities(structureChances);
        for (String w : warnings) {
            logger.warning("[Structures Config Warning] " + w);
        }

        this.randomGenerationEnabled = plugin.getConfig().getBoolean("structures.random-generation-enabled", true);
        this.protectSmallStructures = plugin.getConfig().getBoolean("structures.protect-small-structures", true);
        this.smallRefillMillis = Math.max(30L, plugin.getConfig().getLong("structures.small-loot.refill-seconds", 3600L)) * 1000L;
        this.monumentRefillMillis = Math.max(30L, plugin.getConfig().getLong("structures.monument-loot.refill-seconds", 10800L)) * 1000L;
        this.smallMaxActiveCrates = Math.max(1, Math.min(3, plugin.getConfig().getInt("structures.small-loot.max-active-crates", 3)));
        this.smallCountWeight1 = Math.max(0.0, plugin.getConfig().getDouble("structures.small-loot.count-weights.one", 0.45));
        this.smallCountWeight2 = Math.max(0.0, plugin.getConfig().getDouble("structures.small-loot.count-weights.two", 0.40));
        this.smallCountWeight3 = Math.max(0.0, plugin.getConfig().getDouble("structures.small-loot.count-weights.three", 0.15));
        this.smallTierCommonWeight = Math.max(0.0, plugin.getConfig().getDouble("structures.small-loot.tier-weights.common", 0.68));
        this.smallTierMedicalWeight = Math.max(0.0, plugin.getConfig().getDouble("structures.small-loot.tier-weights.medical", 0.22));
        this.smallTierMilitaryWeight = Math.max(0.0, plugin.getConfig().getDouble("structures.small-loot.tier-weights.military", 0.10));
        this.minDistanceChunks = Math.max(1, plugin.getConfig().getInt("structures.min-distance-chunks", 14));
        this.minDistanceBlocks = Math.max(32, plugin.getConfig().getInt("structures.min-distance-blocks", 240));
        this.minDistanceFromMonuments = Math.max(32, plugin.getConfig().getInt("structures.min-distance-from-monuments", 160));
        this.maxPerRegion = Math.max(1, plugin.getConfig().getInt("structures.max-structures-per-region", 10));
        this.spawnExclusionRadius = Math.max(0, plugin.getConfig().getInt("structures.spawn-exclusion-radius", 250));
        this.worldBorderRadius = Math.max(250, plugin.getConfig().getInt("structures.world-border-radius", 2000));
        this.maxSlope = Math.max(0, plugin.getConfig().getInt("structures.max-slope", 4));
        this.foundationMaxDepth = Math.max(0, plugin.getConfig().getInt("structures.foundation-max-depth", 12));
        this.monumentPasteBlocksPerTick = Math.max(500, plugin.getConfig().getInt("structures.monument-paste-blocks-per-tick", 2500));

        this.ring1Radius = Math.max(250, plugin.getConfig().getInt("structures.loot-distance-scaling.ring-1-radius", 850));
        this.ring2Radius = Math.max(ring1Radius + 100, plugin.getConfig().getInt("structures.loot-distance-scaling.ring-2-radius", 1400));
        this.ring1Mult = Math.max(0.5, plugin.getConfig().getDouble("structures.loot-distance-scaling.ring-1-multiplier", 1.0));
        this.ring2Mult = Math.max(0.5, plugin.getConfig().getDouble("structures.loot-distance-scaling.ring-2-multiplier", 1.25));
        this.ring3Mult = Math.max(0.5, plugin.getConfig().getDouble("structures.loot-distance-scaling.ring-3-multiplier", 1.50));

        respawnMillisByTier.put(LootCrateTier.COMMON,
                Math.max(10L, plugin.getConfig().getLong("structures.common-chest-respawn-seconds", 10800L)) * 1000L);
        respawnMillisByTier.put(LootCrateTier.MEDICAL,
                Math.max(10L, plugin.getConfig().getLong("structures.medical-chest-respawn-seconds", 10800L)) * 1000L);
        respawnMillisByTier.put(LootCrateTier.MILITARY,
                Math.max(10L, plugin.getConfig().getLong("structures.advanced-chest-respawn-seconds", 10800L)) * 1000L);
        respawnMillisByTier.put(LootCrateTier.ELITE,
                Math.max(10L, plugin.getConfig().getLong("structures.elite-chest-respawn-seconds", 10800L)) * 1000L);

        if (worldEditHook != null && worldEditHook.isAvailable()) {
            worldEditHook.reloadSchematics();
        }

        initLootTables();
    }

    private void initLootTables() {
        lootTables.put(LootCrateTier.COMMON, new LootTable("CommonLoot", List.of(
                new LootEntry("IRON_INGOT", 3, 9, 0.85),
                new LootEntry("COPPER_INGOT", 6, 16, 0.80),
                new LootEntry("OAK_LOG", 10, 24, 0.75),
                new LootEntry("COBBLESTONE", 16, 36, 0.75),
                new LootEntry("GUNPOWDER", 3, 8, 0.60),
                new LootEntry("COAL", 6, 16, 0.85),
                new LootEntry("COOKED_BEEF", 3, 7, 0.75),
                new LootEntry("ARROW", 8, 20, 0.65),
                new LootEntry("REDSTONE", 4, 12, 0.55)
        ), 4, 6));

        lootTables.put(LootCrateTier.MEDICAL, new LootTable("MedicalLoot", List.of(
                new LootEntry("GOLDEN_APPLE", 1, 3, 0.75),
                new LootEntry("GLISTERING_MELON_SLICE", 2, 5, 0.80),
                new LootEntry("GOLDEN_CARROT", 4, 10, 0.85),
                new LootEntry("COOKED_BEEF", 4, 8, 0.75),
                new LootEntry("HONEY_BOTTLE", 2, 4, 0.65),
                new LootEntry("AMETHYST_SHARD", 2, 5, 0.60),
                new LootEntry("BLAZE_POWDER", 1, 3, 0.45)
        ), 3, 5));

        lootTables.put(LootCrateTier.MILITARY, new LootTable("MilitaryLoot", List.of(
                new LootEntry("DIAMOND", 2, 5, 0.65),
                new LootEntry("GOLD_INGOT", 6, 14, 0.80),
                new LootEntry("IRON_BLOCK", 1, 3, 0.70),
                new LootEntry("TNT", 2, 6, 0.75),
                new LootEntry("GUNPOWDER", 8, 18, 0.70),
                new LootEntry("GOLDEN_APPLE", 2, 4, 0.60),
                new LootEntry("EXPERIENCE_BOTTLE", 6, 14, 0.75),
                new LootEntry("ENDER_PEARL", 2, 5, 0.55),
                new LootEntry("NETHERITE_SCRAP", 1, 2, 0.30)
        ), 4, 7));

        lootTables.put(LootCrateTier.ELITE, new LootTable("EliteLoot", List.of(
                new LootEntry("DIAMOND", 4, 9, 0.90),
                new LootEntry("NETHERITE_SCRAP", 1, 3, 0.65),
                new LootEntry("TNT", 4, 10, 0.85),
                new LootEntry("GOLDEN_APPLE", 3, 6, 0.80),
                new LootEntry("ENCHANTED_GOLDEN_APPLE", 1, 1, 0.22),
                new LootEntry("EMERALD_BLOCK", 1, 3, 0.65),
                new LootEntry("EXPERIENCE_BOTTLE", 10, 22, 0.85),
                new LootEntry("OBSIDIAN", 8, 20, 0.70),
                new LootEntry("TOTEM_OF_UNDYING", 1, 1, 0.25)
        ), 5, 8));
    }

    // ==================== RANDOM WORLDGEN (BLOCK 1 SMALL STRUCTURES) ====================

    @EventHandler(priority = EventPriority.LOW)
    public void onChunkLoad(ChunkLoadEvent event) {
        Chunk chunk = event.getChunk();
        if (!event.isNewChunk()) {
            rehydrateChunkLootChests(chunk);
            return;
        }
        if (!randomGenerationEnabled) return;
        if (worldEditHook == null || !worldEditHook.isAvailable()) return;
        World world = chunk.getWorld();
        if (world.getEnvironment() != World.Environment.NORMAL) return;

        String worldName = world.getName();
        int cx = chunk.getX();
        int cz = chunk.getZ();
        int blockX = cx * 16 + 8;
        int blockZ = cz * 16 + 8;

        Location spawnLoc = world.getSpawnLocation();
        if (!StructureDistributionValidator.isOutsideSpawnExclusion(
                blockX, blockZ, spawnLoc.getBlockX(), spawnLoc.getBlockZ(), spawnExclusionRadius)
                || !StructureDistributionValidator.isOutsideSpawnExclusion(
                blockX, blockZ, 0, 0, spawnExclusionRadius)) {
            return;
        }

        if (!StructureDistributionValidator.isWithinWorldBorder(
                blockX, blockZ, 12, 12, 0, 0, worldBorderRadius, 24)) {
            return;
        }

        List<long[]> worldChunks = generatedChunksByWorld.computeIfAbsent(worldName, k -> Collections.synchronizedList(new ArrayList<>()));
        List<int[]> worldCoords = generatedCoordsByWorld.computeIfAbsent(worldName, k -> Collections.synchronizedList(new ArrayList<>()));

        StructureType chosen = null;
        synchronized (worldChunks) {
            if (!StructureDistributionValidator.isSeparationValid(cx, cz, worldChunks, minDistanceChunks)) return;
            if (!StructureDistributionValidator.isWithinRegionLimit(cx, cz, worldChunks, maxPerRegion)) return;
        }
        synchronized (worldCoords) {
            if (!StructureDistributionValidator.isBlockSeparationValid(blockX, blockZ, worldCoords, minDistanceBlocks)) return;
        }
        if (isNearAnyMonument(worldName, blockX, blockZ, minDistanceFromMonuments)) {
            return;
        }

        List<Map.Entry<StructureType, Double>> entries = new ArrayList<>();
        for (Map.Entry<StructureType, Double> e : structureChances.entrySet()) {
            if (e.getKey().isSmall() && e.getValue() > 0.0 && worldEditHook.hasSchematicsFor(e.getKey())) {
                entries.add(e);
            }
        }
        if (entries.isEmpty()) return;

        Collections.shuffle(entries);
        for (Map.Entry<StructureType, Double> entry : entries) {
            if (random.nextDouble() <= entry.getValue()) {
                chosen = entry.getKey();
                break;
            }
        }
        if (chosen == null) return;

        if (clanService != null && clanService.getClanAtLocation(new Location(world, blockX, 64, blockZ)) != null) {
            return;
        }

        StructureType finalChosen = chosen;
        plugin.getServer().getScheduler().runTask(plugin, () -> tryGenerateSmallAt(world, blockX, blockZ, finalChosen));
    }

    private void tryGenerateSmallAt(World world, int blockX, int blockZ, StructureType type) {
        WorldEditHook.SchematicEntry entry = worldEditHook.pickSchematic(type, null, random);
        if (entry == null) return;

        int rotation = CARDINAL_ROTATIONS[random.nextInt(CARDINAL_ROTATIONS.length)];
        WorldEditHook.RotatedFootprint fp = worldEditHook.getRotatedFootprint(entry.file(), rotation);
        if (fp == null) return;

        if (!StructureDistributionValidator.isWithinWorldBorder(
                blockX, blockZ, fp.halfSpanX(), fp.halfSpanZ(), 0, 0, worldBorderRadius, 16)) {
            return;
        }

        TerrainValidator.ValidationResult fit = TerrainValidator.validateFootprint(world, blockX, blockZ, fp, maxSlope);
        if (!fit.valid()) {
            return;
        }

        // Re-check distance to other structures & monuments after scheduling delay (edge-to-edge!)
        List<int[]> worldCoords = generatedCoordsByWorld.computeIfAbsent(world.getName(), k -> Collections.synchronizedList(new ArrayList<>()));
        synchronized (worldCoords) {
            if (!StructureDistributionValidator.isBlockSeparationValid(blockX, blockZ, worldCoords, minDistanceBlocks)) {
                return;
            }
        }
        int footprintHalfRadius = Math.max(fp.halfSpanX(), fp.halfSpanZ());
        if (isNearAnyMonument(world.getName(), blockX, blockZ, minDistanceFromMonuments + footprintHalfRadius)) {
            return;
        }
        if (isInsideProtectedStructure(new Location(world, blockX, fit.baseY(), blockZ), footprintHalfRadius + 16)) {
            return;
        }
        if (TerrainValidator.hasNearbyRoadOrVanillaStructure(world, blockX + fp.minOffX(), blockX + fp.maxOffX(),
                blockZ + fp.minOffZ(), blockZ + fp.maxOffZ(), 6)) {
            return;
        }

        int baseY = fit.baseY();
        TerrainValidator.clearWholeTrees(world, blockX + fp.minOffX(), blockX + fp.maxOffX(),
                blockZ + fp.minOffZ(), blockZ + fp.maxOffZ(), baseY, 3);
        WorldEditHook.PasteBounds bounds = worldEditHook.pasteStructure(entry.file(), world, blockX, baseY, blockZ, rotation);
        if (bounds == null) return;

        TerrainValidator.adaptFoundation(world, bounds, baseY, foundationMaxDepth);
        List<ScannedMarker> markers = scanAndConvertLootMarkers(world, bounds, type.isSmall());
        persistPlacedInstance(world, type, entry.variant(), blockX, baseY, blockZ, rotation, bounds, null,
                inst -> registerStructureLootSlots(world, inst, markers), null);
        logger.fine("[Structures] Generated " + type.getKey() + " (" + entry.variant() + ", rot=" + rotation
                + ") at " + blockX + "," + baseY + "," + blockZ + " | barrels=" + markers.size());
    }

    // ==================== ADMIN PASTE & UNDO ====================

    /**
     * Admin paste supporting explicit/random variant, explicit/random rotation, automatic undo snapshot,
     * foundation adaptation, loot marker conversion, and WorldGuard protection for Block 2 monuments.
     */
    public void pasteStructureAdmin(Location loc, StructureType type, String requestedVariant,
                                    Integer requestedRotation, boolean skipTerrainCheck,
                                    Consumer<PasteResult> callback) {
        if (loc == null || loc.getWorld() == null || type == null) {
            if (callback != null) callback.accept(new PasteResult(false, null, 0, "Ubicación o tipo inválido."));
            return;
        }
        if (worldEditHook == null || !worldEditHook.isAvailable()) {
            if (callback != null) callback.accept(new PasteResult(false, null, 0, "WorldEdit no está disponible."));
            return;
        }

        WorldEditHook.SchematicEntry entry = worldEditHook.pickSchematic(type, requestedVariant, random);
        if (entry == null) {
            String msg = "No existe schematic .schem para " + type.getKey()
                    + (requestedVariant != null ? " (variante " + requestedVariant + ")" : "")
                    + " en plugins/RustCraftPlus/schematics/" + (type.isSmall() ? "small/" : "monuments/");
            if (callback != null) callback.accept(new PasteResult(false, null, 0, msg));
            return;
        }

        World world = loc.getWorld();
        int bx = loc.getBlockX();
        int bz = loc.getBlockZ();
        int rotation = (requestedRotation != null)
                ? WorldEditHook.normalizeRotation(requestedRotation)
                : CARDINAL_ROTATIONS[random.nextInt(CARDINAL_ROTATIONS.length)];

        WorldEditHook.RotatedFootprint fp = worldEditHook.getRotatedFootprint(entry.file(), rotation);
        if (fp == null) {
            if (callback != null) callback.accept(new PasteResult(false, null, 0, "No se pudo leer el schematic " + entry.file().getName()));
            return;
        }

        int baseY;
        if (skipTerrainCheck) {
            baseY = (loc.getBlockY() > world.getMinHeight() + 8)
                    ? loc.getBlockY()
                    : TerrainValidator.findNaturalGroundY(world, bx, bz);
        } else {
            TerrainValidator.ValidationResult fit = TerrainValidator.validateFootprint(world, bx, bz, fp, type.isMonument() ? 16 : maxSlope);
            if (!fit.valid()) {
                if (callback != null) callback.accept(new PasteResult(false, null, 0, "Terreno inválido (" + fit.reason() + "). Usa 'force' para omitir validación."));
                return;
            }
            baseY = fit.baseY();
        }

        final int finalBaseY = baseY;
        WorldEditHook.PasteBounds expectedBounds = new WorldEditHook.PasteBounds(
                bx + fp.minOffX(),
                Math.max(world.getMinHeight(), finalBaseY + fp.minOffY() - foundationMaxDepth),
                bz + fp.minOffZ(),
                bx + fp.maxOffX(),
                Math.min(world.getMaxHeight() - 1, finalBaseY + fp.maxOffY()),
                bz + fp.maxOffZ()
        );

        String undoFileName = "undo_" + System.currentTimeMillis() + "_" + type.getKey() + ".schem";
        File undoFile = new File(worldEditHook.getUndoDirectory(), undoFileName);
        boolean backupOk = worldEditHook.saveRegionBackup(world, expectedBounds, bx, finalBaseY, bz, undoFile);
        if (!backupOk) {
            undoFileName = null;
        }
        final String finalUndoFile = undoFileName;

        Consumer<WorldEditHook.PasteBounds> finishPaste = bounds -> {
            if (bounds == null) {
                if (callback != null) callback.accept(new PasteResult(false, null, 0, "Error al pegar el schematic con WorldEdit."));
                return;
            }
            // Small structures: subtle foundation + 7-block organic wavy biome skirt.
            // Monuments: 14-block organic wavy biome skirt around outer perimeter (skipping neighbor quadrants).
            if (type.isSmall() && foundationMaxDepth > 0) {
                TerrainValidator.adaptFoundation(world, bounds, finalBaseY, foundationMaxDepth);
            } else if (type.isMonument() && type != StructureType.RUINED_CITY) {
                TerrainValidator.blendTerrainSkirt(world, bounds, finalBaseY, 14, this);
            }
            List<ScannedMarker> markers = scanAndConvertLootMarkers(world, bounds, type.isSmall());
            persistPlacedInstance(world, type, entry.variant(), bx, finalBaseY, bz, rotation, bounds, finalUndoFile,
                    inst -> {
                        int activeCount = registerStructureLootSlots(world, inst, markers);
                        if (callback != null) {
                            callback.accept(new PasteResult(true, inst, activeCount, "OK"));
                        }
                    },
                    expectedBounds);
        };

        TerrainValidator.clearWholeTrees(world, bx + fp.minOffX(), bx + fp.maxOffX(),
                bz + fp.minOffZ(), bz + fp.maxOffZ(), finalBaseY, 3);

        if (type.isMonument()) {
            worldEditHook.pasteStructureSliced(entry.file(), world, bx, finalBaseY, bz, rotation,
                    monumentPasteBlocksPerTick, finishPaste);
        } else {
            WorldEditHook.PasteBounds bounds = worldEditHook.pasteStructure(entry.file(), world, bx, finalBaseY, bz, rotation);
            finishPaste.accept(bounds);
        }
    }

    /**
     * Backward-compatible shortcut for /rc structure spawn.
     */
    public Location spawnStructureAt(Location loc, StructureType type) {
        final Location[] out = new Location[1];
        pasteStructureAdmin(loc, type, null, null, true, res -> {
            if (res.success() && res.instance() != null) {
                StructureInstance inst = res.instance();
                out[0] = new Location(loc.getWorld(), inst.x() + 0.5, inst.y() + 2.0, inst.z() + 0.5);
            }
        });
        return out[0];
    }

    private void persistPlacedInstance(World world, StructureType type, String variant,
                                       int x, int y, int z, int rotation,
                                       WorldEditHook.PasteBounds bounds, String undoFile,
                                       Consumer<StructureInstance> onSaved,
                                       WorldEditHook.PasteBounds backupBounds) {
        int cx = Math.floorDiv(x, 16);
        int cz = Math.floorDiv(z, 16);
        String worldName = world.getName();
        long now = System.currentTimeMillis();

        int storeMinY = backupBounds != null ? Math.min(bounds.minY(), backupBounds.minY()) : bounds.minY();
        StructureInstance draft = new StructureInstance(
                0L, worldName, type.getCategory(), type.name(), variant,
                x, y, z, cx, cz, rotation,
                bounds.minX(), storeMinY, bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ(),
                null, undoFile, now
        );

        long generatedId = -1L;
        if (repository != null) {
            generatedId = repository.saveStructureInstance(draft).join();
            repository.saveGeneratedStructure(worldName, cx, cz, type.name());
        }
        long finalId = generatedId > 0 ? generatedId : (structureInstances.size() + 1L);
        StructureInstance saved = draft.withId(finalId);

        // Protect Block 2 monuments automatically via WorldGuard
        if (type.isMonument() && worldGuardHook != null && worldGuardHook.isAvailable()) {
            String regionId = "rc_monument_" + finalId + "_" + type.getKey();
            if (worldGuardHook.createMonumentRegion(world, regionId, bounds, type.getDisplayName())) {
                saved = saved.withWgRegion(regionId);
                if (repository != null && generatedId > 0) {
                    repository.updateStructureInstanceRegion(generatedId, regionId);
                }
            }
        }

        indexInstanceInMemory(saved);
        if (clanService != null && clanService.getDynmapHook() != null) {
            clanService.getDynmapHook().addStructureMarker(
                    new SqliteClanRepository.StructureRecord(worldName, cx, cz, type.name()));
        }
        if (onSaved != null) {
            onSaved.accept(saved);
        }
    }

    /**
     * Reverts a placed structure by ID (or the most recently placed instance when idOrLast == null / "last").
     */
    public PasteResult undoStructure(String idOrLast) {
        if (worldEditHook == null || !worldEditHook.isAvailable()) {
            return new PasteResult(false, null, 0, "WorldEdit no está disponible.");
        }

        StructureInstance target = null;
        synchronized (structureInstances) {
            if (structureInstances.isEmpty()) {
                return new PasteResult(false, null, 0, "No hay estructuras registradas para deshacer.");
            }
            if (idOrLast == null || idOrLast.isBlank() || idOrLast.equalsIgnoreCase("last")) {
                for (int i = structureInstances.size() - 1; i >= 0; i--) {
                    if (structureInstances.get(i).undoFile() != null) {
                        target = structureInstances.get(i);
                        break;
                    }
                }
            } else {
                try {
                    long wantedId = Long.parseLong(idOrLast);
                    for (StructureInstance inst : structureInstances) {
                        if (inst.id() == wantedId) {
                            target = inst;
                            break;
                        }
                    }
                } catch (NumberFormatException e) {
                    return new PasteResult(false, null, 0, "ID inválido: " + idOrLast);
                }
            }
        }

        if (target == null) {
            return new PasteResult(false, null, 0, "Estructura no encontrada o sin snapshot de undo.");
        }
        if (target.undoFile() == null || target.undoFile().isBlank()) {
            return new PasteResult(false, target, 0, "La estructura #" + target.id() + " no tiene snapshot de undo.");
        }

        World world = Bukkit.getWorld(target.world());
        if (world == null) {
            return new PasteResult(false, target, 0, "El mundo '" + target.world() + "' no está cargado.");
        }

        File undoFile = new File(worldEditHook.getUndoDirectory(), target.undoFile());
        if (!undoFile.isFile()) {
            return new PasteResult(false, target, 0, "Falta el archivo de backup: " + target.undoFile());
        }

        boolean restored = worldEditHook.restoreRegionBackup(world, undoFile, target.x(), target.y(), target.z());
        if (!restored) {
            return new PasteResult(false, target, 0, "Error restaurando el backup " + target.undoFile());
        }

        if (target.wgRegion() != null && worldGuardHook != null && worldGuardHook.isAvailable()) {
            worldGuardHook.removeRegion(world, target.wgRegion());
        }

        // Clean tracked loot crates inside the restored bounds
        final StructureInstance finalTarget = target;
        lootChestLocations.keySet().removeIf(l -> l.getWorld() != null
                && finalTarget.contains(l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ(), 2));
        lootChests.entrySet().removeIf(e -> {
            String[] p = e.getKey().split("_");
            if (p.length < 4) return false;
            try {
                int bx = Integer.parseInt(p[p.length - 3]);
                int by = Integer.parseInt(p[p.length - 2]);
                int bz = Integer.parseInt(p[p.length - 1]);
                return finalTarget.contains(finalTarget.world(), bx, by, bz, 2);
            } catch (NumberFormatException ex) {
                return false;
            }
        });

        structureInstances.remove(target);
        structureRecords.removeIf(r -> r.world().equalsIgnoreCase(finalTarget.world())
                && r.chunkX() == finalTarget.chunkX() && r.chunkZ() == finalTarget.chunkZ());
        List<long[]> wChunks = generatedChunksByWorld.get(finalTarget.world());
        if (wChunks != null) {
            synchronized (wChunks) {
                wChunks.removeIf(c -> c[0] == finalTarget.chunkX() && c[1] == finalTarget.chunkZ());
            }
        }
        List<int[]> wCoords = generatedCoordsByWorld.get(finalTarget.world());
        if (wCoords != null) {
            synchronized (wCoords) {
                wCoords.removeIf(c -> c[0] == finalTarget.x() && c[1] == finalTarget.z());
            }
        }
        Map<Long, StructureType> wTypes = structureTypesByChunk.get(finalTarget.world().toLowerCase(Locale.ROOT));
        if (wTypes != null) {
            wTypes.remove(TerritoryIndex.chunkKey(finalTarget.chunkX(), finalTarget.chunkZ()));
        }
        Map<Long, List<StructureInstance>> wChunkIdx = structuresByChunk.get(finalTarget.world().toLowerCase(Locale.ROOT));
        if (wChunkIdx != null) {
            int minCx = Math.floorDiv(finalTarget.minX() - 2, 16);
            int maxCx = Math.floorDiv(finalTarget.maxX() + 2, 16);
            int minCz = Math.floorDiv(finalTarget.minZ() - 2, 16);
            int maxCz = Math.floorDiv(finalTarget.maxZ() + 2, 16);
            for (int cx = minCx; cx <= maxCx; cx++) {
                for (int cz = minCz; cz <= maxCz; cz++) {
                    List<StructureInstance> bucket = wChunkIdx.get(TerritoryIndex.chunkKey(cx, cz));
                    if (bucket != null) {
                        synchronized (bucket) {
                            bucket.removeIf(i -> i.id() == finalTarget.id());
                        }
                    }
                }
            }
        }
        lootSlotsByStructure.remove(finalTarget.id());
        smallNextCycleMillis.remove(finalTarget.id());
        monumentNextCycleMillis.remove(finalTarget.id());
        if (repository != null) {
            repository.deleteStructureInstance(target.id());
            repository.deleteGeneratedStructure(target.world(), target.chunkX(), target.chunkZ());
            repository.deleteStructureLootSlots(target.id());
            repository.deleteStructureRefillTime(target.id());
        }
        undoFile.delete();

        return new PasteResult(true, target, 0, "Estructura #" + target.id() + " deshecha correctamente.");
    }

    /**
     * Exports a live placed structure (preserving any manual in-game edits!) to a .schem file
     * while converting registered loot BARREL blocks back into their glazed terracotta markers
     * and immediately restoring the live barrels afterwards.
     */
    public PasteResult exportStructure(long id, boolean overwriteInstalled) {
        if (worldEditHook == null || !worldEditHook.isAvailable()) {
            return new PasteResult(false, null, 0, "WorldEdit no está disponible.");
        }
        StructureInstance target = null;
        synchronized (structureInstances) {
            for (StructureInstance inst : structureInstances) {
                if (inst.id() == id) {
                    target = inst;
                    break;
                }
            }
        }
        if (target == null) {
            return new PasteResult(false, null, 0, "Estructura #" + id + " no encontrada.");
        }
        World world = Bukkit.getWorld(target.world());
        if (world == null) {
            return new PasteResult(false, target, 0, "Mundo '" + target.world() + "' no cargado.");
        }
        StructureType type = StructureType.parse(target.type());
        if (type == null) {
            return new PasteResult(false, target, 0, "Tipo desconocido: " + target.type());
        }

        // Compute tight bounding box matching the original schematic footprint (no extra 12-block foundation depth)
        int expMinX = target.minX(), expMinY = target.minY(), expMinZ = target.minZ();
        int expMaxX = target.maxX(), expMaxY = target.maxY(), expMaxZ = target.maxZ();
        WorldEditHook.SchematicEntry origEntry = worldEditHook.pickSchematic(type, target.variant(), random);
        if (origEntry != null) {
            WorldEditHook.RotatedFootprint fp = worldEditHook.getRotatedFootprint(origEntry.file(), target.rotation());
            if (fp != null) {
                expMinX = target.x() + fp.minOffX();
                expMinY = Math.max(world.getMinHeight(), target.y() + fp.minOffY());
                expMinZ = target.z() + fp.minOffZ();
                expMaxX = target.x() + fp.maxOffX();
                expMaxY = Math.min(world.getMaxHeight() - 1, target.y() + fp.maxOffY());
                expMaxZ = target.z() + fp.maxOffZ();
            }
        }
        WorldEditHook.PasteBounds bounds = new WorldEditHook.PasteBounds(expMinX, expMinY, expMinZ, expMaxX, expMaxY, expMaxZ);

        // Temporarily swap registered loot barrels back into glazed terracotta markers (preserving facing)
        List<Object[]> restoredBlocks = new ArrayList<>();
        int markerCount = 0;
        for (int bx = bounds.minX(); bx <= bounds.maxX(); bx++) {
            for (int by = bounds.minY(); by <= bounds.maxY(); by++) {
                for (int bz = bounds.minZ(); bz <= bounds.maxZ(); bz++) {
                    Block b = world.getBlockAt(bx, by, bz);
                    if (b.getType() != Material.BARREL) continue;
                    String key = locationKey(b.getLocation());
                    LootChestState st = lootChests.get(key);
                    LootCrateTier tier = st != null ? st.tier : null;
                    if (tier == null) {
                        var state = b.getState();
                        if (state instanceof org.bukkit.block.TileState ts) {
                            String rawTier = ts.getPersistentDataContainer().get(lootTierKey, PersistentDataType.STRING);
                            if (rawTier != null) {
                                try { tier = LootCrateTier.valueOf(rawTier.toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException ignored) {}
                            }
                        }
                    }
                    if (tier == null) continue;

                    Material markerMat = switch (tier) {
                        case COMMON -> Material.LIME_GLAZED_TERRACOTTA;
                        case MEDICAL -> Material.PINK_GLAZED_TERRACOTTA;
                        case MILITARY -> Material.ORANGE_GLAZED_TERRACOTTA;
                        case ELITE -> Material.MAGENTA_GLAZED_TERRACOTTA;
                    };
                    org.bukkit.block.data.BlockData origData = b.getBlockData().clone();
                    org.bukkit.block.BlockFace facing = org.bukkit.block.BlockFace.NORTH;
                    if (origData instanceof org.bukkit.block.data.Directional dir) {
                        facing = dir.getFacing();
                        if (facing == org.bukkit.block.BlockFace.UP || facing == org.bukkit.block.BlockFace.DOWN) {
                            facing = org.bukkit.block.BlockFace.NORTH;
                        }
                    }
                    ItemStack[] contents = null;
                    String rawPdc = null;
                    if (b.getState() instanceof org.bukkit.block.Barrel barrel) {
                        contents = barrel.getInventory().getContents().clone();
                        rawPdc = barrel.getPersistentDataContainer().get(lootTierKey, PersistentDataType.STRING);
                    }
                    restoredBlocks.add(new Object[]{b, origData, contents, rawPdc});

                    b.setType(markerMat, false);
                    if (b.getBlockData() instanceof org.bukkit.block.data.Directional mDir) {
                        mDir.setFacing(facing);
                        b.setBlockData(mDir, false);
                    }
                    markerCount++;
                }
            }
        }

        File outFile;
        if (overwriteInstalled && origEntry != null) {
            outFile = origEntry.file();
        } else {
            File expDir = new File(plugin.getDataFolder(), "schematics/exports");
            expDir.mkdirs();
            String suffix = (target.variant() != null && !target.variant().equalsIgnoreCase("default"))
                    ? "_" + target.variant() : "";
            outFile = new File(expDir, type.getKey() + suffix + ".schem");
        }

        boolean ok = false;
        try {
            ok = worldEditHook.saveRegionBackup(world, bounds, target.x(), target.y(), target.z(), outFile);
        } finally {
            // Immediately restore live barrels, facing, PDC tags and contents
            for (Object[] entry : restoredBlocks) {
                Block b = (Block) entry[0];
                org.bukkit.block.data.BlockData origData = (org.bukkit.block.data.BlockData) entry[1];
                ItemStack[] contents = (ItemStack[]) entry[2];
                String rawPdc = (String) entry[3];
                b.setBlockData(origData, false);
                if (b.getState() instanceof org.bukkit.block.Barrel barrel) {
                    if (rawPdc != null) {
                        barrel.getPersistentDataContainer().set(lootTierKey, PersistentDataType.STRING, rawPdc);
                    }
                    if (contents != null) {
                        barrel.getInventory().setContents(contents);
                    }
                    barrel.update(true, false);
                }
            }
        }

        if (!ok) {
            return new PasteResult(false, target, markerCount, "Error al guardar backup con WorldEdit.");
        }
        return new PasteResult(true, target, markerCount, outFile.getPath());
    }

    /**
     * Exports a live structure directly by world origin & schematic type (works even without a DB row),
     * preserving manual in-game edits and converting loot barrels (via PDC lootTierKey) back into markers.
     */
    public PasteResult exportStructureAt(World world, StructureType type, String variant,
                                         int ox, int oy, int oz, boolean overwriteInstalled) {
        if (worldEditHook == null || !worldEditHook.isAvailable()) {
            return new PasteResult(false, null, 0, "WorldEdit no está disponible.");
        }
        if (world == null || type == null) {
            return new PasteResult(false, null, 0, "Mundo o tipo inválido.");
        }
        WorldEditHook.SchematicEntry origEntry = worldEditHook.pickSchematic(type, variant, random);
        if (origEntry == null) {
            return new PasteResult(false, null, 0, "No existe schematic para " + type.getKey() + " (" + variant + ").");
        }
        WorldEditHook.RotatedFootprint fp = worldEditHook.getRotatedFootprint(origEntry.file(), 0);
        if (fp == null) {
            return new PasteResult(false, null, 0, "No se pudo leer el schematic " + origEntry.file().getName());
        }
        WorldEditHook.PasteBounds bounds = new WorldEditHook.PasteBounds(
                ox + fp.minOffX(),
                Math.max(world.getMinHeight(), oy + fp.minOffY()),
                oz + fp.minOffZ(),
                ox + fp.maxOffX(),
                Math.min(world.getMaxHeight() - 1, oy + fp.maxOffY()),
                oz + fp.maxOffZ()
        );
        List<Object[]> restoredBlocks = new ArrayList<>();
        int markerCount = 0;
        for (int bx = bounds.minX(); bx <= bounds.maxX(); bx++) {
            for (int by = bounds.minY(); by <= bounds.maxY(); by++) {
                for (int bz = bounds.minZ(); bz <= bounds.maxZ(); bz++) {
                    Block b = world.getBlockAt(bx, by, bz);
                    if (b.getType() != Material.BARREL) continue;
                    String key = locationKey(b.getLocation());
                    LootChestState st = lootChests.get(key);
                    LootCrateTier tier = st != null ? st.tier : null;
                    if (tier == null) {
                        var state = b.getState();
                        if (state instanceof org.bukkit.block.TileState ts) {
                            String rawTier = ts.getPersistentDataContainer().get(lootTierKey, PersistentDataType.STRING);
                            if (rawTier != null) {
                                try { tier = LootCrateTier.valueOf(rawTier.toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException ignored) {}
                            }
                        }
                    }
                    if (tier == null) continue;
                    Material markerMat = switch (tier) {
                        case COMMON -> Material.LIME_GLAZED_TERRACOTTA;
                        case MEDICAL -> Material.PINK_GLAZED_TERRACOTTA;
                        case MILITARY -> Material.ORANGE_GLAZED_TERRACOTTA;
                        case ELITE -> Material.MAGENTA_GLAZED_TERRACOTTA;
                    };
                    org.bukkit.block.data.BlockData origData = b.getBlockData().clone();
                    org.bukkit.block.BlockFace facing = org.bukkit.block.BlockFace.NORTH;
                    if (origData instanceof org.bukkit.block.data.Directional dir) {
                        facing = dir.getFacing();
                        if (facing == org.bukkit.block.BlockFace.UP || facing == org.bukkit.block.BlockFace.DOWN) {
                            facing = org.bukkit.block.BlockFace.NORTH;
                        }
                    }
                    ItemStack[] contents = null;
                    String rawPdc = null;
                    if (b.getState() instanceof org.bukkit.block.Barrel barrel) {
                        contents = barrel.getInventory().getContents().clone();
                        rawPdc = barrel.getPersistentDataContainer().get(lootTierKey, PersistentDataType.STRING);
                    }
                    restoredBlocks.add(new Object[]{b, origData, contents, rawPdc});
                    b.setType(markerMat, false);
                    if (b.getBlockData() instanceof org.bukkit.block.data.Directional mDir) {
                        mDir.setFacing(facing);
                        b.setBlockData(mDir, false);
                    }
                    markerCount++;
                }
            }
        }
        File outFile;
        if (overwriteInstalled) {
            outFile = origEntry.file();
        } else {
            File expDir = new File(plugin.getDataFolder(), "schematics/exports");
            expDir.mkdirs();
            String suffix = (variant != null && !variant.equalsIgnoreCase("default")) ? "_" + variant : "";
            outFile = new File(expDir, type.getKey() + suffix + ".schem");
        }
        boolean ok = false;
        try {
            ok = worldEditHook.saveRegionBackup(world, bounds, ox, oy, oz, outFile);
        } finally {
            for (Object[] entry : restoredBlocks) {
                Block b = (Block) entry[0];
                org.bukkit.block.data.BlockData origData = (org.bukkit.block.data.BlockData) entry[1];
                ItemStack[] contents = (ItemStack[]) entry[2];
                String rawPdc = (String) entry[3];
                b.setBlockData(origData, false);
                if (b.getState() instanceof org.bukkit.block.Barrel barrel) {
                    if (rawPdc != null) {
                        barrel.getPersistentDataContainer().set(lootTierKey, PersistentDataType.STRING, rawPdc);
                    }
                    if (contents != null) {
                        barrel.getInventory().setContents(contents);
                    }
                    barrel.update(true, false);
                }
            }
        }
        if (!ok) {
            return new PasteResult(false, null, markerCount, "Error al guardar backup con WorldEdit.");
        }
        return new PasteResult(true, null, markerCount, outFile.getPath());
    }

    // ==================== LOOT MARKER SCANNER & SMALL ROTATING POOL ====================

    public record ScannedMarker(Block block, LootCrateTier fixedTier) {}

    /**
     * Scans pasted bounds and converts loot markers into physical BARREL blocks:
     * 1) Oriented Glazed Terracotta sentinel blocks:
     *    LIME -> COMMON, PINK -> MEDICAL, ORANGE -> MILITARY, MAGENTA -> ELITE
     * 2) Signs with [LOOT:<TIER>] on line 1 (front side)
     *
     * For MONUMENTS: registers each barrel directly with its fixed tier (including ELITE).
     * For SMALL structures: places all barrels physically, then delegates to registerStructureLootSlots()
     * so only 1-2 (rarely 3) randomly receive loot per refill cycle, capped at MILITARY (never ELITE).
     */
    public List<ScannedMarker> scanAndConvertLootMarkers(World world, WorldEditHook.PasteBounds bounds, boolean smallPoolMode) {
        List<ScannedMarker> found = new ArrayList<>();
        if (world == null || bounds == null) return found;

        for (int bx = bounds.minX(); bx <= bounds.maxX(); bx++) {
            for (int by = bounds.minY(); by <= bounds.maxY(); by++) {
                for (int bz = bounds.minZ(); bz <= bounds.maxZ(); bz++) {
                    Block b = world.getBlockAt(bx, by, bz);
                    Material m = b.getType();

                    LootCrateTier markerTier = tierFromMarkerBlock(m);
                    if (markerTier != null) {
                        BlockFace facing = BlockFace.UP;
                        if (b.getBlockData() instanceof Directional dir) {
                            facing = dir.getFacing();
                        }
                        placeBarrelBlock(b, facing);
                        if (!smallPoolMode) {
                            registerLootChest(b, markerTier);
                        }
                        found.add(new ScannedMarker(b, markerTier));
                        continue;
                    }

                    if (org.bukkit.Tag.ALL_SIGNS.isTagged(m) && b.getState() instanceof Sign sign) {
                        String line0 = PlainTextComponentSerializer.plainText()
                                .serialize(sign.getSide(Side.FRONT).line(0)).trim();
                        LootCrateTier signTier = parseLootSignTag(line0);
                        if (signTier != null) {
                            BlockFace facing = BlockFace.UP;
                            if (b.getBlockData() instanceof Directional dir) {
                                facing = dir.getFacing();
                            }
                            placeBarrelBlock(b, facing);
                            if (!smallPoolMode) {
                                registerLootChest(b, signTier);
                            }
                            found.add(new ScannedMarker(b, signTier));
                        }
                    }
                }
            }
        }
        return found;
    }

    private int registerStructureLootSlots(World world, StructureInstance inst, List<ScannedMarker> markers) {
        if (inst == null || markers == null || markers.isEmpty()) return 0;
        if (inst.category() != StructureCategory.SMALL) {
            return markers.size();
        }

        List<SqliteClanRepository.LootSlotRecord> slots = new ArrayList<>(markers.size());
        for (ScannedMarker m : markers) {
            Block b = m.block();
            slots.add(new SqliteClanRepository.LootSlotRecord(inst.id(), world.getName(), b.getX(), b.getY(), b.getZ()));
        }
        lootSlotsByStructure.put(inst.id(), slots);
        if (repository != null) {
            repository.saveStructureLootSlots(inst.id(), slots);
        }
        return rollSmallStructureCycle(world, inst.id());
    }

    /**
     * Rotates active loot randomly across a small structure's placed barrels:
     * - Picks 1-2 (rarely 3) active barrels from the pool
     * - Rolls random tier per active barrel (COMMON / MEDICAL / rare MILITARY, NEVER ELITE)
     * - Leaves non-selected barrels physically present but empty
     */
    public int rollSmallStructureCycle(World world, long structureId) {
        List<SqliteClanRepository.LootSlotRecord> slots = lootSlotsByStructure.get(structureId);
        if (world == null || slots == null || slots.isEmpty()) return 0;

        int activeCount = StructureDistributionValidator.rollSmallActiveCrateCount(
                slots.size(), smallMaxActiveCrates, smallCountWeight1, smallCountWeight2, smallCountWeight3, random);

        List<SqliteClanRepository.LootSlotRecord> shuffled = new ArrayList<>(slots);
        Collections.shuffle(shuffled);
        Set<Integer> chosenIdx = new HashSet<>();
        for (int i = 0; i < Math.min(activeCount, shuffled.size()); i++) {
            chosenIdx.add(i);
        }

        for (int i = 0; i < shuffled.size(); i++) {
            SqliteClanRepository.LootSlotRecord s = shuffled.get(i);
            if (!world.isChunkLoaded(s.x() >> 4, s.z() >> 4)) continue;
            Block b = world.getBlockAt(s.x(), s.y(), s.z());
            if (!(b.getState() instanceof Container container)) continue;

            PersistentDataContainer pdc = container.getPersistentDataContainer();
            pdc.set(lootStructureIdKey, PersistentDataType.LONG, structureId);

            if (chosenIdx.contains(i)) {
                LootCrateTier rolled = StructureDistributionValidator.rollSmallCrateTier(
                        smallTierCommonWeight, smallTierMedicalWeight, smallTierMilitaryWeight, random);
                pdc.set(lootTierKey, PersistentDataType.STRING, rolled.name());
                pdc.set(lootActiveKey, PersistentDataType.BYTE, (byte) 1);
                pdc.set(lootNextRefillKey, PersistentDataType.LONG, 0L);
                container.getInventory().clear();
                container.update();

                Location loc = b.getLocation();
                LootChestState state = new LootChestState(rolled, false, 0L);
                lootChests.put(locationKey(loc), state);
                lootChestLocations.put(loc, state);
            } else {
                pdc.set(lootTierKey, PersistentDataType.STRING, LootCrateTier.COMMON.name());
                pdc.set(lootActiveKey, PersistentDataType.BYTE, (byte) 0);
                pdc.set(lootNextRefillKey, PersistentDataType.LONG, Long.MAX_VALUE);
                container.getInventory().clear();
                container.update();

                Location loc = b.getLocation();
                lootChests.remove(locationKey(loc));
                lootChestLocations.remove(loc);
                if (blockVisualService != null) {
                    blockVisualService.hideLootCrateVisual(loc);
                }
            }
        }
        smallNextCycleMillis.put(structureId, Long.MAX_VALUE);
        if (repository != null) {
            repository.deleteStructureRefillTime(structureId);
        }
        if (floatingTitleService != null) {
            StructureInstance inst = findStructureById(structureId);
            if (inst != null) floatingTitleService.updateStructureTitle(inst);
        }
        return activeCount;
    }

    private void persistSmallNextCycle(World world, long structureId, long nextCycleAt) {
        smallNextCycleMillis.put(structureId, nextCycleAt);
        if (repository != null) {
            repository.saveStructureRefillTime(structureId, nextCycleAt);
        }
        List<SqliteClanRepository.LootSlotRecord> slots = lootSlotsByStructure.get(structureId);
        if (world == null || slots == null) return;
        for (SqliteClanRepository.LootSlotRecord s : slots) {
            if (!world.isChunkLoaded(s.x() >> 4, s.z() >> 4)) continue;
            Block sb = world.getBlockAt(s.x(), s.y(), s.z());
            if (sb.getState() instanceof Container sc) {
                sc.getPersistentDataContainer().set(lootNextRefillKey, PersistentDataType.LONG, nextCycleAt);
                sc.update();
            }
        }
    }

    private void persistMonumentNextCycle(long structureId, long nextCycleAt) {
        monumentNextCycleMillis.put(structureId, nextCycleAt);
        if (repository != null) {
            repository.saveStructureRefillTime(structureId, nextCycleAt);
        }
    }

    private StructureInstance findStructureAt(Location loc) {
        if (loc == null || loc.getWorld() == null) return null;
        String wKey = loc.getWorld().getName().toLowerCase(Locale.ROOT);
        Map<Long, List<StructureInstance>> chunkMap = structuresByChunk.get(wKey);
        if (chunkMap == null) return null;
        int bx = loc.getBlockX();
        int by = loc.getBlockY();
        int bz = loc.getBlockZ();
        List<StructureInstance> bucket = chunkMap.get(TerritoryIndex.chunkKey(Math.floorDiv(bx, 16), Math.floorDiv(bz, 16)));
        if (bucket == null) return null;
        synchronized (bucket) {
            for (StructureInstance inst : bucket) {
                if (inst.contains(loc.getWorld().getName(), bx, by, bz, 2)) {
                    return inst;
                }
            }
        }
        return null;
    }

    private boolean hasAnyActiveBarrelLeft(World world, long structureId) {
        List<SqliteClanRepository.LootSlotRecord> slots = lootSlotsByStructure.get(structureId);
        if (world == null || slots == null) return false;
        for (SqliteClanRepository.LootSlotRecord s : slots) {
            if (!world.isChunkLoaded(s.x() >> 4, s.z() >> 4)) continue;
            Block b = world.getBlockAt(s.x(), s.y(), s.z());
            if (b.getState() instanceof Container c) {
                byte act = c.getPersistentDataContainer().getOrDefault(lootActiveKey, PersistentDataType.BYTE, (byte) 0);
                if (act == 1) return true;
            }
        }
        return false;
    }

    public static LootCrateTier tierFromMarkerBlock(Material m) {
        return m == null ? null : StructureDistributionValidator.tierFromMarkerMaterialName(m.name());
    }

    public static LootCrateTier parseLootSignTag(String rawLine) {
        return StructureDistributionValidator.parseLootSignTag(rawLine);
    }

    private void placeBarrelBlock(Block b, BlockFace facing) {
        b.setType(Material.BARREL, false);
        if (b.getBlockData() instanceof Directional dir) {
            dir.setFacing(facing != null ? facing : BlockFace.UP);
            b.setBlockData(dir, false);
        }
    }

    // ==================== STRUCTURE PROTECTION QUERIES (O(1) CHUNK INDEXED) ====================

    /**
     * Returns true if `loc` falls inside any protected structure (all MONUMENTS, plus SMALL structures
     * when protect-small-structures is enabled). Used by ProtectionService, ClanService & SpecialItemService.
     */
    public boolean isInsideProtectedStructure(Location loc, int extraMargin) {
        if (loc == null || loc.getWorld() == null) return false;
        String wKey = loc.getWorld().getName().toLowerCase(Locale.ROOT);
        Map<Long, List<StructureInstance>> chunkMap = structuresByChunk.get(wKey);
        if (chunkMap != null) {
            int bx = loc.getBlockX();
            int by = loc.getBlockY();
            int bz = loc.getBlockZ();
            int chunkSpan = extraMargin <= 2 ? 0 : Math.floorDiv(extraMargin + 15, 16);
            int baseCx = Math.floorDiv(bx, 16);
            int baseCz = Math.floorDiv(bz, 16);
            for (int dcx = -chunkSpan; dcx <= chunkSpan; dcx++) {
                for (int dcz = -chunkSpan; dcz <= chunkSpan; dcz++) {
                    List<StructureInstance> bucket = chunkMap.get(TerritoryIndex.chunkKey(baseCx + dcx, baseCz + dcz));
                    if (bucket == null) continue;
                    synchronized (bucket) {
                        for (StructureInstance inst : bucket) {
                            if (inst.category() == StructureCategory.SMALL && !protectSmallStructures) continue;
                            if (inst.contains(loc.getWorld().getName(), bx, by, bz, extraMargin)) {
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return worldGuardHook != null && worldGuardHook.isInProtectedMonumentOrSpawn(loc);
    }

    public boolean isInsideMonument(Location loc, int extraMargin) {
        if (loc == null || loc.getWorld() == null) return false;
        String w = loc.getWorld().getName();
        int bx = loc.getBlockX();
        int bz = loc.getBlockZ();
        synchronized (structureInstances) {
            for (StructureInstance inst : structureInstances) {
                if (inst.category() == StructureCategory.MONUMENT
                        && inst.containsHorizontal(w, bx, bz, extraMargin)) {
                    return true;
                }
            }
        }
        return worldGuardHook != null && worldGuardHook.isInProtectedMonumentOrSpawn(loc);
    }

    public boolean isNearAnyMonument(String worldName, int bx, int bz, int minDistance) {
        if (minDistance <= 0) return false;
        synchronized (structureInstances) {
            for (StructureInstance inst : structureInstances) {
                if (inst.category() != StructureCategory.MONUMENT) continue;
                if (!inst.world().equalsIgnoreCase(worldName)) continue;
                // Measure edge-to-edge distance from the monument's real bounding box (not just its center!)
                double distToEdge = StructureDistributionValidator.distanceToBox2D(
                        bx, bz, inst.minX(), inst.maxX(), inst.minZ(), inst.maxZ());
                if (distToEdge < minDistance) return true;
            }
        }
        return false;
    }

    /**
     * Rehydrates monument and small-structure loot barrels inside a loaded chunk from their PDC tags
     * so 3D ItemDisplay visuals, particles, and refill timers survive chunk unloads and server restarts.
     */
    public void rehydrateChunkLootChests(Chunk chunk) {
        if (chunk == null) return;
        World world = chunk.getWorld();
        if (world.getEnvironment() != World.Environment.NORMAL) return;

        long now = System.currentTimeMillis();
        for (BlockState tile : chunk.getTileEntities()) {
            if (!(tile instanceof Container container)) continue;
            Material type = tile.getType();
            if (type != Material.BARREL && type != Material.CHEST && type != Material.TRAPPED_CHEST) continue;

            PersistentDataContainer pdc = container.getPersistentDataContainer();
            String tierRaw = pdc.get(lootTierKey, PersistentDataType.STRING);
            Long structId = pdc.get(lootStructureIdKey, PersistentDataType.LONG);
            if (tierRaw == null && structId == null) continue;

            Location loc = tile.getLocation();
            String key = locationKey(loc);

            if (structId != null && lootSlotsByStructure.containsKey(structId)) {
                long persistedNext = pdc.getOrDefault(lootNextRefillKey, PersistentDataType.LONG, Long.MAX_VALUE);
                if (persistedNext > 0L && persistedNext < Long.MAX_VALUE) {
                    long existingNext = smallNextCycleMillis.getOrDefault(structId, Long.MAX_VALUE);
                    if (existingNext == Long.MAX_VALUE || persistedNext < existingNext) {
                        smallNextCycleMillis.put(structId, persistedNext);
                    }
                }
                long nextCycle = smallNextCycleMillis.getOrDefault(structId, Long.MAX_VALUE);
                if (now >= nextCycle) {
                    // Wait until all slots or player interaction? Re-roll immediately only if already expired
                    rollSmallStructureCycle(world, structId);
                    continue;
                }
                byte active = pdc.getOrDefault(lootActiveKey, PersistentDataType.BYTE, (byte) 0);
                if (active == 1) {
                    LootCrateTier rolled = LootCrateTier.fromString(tierRaw);
                    LootCrateTier capped = (rolled == LootCrateTier.ELITE) ? LootCrateTier.MILITARY : rolled;
                    LootChestState state = new LootChestState(capped, false, 0L);
                    lootChests.put(key, state);
                    lootChestLocations.put(loc, state);
                } else {
                    lootChests.remove(key);
                    lootChestLocations.remove(loc);
                }
            } else if (tierRaw != null) {
                LootCrateTier tier = LootCrateTier.fromString(tierRaw);
                long chestCycleEnd = pdc.getOrDefault(lootNextRefillKey, PersistentDataType.LONG, 0L);
                StructureInstance owner = (structId != null)
                        ? findStructureById(structId)
                        : findStructureAt(loc);
                if (owner != null && owner.category() == StructureCategory.MONUMENT) {
                    long structCycleEnd = monumentNextCycleMillis.getOrDefault(owner.id(), 0L);
                    boolean lootedInActiveCycle = (structCycleEnd > now) && (chestCycleEnd >= structCycleEnd);
                    LootChestState state = new LootChestState(tier, lootedInActiveCycle, lootedInActiveCycle ? structCycleEnd : 0L);
                    lootChests.put(key, state);
                    lootChestLocations.put(loc, state);
                } else {
                    boolean looted = chestCycleEnd > now;
                    LootChestState state = new LootChestState(tier, looted, chestCycleEnd);
                    lootChests.put(key, state);
                    lootChestLocations.put(loc, state);
                }
            }
        }
    }

    /**
     * Rolls any small structure whose 1h structure-wide cycle has expired while its chunk is loaded,
     * so 3D crate visuals and particles refresh automatically even if players stay nearby.
     */
    public void tickExpiredSmallCycles() {
        long now = System.currentTimeMillis();
        for (Map.Entry<Long, Long> entry : smallNextCycleMillis.entrySet()) {
            long nextAt = entry.getValue();
            if (nextAt == Long.MAX_VALUE || now < nextAt) continue;
            long structId = entry.getKey();
            List<SqliteClanRepository.LootSlotRecord> slots = lootSlotsByStructure.get(structId);
            if (slots == null || slots.isEmpty()) continue;
            SqliteClanRepository.LootSlotRecord first = slots.get(0);
            World w = Bukkit.getWorld(first.world());
            if (w == null || !w.isChunkLoaded(first.x() >> 4, first.z() >> 4)) continue;
            rollSmallStructureCycle(w, structId);
        }
    }

    /**
     * Rehydrates all currently loaded chunks (called once on startup/reload after DB load).
     */
    public void rehydrateLoadedChunks() {
        for (World world : Bukkit.getWorlds()) {
            if (world.getEnvironment() != World.Environment.NORMAL) continue;
            for (Chunk chunk : world.getLoadedChunks()) {
                rehydrateChunkLootChests(chunk);
            }
        }
    }

    // ==================== LOOT INTERACTION & DISTANCE-SCALED REFILL ====================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerOpenLootChest(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || event.getClickedBlock() == null) return;
        if (event.useInteractedBlock() == org.bukkit.event.Event.Result.DENY) return;
        if (event.getPlayer().isSneaking() && event.getItem() != null && event.getItem().getType().isBlock()) return;
        Block b = event.getClickedBlock();
        if (b.getType() != Material.CHEST && b.getType() != Material.BARREL && b.getType() != Material.TRAPPED_CHEST) return;

        long now = System.currentTimeMillis();

        if (b.getState() instanceof Container container) {
            PersistentDataContainer pdc = container.getPersistentDataContainer();

            // 1. Small structure rotating barrel pool handling
            Long structId = pdc.get(lootStructureIdKey, PersistentDataType.LONG);
            if (structId != null && lootSlotsByStructure.containsKey(structId)) {
                long nextCycle = smallNextCycleMillis.getOrDefault(structId, Long.MAX_VALUE);
                if (nextCycle == Long.MAX_VALUE) {
                    long persistedNext = pdc.getOrDefault(lootNextRefillKey, PersistentDataType.LONG, Long.MAX_VALUE);
                    if (persistedNext > 0L && persistedNext < Long.MAX_VALUE) {
                        nextCycle = persistedNext;
                        smallNextCycleMillis.put(structId, nextCycle);
                    }
                }
                if (now >= nextCycle) {
                    rollSmallStructureCycle(b.getWorld(), structId);
                    if (!(b.getState() instanceof Container refreshed)) return;
                    container = refreshed;
                    pdc = container.getPersistentDataContainer();
                }

                byte isActive = pdc.getOrDefault(lootActiveKey, PersistentDataType.BYTE, (byte) 0);
                if (isActive != 1) {
                    // Restart safety: if no active barrels remain and no cycle timer is scheduled, start one
                    if (!hasAnyActiveBarrelLeft(b.getWorld(), structId)
                            && smallNextCycleMillis.getOrDefault(structId, Long.MAX_VALUE) == Long.MAX_VALUE) {
                        persistSmallNextCycle(b.getWorld(), structId, now + smallRefillMillis);
                    }
                    // Inactive barrel in this cycle -> opens empty cleanly
                    return;
                }

                LootCrateTier rolledTier = LootCrateTier.fromString(pdc.get(lootTierKey, PersistentDataType.STRING));
                final LootCrateTier tier = (rolledTier == LootCrateTier.ELITE) ? LootCrateTier.MILITARY : rolledTier; // Hard safety cap on small structures

                if (tier.requiresKeycard() && configService.isAdvancedChestRequireKey() && specialItemService != null) {
                    Player opener = event.getPlayer();
                    ItemStack hand = opener.getInventory().getItemInMainHand();
                    if (!"ADVANCED_KEY".equals(specialItemService.getSpecialId(hand))) {
                        event.setCancelled(true);
                        if (localizationService != null) {
                            localizationService.sendMessage(opener, "structure-key-required");
                        }
                        if (hudService != null) hudService.playSound(opener, "error");
                        return;
                    }
                    hand.subtract(1);
                }

                // Start structure-wide 1h refill cycle as soon as the first active barrel is looted
                long activeCycleEnd = smallNextCycleMillis.getOrDefault(structId, Long.MAX_VALUE);
                if (activeCycleEnd == Long.MAX_VALUE || now >= activeCycleEnd) {
                    activeCycleEnd = now + smallRefillMillis;
                    persistSmallNextCycle(b.getWorld(), structId, activeCycleEnd);
                }

                pdc.set(lootActiveKey, PersistentDataType.BYTE, (byte) 0);
                pdc.set(lootNextRefillKey, PersistentDataType.LONG, activeCycleEnd);
                container.update();
                refillChest(b, tier);

                Location loc = b.getLocation();
                LootChestState tracked = lootChests.computeIfAbsent(locationKey(loc),
                        k -> new LootChestState(tier, true, now + smallRefillMillis));
                tracked.looted = true;
                tracked.nextRefillTime = activeCycleEnd;
                lootChestLocations.put(loc, tracked);

                if (blockVisualService != null) {
                    blockVisualService.hideLootCrateVisual(loc);
                }
                if (floatingTitleService != null) {
                    StructureInstance inst = findStructureById(structId);
                    if (inst != null) floatingTitleService.updateStructureTitle(inst);
                }
                if (tier.requiresKeycard() && hudService != null) {
                    hudService.playSoundAt(loc, "keycard-unlock", 1.0f);
                }
                if (progressionService != null && clanService != null && tier.getClanXpReward() > 0) {
                    Clan c = clanService.getClanByPlayer(event.getPlayer().getUniqueId());
                    if (c != null) {
                        boolean es = configService.getLanguage().toLowerCase(Locale.ROOT).startsWith("es");
                        progressionService.awardXp(c, tier.getClanXpReward(), tier.getDisplayName(es));
                    }
                }
                return;
            }

            // 2. Monument / fixed-tier loot crates (structure-wide refill cycle!)
            String tierRaw = pdc.get(lootTierKey, PersistentDataType.STRING);
            if (tierRaw != null) {
                LootCrateTier tier = LootCrateTier.fromString(tierRaw);
                StructureInstance owner = (structId != null)
                        ? findStructureById(structId)
                        : findStructureAt(b.getLocation());

                long chestCycleEnd = pdc.getOrDefault(lootNextRefillKey, PersistentDataType.LONG, 0L);
                long cycleEnd;
                boolean canLoot;

                if (owner != null && owner.category() == StructureCategory.MONUMENT) {
                    cycleEnd = monumentNextCycleMillis.getOrDefault(owner.id(), 0L);
                    if (cycleEnd <= now) {
                        // Previous cycle ended (or none started yet) -> ready to start a new 3h structure-wide cycle
                        canLoot = true;
                        cycleEnd = now + monumentRefillMillis;
                    } else {
                        // Cycle is active: each chest can still be looted once during this cycle
                        canLoot = chestCycleEnd < cycleEnd;
                    }
                } else {
                    canLoot = now >= chestCycleEnd;
                    long respawnMs = respawnMillisByTier.getOrDefault(tier, monumentRefillMillis);
                    cycleEnd = now + respawnMs;
                }

                if (canLoot) {
                    if (tier.requiresKeycard() && configService.isAdvancedChestRequireKey() && specialItemService != null) {
                        Player opener = event.getPlayer();
                        ItemStack hand = opener.getInventory().getItemInMainHand();
                        if (!"ADVANCED_KEY".equals(specialItemService.getSpecialId(hand))) {
                            event.setCancelled(true);
                            if (localizationService != null) {
                                localizationService.sendMessage(opener, "structure-key-required");
                            }
                            if (hudService != null) hudService.playSound(opener, "error");
                            return;
                        }
                        hand.subtract(1);
                    }

                    // Persist structure-wide cycle timestamp when this is the first chest looted in the cycle
                    if (owner != null && owner.category() == StructureCategory.MONUMENT) {
                        if (monumentNextCycleMillis.getOrDefault(owner.id(), 0L) <= now) {
                            persistMonumentNextCycle(owner.id(), cycleEnd);
                        }
                        pdc.set(lootStructureIdKey, PersistentDataType.LONG, owner.id());
                    }

                    pdc.set(lootNextRefillKey, PersistentDataType.LONG, cycleEnd);
                    container.update();
                    refillChest(b, tier);

                    final long finalCycleEnd = cycleEnd;
                    LootChestState tracked = lootChests.computeIfAbsent(locationKey(b.getLocation()),
                            k -> new LootChestState(tier, true, finalCycleEnd));
                    tracked.looted = true;
                    tracked.nextRefillTime = finalCycleEnd;
                    lootChestLocations.put(b.getLocation(), tracked);

                    if (blockVisualService != null) {
                        blockVisualService.hideLootCrateVisual(b.getLocation());
                    }
                    if (floatingTitleService != null && owner != null) {
                        floatingTitleService.updateStructureTitle(owner);
                    }
                    if (tier.requiresKeycard() && hudService != null) {
                        hudService.playSoundAt(b.getLocation(), "keycard-unlock", tier == LootCrateTier.ELITE ? 0.85f : 1.0f);
                    }
                    if (progressionService != null && clanService != null && tier.getClanXpReward() > 0) {
                        Clan c = clanService.getClanByPlayer(event.getPlayer().getUniqueId());
                        if (c != null) {
                            boolean es = configService.getLanguage().toLowerCase(Locale.ROOT).startsWith("es");
                            progressionService.awardXp(c, tier.getClanXpReward(), tier.getDisplayName(es));
                        }
                    }
                }
                return;
            }
        }

        String key = locationKey(b.getLocation());
        LootChestState state = lootChests.get(key);
        if (state != null) {
            if (!state.looted || now >= state.nextRefillTime) {
                refillChest(b, state.tier);
                state.looted = true;
                state.nextRefillTime = now + respawnMillisByTier.getOrDefault(state.tier, 300_000L);
            }
        }
    }

    private double getDistanceMultiplier(Location loc) {
        if (loc == null || loc.getWorld() == null) return 1.0;
        Location spawn = loc.getWorld().getSpawnLocation();
        return StructureDistributionValidator.computeDistanceLootMultiplier(
                loc.getBlockX(), loc.getBlockZ(),
                spawn.getBlockX(), spawn.getBlockZ(),
                ring1Radius, ring2Radius, ring1Mult, ring2Mult, ring3Mult);
    }

    private void refillChest(Block block, LootCrateTier tier) {
        if (!(block.getState() instanceof Container container)) return;
        Inventory inv = container.getInventory();
        inv.clear();

        double distMult = getDistanceMultiplier(block.getLocation());
        LootTable table = lootTables.getOrDefault(tier, lootTables.get(LootCrateTier.COMMON));
        Map<String, Integer> items = table.generateLoot(random);

        for (Map.Entry<String, Integer> entry : items.entrySet()) {
            Material mat = Material.matchMaterial(entry.getKey());
            if (mat != null) {
                int scaledAmt = Math.max(1, Math.min(mat.getMaxStackSize(), (int) Math.round(entry.getValue() * distMult)));
                putRandomEmptySlot(inv, new ItemStack(mat, scaledAmt));
            }
        }

        // Tier-specific bonus drops scaled by distance ring
        switch (tier) {
            case COMMON -> {
                if (specialItemService != null && random.nextDouble() <= Math.min(0.65, 0.35 * distMult)) {
                    String[] commonDrops = {"key", "lock", "hammer", "syringe",
                            "vault_visor", "vault_chest", "vault_legs", "vault_boots",
                            "outlaw_hat", "outlaw_boots"};
                    ItemStack drop = specialItemService.createByType(commonDrops[random.nextInt(commonDrops.length)], "Scrap");
                    if (drop != null) putRandomEmptySlot(inv, drop);
                }
            }
            case MEDICAL -> {
                putRandomEmptySlot(inv, createPotion(PotionType.STRONG_HEALING));
                if (random.nextDouble() <= Math.min(0.90, 0.50 * distMult)) {
                    putRandomEmptySlot(inv, createPotion(random.nextBoolean() ? PotionType.STRONG_REGENERATION : PotionType.STRONG_SWIFTNESS));
                }
                if (specialItemService != null && random.nextDouble() <= Math.min(0.90, 0.70 * distMult)) {
                    String[] medDrops = {"syringe", "syringe", "syringe", "hazmat", "hazmat_chest", "hazmat_legs", "hazmat_boots",
                            "vault_chest", "vault_legs", "arctic_hood", "arctic_boots", "banner"};
                    ItemStack drop = specialItemService.createByType(medDrops[random.nextInt(medDrops.length)], "Medical");
                    if (drop != null) putRandomEmptySlot(inv, drop);
                }
            }
            case MILITARY -> {
                if (random.nextDouble() <= Math.min(0.85, 0.55 * distMult)) {
                    putRandomEmptySlot(inv, createEnchantedCombatGear(distMult >= 1.45));
                }
                if (specialItemService != null && random.nextDouble() <= Math.min(0.90, 0.65 * distMult)) {
                    String[] milDrops = {"c4", "syringe", "radar", "landmine", "flare", "lock", "berserk", "banner",
                            "cleaver", "blade", "crossbow", "shield",
                            "scrap_helmet", "scrap_chest", "scrap_legs", "scrap_boots",
                            "outlaw_hat", "outlaw_chest", "outlaw_legs", "outlaw_boots",
                            "roadsign_helmet", "roadsign_chest", "roadsign_legs", "roadsign_boots",
                            "arctic_hood", "arctic_chest", "arctic_legs", "arctic_boots"};
                    ItemStack drop = specialItemService.createByType(milDrops[random.nextInt(milDrops.length)], "Military");
                    if (drop != null) putRandomEmptySlot(inv, drop);
                }
            }
            case ELITE -> {
                putRandomEmptySlot(inv, createEnchantedCombatGear(true));
                if (specialItemService != null) {
                    String[] eliteDrops = {"c4", "flare", "berserk", "core", "radar", "banner", "landmine",
                            "flamethrower", "crossbow", "hazmat", "cleaver",
                            "t60_helmet", "t60_chest", "t60_legs", "t60_boots",
                            "arctic_hood", "arctic_chest", "arctic_legs", "arctic_boots",
                            "roadsign_helmet", "roadsign_chest"};
                    int count = random.nextDouble() <= Math.min(0.85, 0.45 * distMult) ? 2 : 1;
                    for (int i = 0; i < count; i++) {
                        ItemStack drop = specialItemService.createByType(eliteDrops[random.nextInt(eliteDrops.length)], "Elite");
                        if (drop != null) putRandomEmptySlot(inv, drop);
                    }
                }
            }
        }

        if (worldEffectsService != null) {
            worldEffectsService.playChestRefillBurst(block.getLocation(), tier);
        }
    }

    private void putRandomEmptySlot(Inventory inv, ItemStack item) {
        int size = inv.getSize();
        for (int tries = 0; tries < 12; tries++) {
            int slot = random.nextInt(size);
            if (inv.getItem(slot) == null) {
                inv.setItem(slot, item);
                return;
            }
        }
        inv.addItem(item);
    }

    private ItemStack createPotion(PotionType type) {
        ItemStack stack = new ItemStack(Material.POTION, 1);
        if (stack.getItemMeta() instanceof PotionMeta meta) {
            meta.setBasePotionType(type);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack createEnchantedCombatGear(boolean elite) {
        Material[] pool = elite
                ? new Material[]{Material.DIAMOND_SWORD, Material.DIAMOND_CHESTPLATE, Material.DIAMOND_HELMET, Material.DIAMOND_LEGGINGS, Material.BOW, Material.CROSSBOW}
                : new Material[]{Material.IRON_SWORD, Material.IRON_CHESTPLATE, Material.IRON_HELMET, Material.DIAMOND_BOOTS, Material.BOW, Material.SHIELD};
        Material chosen = pool[random.nextInt(pool.length)];
        ItemStack gear = new ItemStack(chosen, 1);
        if (chosen.name().endsWith("_SWORD")) {
            gear.addUnsafeEnchantment(Enchantment.SHARPNESS, elite ? 4 : 2 + random.nextInt(2));
            gear.addUnsafeEnchantment(Enchantment.UNBREAKING, elite ? 3 : 2);
            if (elite && random.nextBoolean()) gear.addUnsafeEnchantment(Enchantment.FIRE_ASPECT, 1);
        } else if (chosen == Material.BOW) {
            gear.addUnsafeEnchantment(Enchantment.POWER, elite ? 4 : 2 + random.nextInt(2));
            gear.addUnsafeEnchantment(Enchantment.UNBREAKING, 2);
            if (elite) gear.addUnsafeEnchantment(Enchantment.FLAME, 1);
        } else if (chosen == Material.CROSSBOW) {
            gear.addUnsafeEnchantment(Enchantment.QUICK_CHARGE, 2);
            gear.addUnsafeEnchantment(Enchantment.PIERCING, 3);
        } else if (chosen == Material.SHIELD) {
            gear.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
        } else {
            gear.addUnsafeEnchantment(Enchantment.PROTECTION, elite ? 4 : 2 + random.nextInt(2));
            gear.addUnsafeEnchantment(Enchantment.UNBREAKING, elite ? 3 : 2);
        }
        return gear;
    }

    private void registerLootChest(Block chestBlock, LootCrateTier tier) {
        Location loc = chestBlock.getLocation();
        String key = locationKey(loc);
        LootChestState state = new LootChestState(tier, false, 0L);
        lootChests.put(key, state);
        lootChestLocations.put(loc, state);

        if (chestBlock.getState() instanceof Container container) {
            PersistentDataContainer pdc = container.getPersistentDataContainer();
            pdc.set(lootTierKey, PersistentDataType.STRING, tier.name());
            pdc.set(lootNextRefillKey, PersistentDataType.LONG, 0L);
            container.update();
        }
    }

    // ==================== DISCOVERY, TELEPORT & QUERIES ====================

    public void checkStructureDiscovery(Player player, Location to) {
        if (player == null || to == null || to.getWorld() == null || hudService == null) return;
        String worldKey = to.getWorld().getName().toLowerCase(Locale.ROOT);
        Map<Long, StructureType> worldMap = structureTypesByChunk.get(worldKey);
        if (worldMap == null || worldMap.isEmpty()) return;

        int cx = Math.floorDiv(to.getBlockX(), 16);
        int cz = Math.floorDiv(to.getBlockZ(), 16);
        StructureType type = worldMap.get(TerritoryIndex.chunkKey(cx, cz));
        if (type == null) return;

        String entryId = worldKey + ":" + cx + ":" + cz;
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        String existing = pdc.getOrDefault(discoveredStructuresKey, PersistentDataType.STRING, "");
        if (!existing.isEmpty()) {
            for (String token : existing.split(",")) {
                if (token.equals(entryId)) return;
            }
        }
        String updated = existing.isEmpty() ? entryId : existing + "," + entryId;
        pdc.set(discoveredStructuresKey, PersistentDataType.STRING, updated);
        hudService.onStructureDiscovered(player, type.getDisplayName());
    }

    private StructureInstance findStructureById(long id) {
        synchronized (structureInstances) {
            for (StructureInstance inst : structureInstances) {
                if (inst.id() == id) return inst;
            }
        }
        return null;
    }

    public Location getStructureTeleportLocationById(long id) {
        synchronized (structureInstances) {
            for (StructureInstance inst : structureInstances) {
                if (inst.id() == id) {
                    World w = Bukkit.getWorld(inst.world());
                    if (w == null) return null;
                    int y = Math.max(inst.y() + 2, w.getHighestBlockYAt(inst.x(), inst.z()) + 2);
                    return new Location(w, inst.x() + 0.5, y, inst.z() + 0.5);
                }
            }
        }
        return null;
    }

    public Location getStructureTeleportLocation(int oneBasedIndex) {
        List<SqliteClanRepository.StructureRecord> all = getGeneratedStructureRecords();
        if (oneBasedIndex < 1 || oneBasedIndex > all.size()) return null;
        SqliteClanRepository.StructureRecord rec = all.get(oneBasedIndex - 1);
        World world = Bukkit.getWorld(rec.world());
        if (world == null) return null;
        int bx = rec.chunkX() * 16 + 8;
        int bz = rec.chunkZ() * 16 + 8;
        int y = world.getHighestBlockYAt(bx, bz) + 2;
        return new Location(world, bx + 0.5, y, bz + 0.5);
    }

    public List<StructureInstance> getStructureInstances() {
        synchronized (structureInstances) {
            return new ArrayList<>(structureInstances);
        }
    }

    /**
     * Computes live loot availability and remaining refill time for a placed structure
     * without force-loading any chunks.
     */
    public StructureLootStatus getStructureLootStatus(StructureInstance inst) {
        if (inst == null) return new StructureLootStatus(false, true, 0L);
        long now = System.currentTimeMillis();
        if (inst.category() == StructureCategory.MONUMENT) {
            long nextCycle = monumentNextCycleMillis.getOrDefault(inst.id(), 0L);
            if (nextCycle <= now) {
                return new StructureLootStatus(false, true, 0L);
            }
            boolean hasUnlooted = false;
            for (Map.Entry<Location, LootChestState> e : lootChestLocations.entrySet()) {
                Location loc = e.getKey();
                if (loc.getWorld() == null) continue;
                if (!inst.contains(loc.getWorld().getName(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ(), 2)) continue;
                if (!e.getValue().looted) {
                    hasUnlooted = true;
                    break;
                }
            }
            return new StructureLootStatus(true, hasUnlooted, Math.max(0L, nextCycle - now));
        } else {
            long nextCycle = smallNextCycleMillis.getOrDefault(inst.id(), Long.MAX_VALUE);
            if (nextCycle == Long.MAX_VALUE || nextCycle <= now) {
                return new StructureLootStatus(false, true, 0L);
            }
            World w = Bukkit.getWorld(inst.world());
            boolean hasActive = hasAnyActiveBarrelLeft(w, inst.id());
            return new StructureLootStatus(true, hasActive, Math.max(0L, nextCycle - now));
        }
    }

    public Map<Location, LootChestState> getTrackedLootChests() {
        return Collections.unmodifiableMap(lootChestLocations);
    }

    public List<SqliteClanRepository.StructureRecord> getGeneratedStructureRecords() {
        synchronized (structureRecords) {
            return new ArrayList<>(structureRecords);
        }
    }

    private String locationKey(Location loc) {
        return loc.getWorld().getName() + "_" + loc.getBlockX() + "_" + loc.getBlockY() + "_" + loc.getBlockZ();
    }

    public static class LootChestState {
        public final LootCrateTier tier;
        public final boolean isAdvanced;
        public boolean looted;
        public long nextRefillTime;

        public LootChestState(LootCrateTier tier, boolean looted, long nextRefillTime) {
            this.tier = tier != null ? tier : LootCrateTier.COMMON;
            this.isAdvanced = this.tier.requiresKeycard();
            this.looted = looted;
            this.nextRefillTime = nextRefillTime;
        }
    }
}
