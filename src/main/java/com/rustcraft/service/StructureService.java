package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.LootCrateTier;
import com.rustcraft.domain.model.LootEntry;
import com.rustcraft.domain.model.LootTable;
import com.rustcraft.domain.model.StructureType;
import com.rustcraft.domain.service.StructureDistributionValidator;
import com.rustcraft.hook.WorldEditHook;
import com.rustcraft.storage.SqliteClanRepository;
import com.rustcraft.ui.BlockVisualService;
import com.rustcraft.ui.HudService;
import com.rustcraft.ui.TerritoryIndex;
import com.rustcraft.ui.WorldEffectsService;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.FaceAttachable;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.Lantern;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.data.type.Switch;
import org.bukkit.block.data.type.Wall;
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

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import java.util.random.RandomGenerator;

/**
 * Generates 10 detailed Rust-style monuments (or WorldEdit .schem overrides) with
 * a 4-tier loot crate system: COMMON (Scrap), MEDICAL, MILITARY (Keycard), and ELITE (Armored Vault).
 */
public class StructureService implements Listener {
    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final ClanService clanService;
    private final SqliteClanRepository repository;
    private final Logger logger;
    private final RandomGenerator random = RandomGenerator.getDefault();

    private final NamespacedKey lootTierKey;
    private final NamespacedKey lootNextRefillKey;
    private final NamespacedKey discoveredStructuresKey;
    private HudService hudService;
    private WorldEffectsService worldEffectsService;
    private BlockVisualService blockVisualService;
    private SpecialItemService specialItemService;
    private LocalizationService localizationService;
    private ClanProgressionService progressionService;
    private WorldEditHook worldEditHook;

    private final Map<StructureType, Double> structureChances = new EnumMap<>(StructureType.class);
    private final Map<String, List<long[]>> generatedChunksByWorld = new ConcurrentHashMap<>();
    private final Map<String, Map<Long, StructureType>> structureTypesByChunk = new ConcurrentHashMap<>();
    private final List<SqliteClanRepository.StructureRecord> structureRecords = Collections.synchronizedList(new ArrayList<>());

    private final Map<String, LootChestState> lootChests = new ConcurrentHashMap<>();
    private final Map<Location, LootChestState> lootChestLocations = new ConcurrentHashMap<>();

    private final Map<LootCrateTier, LootTable> lootTables = new EnumMap<>(LootCrateTier.class);
    private final Map<LootCrateTier, Long> respawnMillisByTier = new EnumMap<>(LootCrateTier.class);

    private int minDistanceChunks;
    private int maxPerRegion;

    public StructureService(JavaPlugin plugin, ConfigService configService, ClanService clanService, SqliteClanRepository repository) {
        this.plugin = plugin;
        this.configService = configService;
        this.clanService = clanService;
        this.repository = repository;
        this.logger = plugin.getLogger();
        this.lootTierKey = new NamespacedKey(plugin, "rc_loot_tier");
        this.lootNextRefillKey = new NamespacedKey(plugin, "rc_loot_next_refill");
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
    public void setSpecialItemService(SpecialItemService specialItemService) { this.specialItemService = specialItemService; }
    public void setLocalizationService(LocalizationService localizationService) { this.localizationService = localizationService; }
    public void setProgressionService(ClanProgressionService progressionService) { this.progressionService = progressionService; }
    public void setWorldEditHook(WorldEditHook worldEditHook) { this.worldEditHook = worldEditHook; }

    public Location spawnStructureAt(Location loc, StructureType type) {
        if (loc == null || loc.getWorld() == null || type == null) return null;
        World world = loc.getWorld();
        int bx = loc.getBlockX();
        int bz = loc.getBlockZ();
        int cx = Math.floorDiv(bx, 16);
        int cz = Math.floorDiv(bz, 16);
        int highestY = world.getHighestBlockYAt(bx, bz);
        if (highestY <= world.getMinHeight() + 12 || highestY > world.getMaxHeight() - 24) {
            highestY = Math.max(world.getMinHeight() + 14, loc.getBlockY());
        }

        buildStructureAt(world, bx, highestY, bz, type);

        String worldName = world.getName();
        generatedChunksByWorld.computeIfAbsent(worldName, k -> Collections.synchronizedList(new ArrayList<>()))
                .add(new long[]{cx, cz});
        structureTypesByChunk.computeIfAbsent(worldName.toLowerCase(Locale.ROOT), k -> new ConcurrentHashMap<>())
                .put(TerritoryIndex.chunkKey(cx, cz), type);
        SqliteClanRepository.StructureRecord rec = new SqliteClanRepository.StructureRecord(worldName, cx, cz, type.name());
        structureRecords.add(rec);
        if (repository != null) {
            repository.saveGeneratedStructure(worldName, cx, cz, type.name());
        }
        if (clanService != null && clanService.getDynmapHook() != null) {
            clanService.getDynmapHook().addStructureMarker(rec);
        }
        return new Location(world, bx + 0.5, highestY + 2.0, bz + 0.5);
    }

    public Location getStructureTeleportLocation(int oneBasedIndex) {
        List<SqliteClanRepository.StructureRecord> all = getGeneratedStructureRecords();
        if (oneBasedIndex < 1 || oneBasedIndex > all.size()) return null;
        SqliteClanRepository.StructureRecord rec = all.get(oneBasedIndex - 1);
        World world = org.bukkit.Bukkit.getWorld(rec.world());
        if (world == null) return null;
        int bx = rec.chunkX() * 16 + 8;
        int bz = rec.chunkZ() * 16 + 8;
        int y = world.getHighestBlockYAt(bx, bz) + 2;
        return new Location(world, bx + 0.5, y, bz + 0.5);
    }

    private void initialize() {
        if (repository != null) {
            List<SqliteClanRepository.StructureRecord> loaded = repository.loadGeneratedStructureRecords().join();
            if (loaded != null) {
                for (SqliteClanRepository.StructureRecord rec : loaded) {
                    generatedChunksByWorld.computeIfAbsent(rec.world(), k -> Collections.synchronizedList(new ArrayList<>()))
                            .add(new long[]{rec.chunkX(), rec.chunkZ()});
                    StructureType type = parseStructureType(rec.type());
                    structureTypesByChunk.computeIfAbsent(rec.world().toLowerCase(Locale.ROOT), k -> new ConcurrentHashMap<>())
                            .put(TerritoryIndex.chunkKey(rec.chunkX(), rec.chunkZ()), type);
                    structureRecords.add(rec);
                }
            }
        }
    }

    private StructureType parseStructureType(String name) {
        if (name == null) return StructureType.ABANDONED_CAMP;
        try {
            return StructureType.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return StructureType.ABANDONED_CAMP;
        }
    }

    public void reload() {
        structureChances.clear();
        for (StructureType type : StructureType.values()) {
            double c = plugin.getConfig().getDouble("structures.chances." + type.name().toLowerCase(Locale.ROOT), type.getDefaultChance());
            structureChances.put(type, Math.max(0.0, Math.min(1.0, c)));
        }

        List<String> warnings = StructureDistributionValidator.validateProbabilities(structureChances);
        for (String w : warnings) {
            logger.warning("[Structures Config Warning] " + w);
        }

        this.minDistanceChunks = Math.max(1, plugin.getConfig().getInt("structures.min-distance-chunks", 16));
        this.maxPerRegion = Math.max(1, plugin.getConfig().getInt("structures.max-structures-per-region", 10));

        respawnMillisByTier.put(LootCrateTier.COMMON,
                Math.max(10L, plugin.getConfig().getLong("structures.common-chest-respawn-seconds", 300L)) * 1000L);
        respawnMillisByTier.put(LootCrateTier.MEDICAL,
                Math.max(10L, plugin.getConfig().getLong("structures.medical-chest-respawn-seconds", 420L)) * 1000L);
        respawnMillisByTier.put(LootCrateTier.MILITARY,
                Math.max(10L, plugin.getConfig().getLong("structures.advanced-chest-respawn-seconds", 900L)) * 1000L);
        respawnMillisByTier.put(LootCrateTier.ELITE,
                Math.max(10L, plugin.getConfig().getLong("structures.elite-chest-respawn-seconds", 1500L)) * 1000L);

        // 1. COMMON (Scrap / Upkeep supplies)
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

        // 2. MEDICAL (Combat healing, buffs & syringes)
        lootTables.put(LootCrateTier.MEDICAL, new LootTable("MedicalLoot", List.of(
                new LootEntry("GOLDEN_APPLE", 1, 3, 0.75),
                new LootEntry("GLISTERING_MELON_SLICE", 2, 5, 0.80),
                new LootEntry("GOLDEN_CARROT", 4, 10, 0.85),
                new LootEntry("COOKED_BEEF", 4, 8, 0.75),
                new LootEntry("HONEY_BOTTLE", 2, 4, 0.65),
                new LootEntry("AMETHYST_SHARD", 2, 5, 0.60),
                new LootEntry("BLAZE_POWDER", 1, 3, 0.45)
        ), 3, 5));

        // 3. MILITARY (Raiding, diamonds, explosives & tactical gear)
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

        // 4. ELITE (High-tier vault loot, netherite, enchanted gear & guaranteed special items)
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

    @EventHandler(priority = EventPriority.LOW)
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!event.isNewChunk()) return;

        Chunk chunk = event.getChunk();
        World world = chunk.getWorld();
        if (world.getEnvironment() != World.Environment.NORMAL) return;

        String worldName = world.getName();
        int cx = chunk.getX();
        int cz = chunk.getZ();

        List<long[]> worldStructures = generatedChunksByWorld.computeIfAbsent(worldName, k -> Collections.synchronizedList(new ArrayList<>()));

        synchronized (worldStructures) {
            if (!StructureDistributionValidator.isSeparationValid(cx, cz, worldStructures, minDistanceChunks)) return;
            if (!StructureDistributionValidator.isWithinRegionLimit(cx, cz, worldStructures, maxPerRegion)) return;

            StructureType chosen = null;
            List<Map.Entry<StructureType, Double>> entries = new ArrayList<>(structureChances.entrySet());
            Collections.shuffle(entries);
            for (Map.Entry<StructureType, Double> entry : entries) {
                if (random.nextDouble() <= entry.getValue()) {
                    chosen = entry.getKey();
                    break;
                }
            }

            if (chosen != null) {
                int blockX = cx * 16 + 8;
                int blockZ = cz * 16 + 8;

                if (clanService != null && clanService.getClanAtLocation(new Location(world, blockX, 64, blockZ)) != null) {
                    return;
                }

                StructureType finalChosen = chosen;
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!generateStructure(world, blockX, blockZ, finalChosen)) {
                        return;
                    }
                    synchronized (worldStructures) {
                        worldStructures.add(new long[]{cx, cz});
                    }
                    structureTypesByChunk.computeIfAbsent(worldName.toLowerCase(Locale.ROOT), k -> new ConcurrentHashMap<>())
                            .put(TerritoryIndex.chunkKey(cx, cz), finalChosen);
                    SqliteClanRepository.StructureRecord record = new SqliteClanRepository.StructureRecord(worldName, cx, cz, finalChosen.name());
                    structureRecords.add(record);
                    if (repository != null) {
                        repository.saveGeneratedStructure(worldName, cx, cz, finalChosen.name());
                    }
                    if (clanService != null && clanService.getDynmapHook() != null) {
                        clanService.getDynmapHook().addStructureMarker(record);
                    }
                });
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerOpenLootChest(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || event.getClickedBlock() == null) return;
        Block b = event.getClickedBlock();
        if (b.getType() != Material.CHEST && b.getType() != Material.BARREL && b.getType() != Material.TRAPPED_CHEST) return;

        long now = System.currentTimeMillis();

        if (b.getState() instanceof Container container) {
            PersistentDataContainer pdc = container.getPersistentDataContainer();
            String tierRaw = pdc.get(lootTierKey, PersistentDataType.STRING);
            if (tierRaw != null) {
                LootCrateTier tier = LootCrateTier.fromString(tierRaw);
                long nextRefill = pdc.getOrDefault(lootNextRefillKey, PersistentDataType.LONG, 0L);
                if (now >= nextRefill) {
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

                    long respawnMs = respawnMillisByTier.getOrDefault(tier, tier.getDefaultRespawnSeconds() * 1000L);
                    long nextTime = now + respawnMs;
                    pdc.set(lootNextRefillKey, PersistentDataType.LONG, nextTime);
                    container.update();
                    refillChest(b, tier);

                    LootChestState tracked = lootChests.computeIfAbsent(locationKey(b.getLocation()),
                            k -> new LootChestState(tier, true, nextTime));
                    tracked.looted = true;
                    tracked.nextRefillTime = nextTime;
                    lootChestLocations.put(b.getLocation(), tracked);

                    if (blockVisualService != null) {
                        blockVisualService.hideLootCrateVisual(b.getLocation());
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

    private void refillChest(Block block, LootCrateTier tier) {
        if (!(block.getState() instanceof Container container)) return;
        Inventory inv = container.getInventory();
        inv.clear();

        LootTable table = lootTables.getOrDefault(tier, lootTables.get(LootCrateTier.COMMON));
        Map<String, Integer> items = table.generateLoot(random);

        for (Map.Entry<String, Integer> entry : items.entrySet()) {
            Material mat = Material.matchMaterial(entry.getKey());
            if (mat != null) {
                putRandomEmptySlot(inv, new ItemStack(mat, entry.getValue()));
            }
        }

        // Tier-specific bonus drops: potions, enchanted combat gear & RustCraft+ special items
        switch (tier) {
            case COMMON -> {
                if (specialItemService != null && random.nextDouble() <= 0.35) {
                    String[] commonDrops = {"key", "lock", "hammer", "syringe"};
                    ItemStack drop = specialItemService.createByType(commonDrops[random.nextInt(commonDrops.length)], "Scrap");
                    if (drop != null) putRandomEmptySlot(inv, drop);
                }
            }
            case MEDICAL -> {
                // Guaranteed tactical healing/regen/swiftness potions
                putRandomEmptySlot(inv, createPotion(PotionType.STRONG_HEALING));
                if (random.nextBoolean()) {
                    putRandomEmptySlot(inv, createPotion(random.nextBoolean() ? PotionType.STRONG_REGENERATION : PotionType.STRONG_SWIFTNESS));
                }
                if (specialItemService != null && random.nextDouble() <= 0.70) {
                    String pick = random.nextDouble() <= 0.65 ? "syringe" : (random.nextBoolean() ? "hazmat" : "banner");
                    ItemStack drop = specialItemService.createByType(pick, "Medical");
                    if (drop != null) putRandomEmptySlot(inv, drop);
                }
            }
            case MILITARY -> {
                if (random.nextDouble() <= 0.55) {
                    putRandomEmptySlot(inv, createEnchantedCombatGear(false));
                }
                if (specialItemService != null && random.nextDouble() <= 0.65) {
                    String[] milDrops = {"c4", "syringe", "radar", "landmine", "flare", "lock", "berserk", "banner", "cleaver", "blade", "crossbow", "shield"};
                    ItemStack drop = specialItemService.createByType(milDrops[random.nextInt(milDrops.length)], "Military");
                    if (drop != null) putRandomEmptySlot(inv, drop);
                }
            }
            case ELITE -> {
                // Guaranteed enchanted diamond gear + 1-2 high-tier special items!
                putRandomEmptySlot(inv, createEnchantedCombatGear(true));
                if (specialItemService != null) {
                    String[] eliteDrops = {"c4", "flare", "berserk", "core", "radar", "banner", "landmine", "flamethrower", "crossbow", "hazmat", "cleaver"};
                    int count = random.nextDouble() <= 0.45 ? 2 : 1;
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

    private boolean generateStructure(World world, int x, int z, StructureType type) {
        int highestY = world.getHighestBlockYAt(x, z);
        if (highestY <= world.getMinHeight() + 12 || highestY > world.getMaxHeight() - 24) return false;
        Block surface = world.getBlockAt(x, highestY, z);
        if (surface.isLiquid()) return false;
        buildStructureAt(world, x, highestY, z, type);
        return true;
    }

    private void buildStructureAt(World world, int x, int y, int z, StructureType type) {
        if (worldEditHook != null && worldEditHook.isAvailable()) {
            WorldEditHook.PasteBounds bounds = worldEditHook.tryPasteStructure(type.name(), world, x, y, z);
            if (bounds != null) {
                LootCrateTier defaultTier = switch (type) {
                    case BUNKER, CRASHED_HELI, RADAR_DOME, MISSILE_SILO -> LootCrateTier.ELITE;
                    case WATCHTOWER, SUPPLY_DEPOT, CONVOY_WRECK -> LootCrateTier.MILITARY;
                    case GAS_STATION, RADTOWN_OUTPOST -> LootCrateTier.MEDICAL;
                    case ABANDONED_CAMP -> LootCrateTier.COMMON;
                };
                for (int bx = bounds.minX(); bx <= bounds.maxX(); bx++) {
                    for (int by = bounds.minY(); by <= bounds.maxY(); by++) {
                        for (int bz = bounds.minZ(); bz <= bounds.maxZ(); bz++) {
                            Block b = world.getBlockAt(bx, by, bz);
                            Material m = b.getType();
                            if (m == Material.CHEST || m == Material.TRAPPED_CHEST || m == Material.BARREL) {
                                registerLootChest(b, defaultTier);
                            }
                        }
                    }
                }
                return;
            }
        }
        switch (type) {
            case WATCHTOWER -> {
                buildWatchtower(world, x, y, z);
                connectFenceLikeBlocks(world, x - 4, y, z - 4, x + 4, y + 15, z + 4);
            }
            case BUNKER -> {
                buildBunker(world, x, y, z);
                connectFenceLikeBlocks(world, x - 5, Math.max(world.getMinHeight() + 1, y - 9), z - 5, x + 5, y + 5, z + 5);
            }
            case ABANDONED_CAMP -> {
                buildAbandonedCamp(world, x, y, z);
                connectFenceLikeBlocks(world, x - 6, y, z - 6, x + 6, y + 6, z + 6);
            }
            case RADTOWN_OUTPOST -> {
                buildRadtownOutpost(world, x, y, z);
                connectFenceLikeBlocks(world, x - 6, y, z - 6, x + 6, y + 8, z + 6);
            }
            case SUPPLY_DEPOT -> {
                buildSupplyDepot(world, x, y, z);
                connectFenceLikeBlocks(world, x - 7, y, z - 6, x + 7, y + 9, z + 6);
            }
            case CRASHED_HELI -> {
                buildCrashedHeli(world, x, y, z);
                connectFenceLikeBlocks(world, x - 7, y, z - 6, x + 7, y + 8, z + 6);
            }
            case GAS_STATION -> {
                buildGasStation(world, x, y, z);
                connectFenceLikeBlocks(world, x - 7, y, z - 6, x + 7, y + 9, z + 6);
            }
            case RADAR_DOME -> {
                buildRadarDome(world, x, y, z);
                connectFenceLikeBlocks(world, x - 7, y, z - 7, x + 7, y + 16, z + 7);
            }
            case MISSILE_SILO -> {
                buildMissileSilo(world, x, y, z);
                connectFenceLikeBlocks(world, x - 7, Math.max(world.getMinHeight() + 1, y - 13), z - 7, x + 8, y + 7, z + 7);
            }
            case CONVOY_WRECK -> {
                buildConvoyWreck(world, x, y, z);
                connectFenceLikeBlocks(world, x - 8, y, z - 5, x + 8, y + 7, z + 5);
            }
        }
    }

    private static final BlockFace[] CARDINALS = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};

    /**
     * Explicitly computes and sets MultipleFacing / Wall cardinal connection states on every
     * iron bar, fence, glass pane, and cobblestone wall AFTER the monument is placed.
     * (Calling setType(sameMaterial, true) is a no-op in Paper, so setting BlockData directly guarantees connections.)
     */
    private void connectFenceLikeBlocks(World w, int x0, int y0, int z0, int x1, int y1, int z1) {
        int minY = Math.max(w.getMinHeight(), y0);
        int maxY = Math.min(w.getMaxHeight() - 1, y1);
        for (int bx = x0; bx <= x1; bx++) {
            for (int by = minY; by <= maxY; by++) {
                for (int bz = z0; bz <= z1; bz++) {
                    Block b = w.getBlockAt(bx, by, bz);
                    Material m = b.getType();
                    String name = m.name();
                    if (b.getBlockData() instanceof MultipleFacing mf
                            && (m == Material.IRON_BARS || m == Material.GLASS_PANE
                            || name.endsWith("_FENCE") || name.endsWith("_STAINED_GLASS_PANE"))) {
                        boolean isFence = name.endsWith("_FENCE");
                        for (BlockFace face : CARDINALS) {
                            if (!mf.getAllowedFaces().contains(face)) continue;
                            Material nb = b.getRelative(face).getType();
                            boolean connect = isFence
                                    ? (nb.isOccluding() || nb.name().endsWith("_FENCE") || nb.name().endsWith("_FENCE_GATE"))
                                    : (nb.isOccluding() || nb == Material.IRON_BARS || nb == Material.GLASS_PANE
                                       || nb.name().endsWith("_STAINED_GLASS_PANE") || nb.name().endsWith("_WALL"));
                            mf.setFace(face, connect);
                        }
                        b.setBlockData(mf, false);
                    } else if (b.getBlockData() instanceof Wall wall) {
                        int connected = 0;
                        boolean ns = false, ew = false;
                        for (BlockFace face : CARDINALS) {
                            Material nb = b.getRelative(face).getType();
                            boolean connect = nb.isOccluding() || nb.name().endsWith("_WALL")
                                    || nb.name().endsWith("_FENCE_GATE") || nb == Material.IRON_BARS;
                            wall.setHeight(face, connect ? Wall.Height.LOW : Wall.Height.NONE);
                            if (connect) {
                                connected++;
                                if (face == BlockFace.NORTH || face == BlockFace.SOUTH) ns = true;
                                else ew = true;
                            }
                        }
                        boolean straightLine = connected == 2 && (ns ^ ew);
                        wall.setUp(!straightLine || !b.getRelative(BlockFace.UP).getType().isAir());
                        b.setBlockData(wall, false);
                    }
                }
            }
        }
    }

    private void placeIronDoorWithButtons(World w, int x, int y, int z, BlockFace facing, int frameOffsetX, int frameOffsetZ, BlockFace outFace, BlockFace inFace) {
        Block bottom = w.getBlockAt(x, y, z);
        Block top = w.getBlockAt(x, y + 1, z);
        bottom.setType(Material.IRON_DOOR, false);
        top.setType(Material.IRON_DOOR, false);
        if (bottom.getBlockData() instanceof Door bd) {
            bd.setFacing(facing);
            bd.setHalf(Bisected.Half.BOTTOM);
            bottom.setBlockData(bd, false);
        }
        if (top.getBlockData() instanceof Door td) {
            td.setFacing(facing);
            td.setHalf(Bisected.Half.TOP);
            top.setBlockData(td, false);
        }
        // Place stone buttons on the solid wall frame block adjacent to the door (outside & inside)
        int fx = x + frameOffsetX;
        int fz = z + frameOffsetZ;
        placeWallButton(w, fx + outFace.getModX(), y + 1, fz + outFace.getModZ(), outFace);
        placeWallButton(w, fx + inFace.getModX(), y + 1, fz + inFace.getModZ(), inFace);
    }

    private void placeWallButton(World w, int x, int y, int z, BlockFace attachedFace) {
        Block b = w.getBlockAt(x, y, z);
        if (!b.getType().isAir()) return;
        b.setType(Material.STONE_BUTTON, false);
        if (b.getBlockData() instanceof Switch sw) {
            sw.setAttachedFace(FaceAttachable.AttachedFace.WALL);
            sw.setFacing(attachedFace);
            b.setBlockData(sw, false);
        }
    }

    // ==================== ARCHITECTURAL HELPERS ====================

    /** Fills downward up to 8 blocks beneath a structure pad so monuments never float on hills. */
    private void fillFoundation(World w, int x0, int z0, int x1, int z1, int floorY, Material baseMat) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                w.getBlockAt(x, floorY, z).setType(baseMat, false);
                for (int dy = 1; dy <= 8; dy++) {
                    Block below = w.getBlockAt(x, floorY - dy, z);
                    if (below.getType().isSolid() && !below.getType().name().endsWith("_LEAVES")) break;
                    below.setType(dy <= 2 ? baseMat : Material.COBBLESTONE, false);
                }
            }
        }
    }

    private void clearBox(World w, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    w.getBlockAt(x, y, z).setType(Material.AIR, false);
                }
            }
        }
    }

    private void setLadder(World w, int x, int y, int z, BlockFace facing) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(Material.LADDER, false);
        if (b.getBlockData() instanceof Directional dir) {
            dir.setFacing(facing);
            b.setBlockData(dir, false);
        }
    }

    private void setStairs(World w, int x, int y, int z, Material mat, BlockFace facing, boolean upsideDown) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(mat, false);
        if (b.getBlockData() instanceof Stairs st) {
            st.setFacing(facing);
            st.setHalf(upsideDown ? Bisected.Half.TOP : Bisected.Half.BOTTOM);
            b.setBlockData(st, false);
        }
    }

    private void setSlab(World w, int x, int y, int z, Material mat, Slab.Type type) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(mat, false);
        if (b.getBlockData() instanceof Slab slab) {
            slab.setType(type);
            b.setBlockData(slab, false);
        }
    }

    private void setLantern(World w, int x, int y, int z, boolean hanging) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(Material.LANTERN, false);
        if (b.getBlockData() instanceof Lantern l) {
            l.setHanging(hanging);
            b.setBlockData(l, false);
        }
    }

    private void placeCrate(World w, int x, int y, int z, LootCrateTier tier) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(Material.BARREL, false);
        registerLootChest(b, tier);
    }

    private Material weatheredStone() {
        double r = random.nextDouble();
        if (r < 0.25) return Material.CRACKED_STONE_BRICKS;
        if (r < 0.45) return Material.MOSSY_STONE_BRICKS;
        return Material.STONE_BRICKS;
    }

    // ==================== 1. WATCHTOWER (Detailed Military Guard Tower) ====================
    private void buildWatchtower(World w, int x, int y, int z) {
        fillFoundation(w, x - 3, z - 3, x + 3, z + 3, y, Material.STONE_BRICKS);
        clearBox(w, x - 3, y + 1, z - 3, x + 3, y + 14, z + 3);

        // Perimeter sandbag wall + barbed wire (iron bars) with south entrance
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                boolean edge = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                if (!edge) continue;
                if (dz == 3 && Math.abs(dx) <= 1) continue; // entry gap
                w.getBlockAt(x + dx, y + 1, z + dz).setType(weatheredStone(), false);
                if ((dx + dz) % 2 == 0) {
                    w.getBlockAt(x + dx, y + 2, z + dz).setType(Material.IRON_BARS, false);
                }
            }
        }
        w.getBlockAt(x - 3, y + 2, z + 3).setType(Material.COBWEB, false);
        w.getBlockAt(x + 3, y + 2, z - 3).setType(Material.COBWEB, false);

        // 4 Reinforced corner pillars + ladder shaft up to Y+10
        for (int dy = 1; dy <= 11; dy++) {
            Material pillar = (dy <= 3) ? Material.STONE_BRICKS : Material.SPRUCE_LOG;
            w.getBlockAt(x - 2, y + dy, z - 2).setType(pillar, false);
            w.getBlockAt(x + 2, y + dy, z - 2).setType(pillar, false);
            w.getBlockAt(x - 2, y + dy, z + 2).setType(pillar, false);
            w.getBlockAt(x + 2, y + dy, z + 2).setType(pillar, false);
            // Cross bracing at mid-height
            if (dy == 5) {
                for (int d = -1; d <= 1; d++) {
                    w.getBlockAt(x + d, y + dy, z - 2).setType(Material.SPRUCE_PLANKS, false);
                    w.getBlockAt(x + d, y + dy, z + 2).setType(Material.SPRUCE_PLANKS, false);
                    w.getBlockAt(x - 2, y + dy, z + d).setType(Material.SPRUCE_PLANKS, false);
                    w.getBlockAt(x + 2, y + dy, z + d).setType(Material.SPRUCE_PLANKS, false);
                }
            }
            if (dy <= 10) {
                w.getBlockAt(x, y + dy, z - 1).setType(Material.DEEPSLATE_BRICKS, false);
                setLadder(w, x, y + dy, z, BlockFace.SOUTH);
            }
        }

        // Mid lookout deck (Y+5) with COMMON crate & camp lantern
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && (dz == 0 || dz == -1)) continue;
                w.getBlockAt(x + dx, y + 5, z + dz).setType(Material.SPRUCE_PLANKS, false);
            }
        }
        placeCrate(w, x - 1, y + 6, z + 1, LootCrateTier.COMMON);
        setLantern(w, x + 1, y + 6, z + 1, false);

        // Top sniper deck (Y+10) with battlements & cantilevered roof (Y+13)
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 && dz == 0) continue;
                w.getBlockAt(x + dx, y + 10, z + dz).setType(Material.SPRUCE_PLANKS, false);
                boolean border = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                if (border) {
                    w.getBlockAt(x + dx, y + 11, z + dz).setType(
                            (Math.abs(dx) == 2 && Math.abs(dz) == 2) ? Material.SPRUCE_LOG : Material.SPRUCE_FENCE, false);
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                        w.getBlockAt(x + dx, y + 12, z + dz).setType(Material.SPRUCE_FENCE, false);
                    }
                }
                setSlab(w, x + dx, y + 13, z + dz, Material.DARK_OAK_SLAB, Slab.Type.BOTTOM);
            }
        }
        // Roof antenna & top military crate
        w.getBlockAt(x, y + 13, z).setType(Material.DARK_OAK_PLANKS, false);
        w.getBlockAt(x + 2, y + 14, z - 2).setType(Material.LIGHTNING_ROD, false);
        setLantern(w, x - 1, y + 12, z - 1, true);
        placeCrate(w, x + 1, y + 11, z + 1, LootCrateTier.MILITARY);
    }

    // ==================== 2. BUNKER (2-Room Underground Vault with Elite Crate) ====================
    private void buildBunker(World w, int x, int y, int z) {
        // Surface concrete pillbox entry with hazard stripes & exterior scrap crate
        fillFoundation(w, x - 3, z - 3, x + 3, z + 3, y, Material.POLISHED_ANDESITE);
        clearBox(w, x - 3, y + 1, z - 3, x + 3, y + 4, z + 3);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean border = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                if (border) {
                    w.getBlockAt(x + dx, y + 1, z + dz).setType((dx + dz) % 2 == 0 ? Material.YELLOW_CONCRETE : Material.BLACK_CONCRETE, false);
                    if (!(dz == 2 && dx == 0)) {
                        w.getBlockAt(x + dx, y + 2, z + dz).setType(Material.DEEPSLATE_BRICKS, false);
                    }
                }
                setSlab(w, x + dx, y + 3, z + dz, Material.STONE_BRICK_SLAB, Slab.Type.BOTTOM);
            }
        }
        w.getBlockAt(x - 2, y + 3, z - 2).setType(Material.REDSTONE_TORCH, false);
        placeCrate(w, x + 3, y + 1, z - 2, LootCrateTier.COMMON);

        // Underground 2-room vault (9x5x9)
        int by = Math.max(w.getMinHeight() + 8, y - 7);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = 0; dy <= 4; dy++) {
                for (int dz = -4; dz <= 4; dz++) {
                    boolean shell = Math.abs(dx) == 4 || Math.abs(dz) == 4 || dy == 0 || dy == 4;
                    if (shell) {
                        Material mat = (dy == 0) ? Material.POLISHED_DEEPSLATE : Material.DEEPSLATE_TILES;
                        w.getBlockAt(x + dx, by + dy, z + dz).setType(mat, false);
                    } else {
                        w.getBlockAt(x + dx, by + dy, z + dz).setType(Material.AIR, false);
                    }
                }
            }
        }

        // Partition wall separating Antechamber (south) & Vault (north)
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = 1; dy <= 3; dy++) {
                if (dx == 0 && dy <= 2) continue; // doorway into vault
                w.getBlockAt(x + dx, by + dy, z - 1).setType(dy == 2 ? Material.IRON_BARS : Material.DEEPSLATE_BRICKS, false);
            }
        }
        // Lighting & industrial interior props
        w.getBlockAt(x - 2, by + 4, z + 2).setType(Material.SEA_LANTERN, false);
        w.getBlockAt(x + 2, by + 4, z - 3).setType(Material.SEA_LANTERN, false);
        w.getBlockAt(x - 3, by + 1, z + 3).setType(Material.BLAST_FURNACE, false);
        w.getBlockAt(x - 2, by + 1, z + 3).setType(Material.SMITHING_TABLE, false);
        w.getBlockAt(x - 3, by + 1, z + 1).setType(Material.ANVIL, false);
        w.getBlockAt(x + 3, by + 1, z - 3).setType(Material.OXIDIZED_COPPER, false);
        w.getBlockAt(x + 3, by + 2, z - 3).setType(Material.LIGHTNING_ROD, false);

        // Ladder shaft connecting surface to antechamber
        for (int dy = by + 1; dy <= y; dy++) {
            w.getBlockAt(x, dy, z + 1).setType(Material.DEEPSLATE_BRICKS, false);
            setLadder(w, x, dy, z + 2, BlockFace.SOUTH);
        }
        w.getBlockAt(x, y + 1, z + 2).setType(Material.IRON_TRAPDOOR, false);

        // Tiered loot inside bunker: MEDICAL in antechamber, MILITARY + ELITE in vault!
        placeCrate(w, x + 3, by + 1, z + 2, LootCrateTier.MEDICAL);
        placeCrate(w, x - 3, by + 1, z - 3, LootCrateTier.MILITARY);
        placeCrate(w, x, by + 1, z - 3, LootCrateTier.ELITE);
    }

    // ==================== 3. ABANDONED CAMP (Detailed Survivor Outpost) ====================
    private void buildAbandonedCamp(World w, int x, int y, int z) {
        fillFoundation(w, x - 5, z - 5, x + 5, z + 5, y, Material.COARSE_DIRT);
        clearBox(w, x - 5, y + 1, z - 5, x + 5, y + 5, z + 5);

        // Weathered camp ground texture
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (dx * dx + dz * dz <= 24) {
                    Material ground = random.nextDouble() < 0.35 ? Material.GRAVEL
                            : (random.nextDouble() < 0.5 ? Material.PODZOL : Material.COARSE_DIRT);
                    w.getBlockAt(x + dx, y, z + dz).setType(ground, false);
                }
            }
        }

        // Central campfire + log seats + cooking cauldron
        w.getBlockAt(x, y + 1, z).setType(Material.CAMPFIRE, false);
        w.getBlockAt(x - 2, y + 1, z).setType(Material.SPRUCE_LOG, false);
        w.getBlockAt(x + 2, y + 1, z).setType(Material.SPRUCE_LOG, false);
        w.getBlockAt(x, y + 1, z + 2).setType(Material.CAULDRON, false);
        w.getBlockAt(x + 1, y + 1, z + 2).setType(Material.CRAFTING_TABLE, false);

        // Tent 1 (Red/White survivor tent, west side — open front at z = -1)
        for (int dz = -4; dz <= -1; dz++) {
            w.getBlockAt(x - 4, y + 1, z + dz).setType(Material.WHITE_WOOL, false);
            w.getBlockAt(x - 4, y + 2, z + dz).setType(Material.RED_WOOL, false);
            w.getBlockAt(x - 3, y + 3, z + dz).setType(Material.RED_WOOL, false);
            w.getBlockAt(x - 2, y + 2, z + dz).setType(Material.WHITE_WOOL, false);
            w.getBlockAt(x - 2, y + 1, z + dz).setType(Material.WHITE_WOOL, false);
        }
        // Back wall closed at z = -4, front z = -1 completely open to walk inside
        w.getBlockAt(x - 3, y + 1, z - 4).setType(Material.RED_WOOL, false);
        w.getBlockAt(x - 3, y + 2, z - 4).setType(Material.WHITE_WOOL, false);
        placeCrate(w, x - 3, y + 1, z - 3, LootCrateTier.COMMON);
        setLantern(w, x - 3, y + 2, z - 1, true);

        // Tent 2 (White/Red medic tent, east side — spacious walk-in tent open toward the campfire!)
        for (int dz = -4; dz <= -1; dz++) {
            w.getBlockAt(x + 2, y + 1, z + dz).setType(Material.WHITE_WOOL, false);
            w.getBlockAt(x + 2, y + 2, z + dz).setType(Material.WHITE_WOOL, false);
            w.getBlockAt(x + 3, y + 3, z + dz).setType(dz == -2 || dz == -3 ? Material.RED_WOOL : Material.WHITE_WOOL, false);
            w.getBlockAt(x + 4, y + 2, z + dz).setType(Material.WHITE_WOOL, false);
            w.getBlockAt(x + 4, y + 1, z + dz).setType(Material.WHITE_WOOL, false);
        }
        w.getBlockAt(x + 3, y + 1, z - 4).setType(Material.WHITE_WOOL, false);
        w.getBlockAt(x + 3, y + 2, z - 4).setType(Material.RED_WOOL, false);
        // Clear interior & place visible MEDICAL crate right inside!
        w.getBlockAt(x + 3, y + 1, z - 2).setType(Material.AIR, false);
        w.getBlockAt(x + 3, y + 2, z - 2).setType(Material.AIR, false);
        placeCrate(w, x + 3, y + 1, z - 3, LootCrateTier.MEDICAL);
        setLantern(w, x + 3, y + 2, z - 1, true);

        // Supply cart / hay & corner wooden palisade
        w.getBlockAt(x + 3, y + 1, z + 3).setType(Material.HAY_BLOCK, false);
        w.getBlockAt(x + 4, y + 1, z + 3).setType(Material.HAY_BLOCK, false);
        w.getBlockAt(x + 3, y + 2, z + 3).setType(Material.BARREL, false);
        for (int d = -4; d <= -1; d++) {
            w.getBlockAt(x + d, y + 1, z + 4).setType(Material.SPRUCE_FENCE, false);
            w.getBlockAt(x + d, y + 2, z + 4).setType(Material.SPRUCE_FENCE, false);
        }
    }

    // ==================== 4. RADTOWN OUTPOST (Fenced Decontamination & Lab Compound) ====================
    private void buildRadtownOutpost(World w, int x, int y, int z) {
        fillFoundation(w, x - 5, z - 5, x + 5, z + 5, y, Material.MOSSY_COBBLESTONE);
        clearBox(w, x - 5, y + 1, z - 5, x + 5, y + 7, z + 5);

        // Perimeter chain-link fence (iron bars) + concrete corner posts + hazard gate
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                boolean edge = Math.abs(dx) == 5 || Math.abs(dz) == 5;
                if (!edge) continue;
                if (dz == 5 && Math.abs(dx) <= 1) {
                    w.getBlockAt(x + dx, y, z + dz).setType(dx == 0 ? Material.BLACK_CONCRETE : Material.YELLOW_CONCRETE, false);
                    continue;
                }
                boolean corner = Math.abs(dx) == 5 && Math.abs(dz) == 5;
                for (int dy = 1; dy <= 3; dy++) {
                    w.getBlockAt(x + dx, y + dy, z + dz).setType(corner ? Material.STONE_BRICKS : Material.IRON_BARS, false);
                }
            }
        }

        // Lab / Generator shack (north-west inside compound)
        for (int dx = -3; dx <= 2; dx++) {
            for (int dz = -3; dz <= 1; dz++) {
                boolean wall = dx == -3 || dx == 2 || dz == -3 || dz == 1;
                if (wall) {
                    for (int dy = 1; dy <= 4; dy++) {
                        if (dz == 1 && dx == 0 && dy <= 2) continue; // doorway
                        Material m = (dy == 2 && (dx == -1 || dx == 1) && dz == 1) ? Material.TINTED_GLASS : weatheredStone();
                        w.getBlockAt(x + dx, y + dy, z + dz).setType(m, false);
                    }
                }
                setSlab(w, x + dx, y + 5, z + dz, Material.SMOOTH_STONE_SLAB, Slab.Type.BOTTOM);
            }
        }
        // Roof exhaust vents & pipes
        w.getBlockAt(x - 2, y + 6, z - 2).setType(Material.OXIDIZED_COPPER, false);
        w.getBlockAt(x + 1, y + 6, z - 2).setType(Material.LIGHTNING_ROD, false);

        // Interior lab & radiation barrels outside
        w.getBlockAt(x - 2, y + 1, z - 2).setType(Material.BREWING_STAND, false);
        w.getBlockAt(x - 1, y + 1, z - 2).setType(Material.CAULDRON, false);
        setLantern(w, x, y + 4, z - 1, true);

        // Exterior radioactive sludge vats
        w.getBlockAt(x + 3, y + 1, z - 2).setType(Material.COPPER_BLOCK, false);
        w.getBlockAt(x + 3, y + 1, z - 1).setType(Material.SLIME_BLOCK, false);
        w.getBlockAt(x + 3, y + 2, z - 2).setType(Material.CAULDRON, false);

        placeCrate(w, x + 3, y + 1, z + 3, LootCrateTier.COMMON);
        placeCrate(w, x - 2, y + 1, z, LootCrateTier.MEDICAL);
        placeCrate(w, x + 1, y + 1, z - 2, LootCrateTier.MILITARY);
    }

    // ==================== 5. SUPPLY DEPOT (Industrial Cargo Warehouse) ====================
    private void buildSupplyDepot(World w, int x, int y, int z) {
        fillFoundation(w, x - 6, z - 5, x + 6, z + 5, y, Material.STONE_BRICKS);
        clearBox(w, x - 6, y + 1, z - 5, x + 6, y + 8, z + 5);

        // Loading dock ramp (south)
        for (int dx = -2; dx <= 2; dx++) {
            setStairs(w, x + dx, y, z + 5, Material.STONE_BRICK_STAIRS, BlockFace.NORTH, false);
        }

        // Warehouse walls (corrugated deepslate + pillars + wide cargo bay door)
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                boolean wall = Math.abs(dx) == 5 || Math.abs(dz) == 4;
                if (!wall) continue;
                boolean door = dz == 4 && Math.abs(dx) <= 2;
                for (int dy = 1; dy <= 5; dy++) {
                    if (door && dy <= 3) continue;
                    boolean pillar = (Math.abs(dx) == 5 && Math.abs(dz) == 4) || dx == 0;
                    Material mat = pillar ? Material.DEEPSLATE_BRICKS
                            : (dy == 3 && Math.abs(dx) == 5 && Math.abs(dz) <= 2 ? Material.IRON_BARS : Material.POLISHED_ANDESITE);
                    w.getBlockAt(x + dx, y + dy, z + dz).setType(mat, false);
                }
            }
        }

        // Gabled roof with skylight strip
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                int roofY = y + 6 + (Math.abs(dz) <= 2 ? 1 : 0);
                Material roofMat = (Math.abs(dz) == 0 && Math.abs(dx) <= 3) ? Material.TINTED_GLASS : Material.DEEPSLATE_TILE_SLAB;
                if (roofMat == Material.TINTED_GLASS) {
                    w.getBlockAt(x + dx, roofY, z + dz).setType(Material.TINTED_GLASS, false);
                } else {
                    setSlab(w, x + dx, roofY, z + dz, roofMat, Slab.Type.BOTTOM);
                }
            }
        }

        // Hanging iron bars + lanterns + cargo pallets + foreman desk
        for (int dx : new int[]{-3, 0, 3}) {
            w.getBlockAt(x + dx, y + 6, z).setType(Material.IRON_BARS, false);
            setLantern(w, x + dx, y + 5, z, true);
        }
        // Cargo pallets
        w.getBlockAt(x - 4, y + 1, z - 3).setType(Material.OAK_PLANKS, false);
        w.getBlockAt(x - 3, y + 1, z - 3).setType(Material.HAY_BLOCK, false);
        w.getBlockAt(x - 4, y + 2, z - 3).setType(Material.BARREL, false);
        w.getBlockAt(x + 4, y + 1, z + 2).setType(Material.WEATHERED_COPPER, false);
        w.getBlockAt(x + 4, y + 1, z + 1).setType(Material.CARTOGRAPHY_TABLE, false);

        placeCrate(w, x - 3, y + 1, z + 2, LootCrateTier.COMMON);
        placeCrate(w, x + 3, y + 1, z - 3, LootCrateTier.COMMON);
        placeCrate(w, x, y + 1, z - 3, LootCrateTier.MILITARY);
    }

    // ==================== 6. CRASHED HELI (Scorched Impact Crater + Detailed Wreckage) ====================
    private void buildCrashedHeli(World w, int x, int y, int z) {
        fillFoundation(w, x - 6, z - 5, x + 6, z + 5, y, Material.BLACKSTONE);
        clearBox(w, x - 6, y + 1, z - 5, x + 6, y + 7, z + 5);

        // Scorched crater & burning debris
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                int distSq = dx * dx + dz * dz;
                if (distSq <= 30) {
                    Material floor = random.nextDouble() < 0.14 ? Material.MAGMA_BLOCK
                            : (random.nextDouble() < 0.45 ? Material.BLACKSTONE : Material.BASALT);
                    w.getBlockAt(x + dx, y, z + dz).setType(floor, false);
                }
            }
        }
        w.getBlockAt(x - 4, y + 1, z + 2).setType(Material.CAMPFIRE, false);
        w.getBlockAt(x + 4, y + 1, z - 2).setType(Material.CAMPFIRE, false);

        // Main military fuselage (2-block walkable cabin height, wide open side cargo doors!)
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean outerZ = Math.abs(dz) == 2;
                boolean nose = dx == 3;
                boolean tailWall = dx == -3;
                if (nose && outerZ) continue; // tapered nose
                if (tailWall && outerZ) continue; // tapered rear

                // Fuselage floor at y + 1
                w.getBlockAt(x + dx, y + 1, z + dz).setType(Material.GRAY_CONCRETE, false);

                // Side walls (leave wide 3-block open cargo doors at dx = -1..1 on both sides!)
                if (nose) {
                    w.getBlockAt(x + dx, y + 2, z + dz).setType(Material.TINTED_GLASS, false);
                    w.getBlockAt(x + dx, y + 3, z + dz).setType(Material.TINTED_GLASS, false);
                } else if (tailWall) {
                    w.getBlockAt(x + dx, y + 2, z + dz).setType(Material.GREEN_TERRACOTTA, false);
                    w.getBlockAt(x + dx, y + 3, z + dz).setType(Material.GREEN_TERRACOTTA, false);
                } else if (outerZ && (dx == -2 || dx == 2)) {
                    w.getBlockAt(x + dx, y + 2, z + dz).setType(Material.GREEN_TERRACOTTA, false);
                    w.getBlockAt(x + dx, y + 3, z + dz).setType(dx == 2 ? Material.TINTED_GLASS : Material.GREEN_TERRACOTTA, false);
                }

                // Roof at y + 4
                if (!outerZ || dx != 0) {
                    w.getBlockAt(x + dx, y + 4, z + dz).setType(Material.IRON_BLOCK, false);
                }
            }
        }
        // Boarding steps on south cargo opening
        setStairs(w, x, y + 1, z + 2, Material.DEEPSLATE_BRICK_STAIRS, BlockFace.NORTH, false);

        // Broken tail boom extending west
        for (int dx = -6; dx <= -4; dx++) {
            w.getBlockAt(x + dx, y + 2, z).setType(Material.GREEN_TERRACOTTA, false);
            w.getBlockAt(x + dx, y + 3, z).setType(Material.GRAY_CONCRETE, false);
        }
        w.getBlockAt(x - 6, y + 4, z).setType(Material.IRON_BARS, false);
        w.getBlockAt(x - 6, y + 5, z).setType(Material.DARK_OAK_FENCE, false);

        // Rotor hub + snapped rotor blades on top (y + 5)
        w.getBlockAt(x, y + 5, z).setType(Material.ANVIL, false);
        for (int d = 1; d <= 3; d++) {
            w.getBlockAt(x + d, y + 5, z).setType(Material.IRON_TRAPDOOR, false);
            w.getBlockAt(x - d, y + 5, z).setType(Material.IRON_TRAPDOOR, false);
            w.getBlockAt(x, y + 5, z + d).setType(Material.IRON_TRAPDOOR, false);
            w.getBlockAt(x, y + 5, z - d).setType(Material.IRON_TRAPDOOR, false);
        }
        setLantern(w, x, y + 3, z - 1, true);

        // Clearly visible & accessible MILITARY crate in cargo bay + ELITE crate in cockpit!
        placeCrate(w, x - 2, y + 2, z, LootCrateTier.MILITARY);
        placeCrate(w, x + 2, y + 2, z, LootCrateTier.ELITE);
    }

    // ==================== 7. GAS STATION (Oxum's Gas Station — NEW!) ====================
    private void buildGasStation(World w, int x, int y, int z) {
        fillFoundation(w, x - 6, z - 5, x + 6, z + 5, y, Material.GRAY_CONCRETE);
        clearBox(w, x - 6, y + 1, z - 5, x + 6, y + 8, z + 5);

        // Forecourt parking stripes (south)
        for (int dx = -5; dx <= 5; dx += 2) {
            w.getBlockAt(x + dx, y, z + 4).setType(Material.WHITE_CONCRETE, false);
        }

        // Canopy pillars & red/white overhanging awning over 2 fuel pumps (south-west)
        for (int px : new int[]{-5, 0}) {
            for (int dy = 1; dy <= 4; dy++) {
                w.getBlockAt(x + px, y + dy, z + 3).setType(dy == 1 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE, false);
            }
        }
        for (int dx = -5; dx <= 0; dx++) {
            for (int dz = 1; dz <= 4; dz++) {
                boolean rim = dx == -5 || dx == 0 || dz == 4;
                w.getBlockAt(x + dx, y + 5, z + dz).setType(rim ? Material.RED_CONCRETE : Material.LIGHT_GRAY_CONCRETE, false);
            }
        }
        // Fuel pumps
        for (int fx : new int[]{-4, -2}) {
            w.getBlockAt(x + fx, y + 1, z + 2).setType(Material.RED_CONCRETE, false);
            w.getBlockAt(x + fx, y + 2, z + 2).setType(Material.IRON_BLOCK, false);
            setLantern(w, x + fx, y + 4, z + 2, true);
        }

        // Convenience store & garage (north side: x=-5..5, z=-4..0)
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -4; dz <= 0; dz++) {
                boolean wall = dx == -5 || dx == 5 || dz == -4 || dz == 0;
                if (wall) {
                    for (int dy = 1; dy <= 4; dy++) {
                        boolean door = dz == 0 && dx == -1 && dy <= 2;
                        boolean garage = dz == 0 && (dx == 3 || dx == 4) && dy <= 3;
                        if (door || garage) continue;
                        boolean window = dz == 0 && (dx == -3 || dx == -2 || dx == 0) && dy == 2;
                        w.getBlockAt(x + dx, y + dy, z + dz).setType(window ? Material.GLASS_PANE : Material.WHITE_TERRACOTTA, false);
                    }
                }
                w.getBlockAt(x + dx, y + 5, z + dz).setType(Material.SMOOTH_STONE, false);
            }
        }
        // Roof access ladder on east wall
        for (int dy = 1; dy <= 5; dy++) {
            setLadder(w, x + 6, y + dy, z - 2, BlockFace.EAST);
        }
        // Store interior: shelves, counter, garage workbench
        w.getBlockAt(x - 4, y + 1, z - 3).setType(Material.BOOKSHELF, false);
        w.getBlockAt(x - 3, y + 1, z - 3).setType(Material.BOOKSHELF, false);
        w.getBlockAt(x - 4, y + 1, z - 1).setType(Material.FURNACE, false);
        w.getBlockAt(x + 4, y + 1, z - 3).setType(Material.ANVIL, false);
        w.getBlockAt(x + 3, y + 1, z - 3).setType(Material.CRAFTING_TABLE, false);
        setLantern(w, x - 1, y + 4, z - 2, true);

        placeCrate(w, x - 2, y + 1, z - 3, LootCrateTier.COMMON);
        placeCrate(w, x + 2, y + 1, z - 3, LootCrateTier.COMMON);
        placeCrate(w, x - 4, y + 1, z - 2, LootCrateTier.MEDICAL);
        placeCrate(w, x, y + 6, z - 2, LootCrateTier.MILITARY); // Rooftop crate!
    }

    // ==================== 8. RADAR DOME (Rust Iconic Geodesic Dome — NEW!) ====================
    private void buildRadarDome(World w, int x, int y, int z) {
        fillFoundation(w, x - 6, z - 6, x + 6, z + 6, y, Material.POLISHED_DEEPSLATE);
        clearBox(w, x - 6, y + 1, z - 6, x + 6, y + 15, z + 6);

        // Circular concrete base + hazard perimeter ring
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist <= 6.2 && dist >= 5.2) {
                    w.getBlockAt(x + dx, y, z + dz).setType((dx + dz) % 2 == 0 ? Material.YELLOW_CONCRETE : Material.BLACK_CONCRETE, false);
                }
            }
        }

        // Geodesic lattice hemisphere (radius 5.5, height 8) with 4 cardinal entrances
        for (int dy = 1; dy <= 8; dy++) {
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    double r3d = Math.sqrt(dx * dx + (dy * 1.05) * (dy * 1.05) + dz * dz);
                    if (r3d >= 5.0 && r3d <= 6.1) {
                        // Leave doorways on N/S/E/W at ground level
                        if (dy <= 3 && (Math.abs(dx) <= 1 || Math.abs(dz) <= 1)) continue;
                        boolean rib = (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz) || dy == 4);
                        Material mat = rib ? Material.OXIDIZED_COPPER : Material.TINTED_GLASS;
                        w.getBlockAt(x + dx, y + dy, z + dz).setType(mat, false);
                    }
                }
            }
        }

        // Central concrete support core + ladder up to mid catwalk (Y+5) & summit dish (Y+9)
        for (int dy = 1; dy <= 9; dy++) {
            w.getBlockAt(x, y + dy, z).setType(Material.DEEPSLATE_BRICKS, false);
            setLadder(w, x, y + dy, z + 1, BlockFace.SOUTH);
        }

        // Mid maintenance ring at Y+5
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d >= 1.5 && d <= 3.3 && !(dx == 0 && dz == 1)) {
                    setSlab(w, x + dx, y + 5, z + dz, Material.SMOOTH_STONE_SLAB, Slab.Type.TOP);
                }
            }
        }

        // Summit platform (Y+9) + giant radar dish & glowing beacon
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 && dz == 1) continue;
                w.getBlockAt(x + dx, y + 9, z + dz).setType(Material.DEEPSLATE_TILES, false);
            }
        }
        w.getBlockAt(x, y + 10, z).setType(Material.IRON_BLOCK, false);
        w.getBlockAt(x, y + 11, z).setType(Material.LIGHTNING_ROD, false);
        w.getBlockAt(x, y + 12, z).setType(Material.LIGHTNING_ROD, false);
        w.getBlockAt(x, y + 13, z).setType(Material.REDSTONE_BLOCK, false);
        for (int d : new int[]{-1, 1}) {
            w.getBlockAt(x + d, y + 11, z).setType(Material.IRON_BARS, false);
            w.getBlockAt(x, y + 11, z + d).setType(Material.IRON_BARS, false);
        }

        placeCrate(w, x - 3, y + 1, z - 2, LootCrateTier.COMMON);
        placeCrate(w, x + 2, y + 6, z - 2, LootCrateTier.MEDICAL);
        placeCrate(w, x - 1, y + 10, z - 1, LootCrateTier.ELITE);
    }

    // ==================== 9. MISSILE SILO (Underground ICBM Silo with TNT Core + Iron Door Control Shack) ====================
    private void buildMissileSilo(World w, int x, int y, int z) {
        fillFoundation(w, x - 6, z - 6, x + 7, z + 6, y, Material.POLISHED_DEEPSLATE);
        clearBox(w, x - 6, y + 1, z - 6, x + 7, y + 6, z + 6);

        // Open blast hatch hazard rim on surface (skip east control-shack footprint dx >= 4 && |dz| <= 3!)
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (dx >= 4 && Math.abs(dz) <= 3) continue; // never block the control shack or doorway!
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d >= 3.8 && d <= 4.9) {
                    w.getBlockAt(x + dx, y + 1, z + dz).setType((dx + dz) % 2 == 0 ? Material.YELLOW_CONCRETE : Material.BLACK_CONCRETE, false);
                }
            }
        }

        // Deep cylindrical silo shaft (11 blocks deep, radius 4.5 for full 3x3 missile + walkway!)
        int bottomY = Math.max(w.getMinHeight() + 6, y - 11);
        for (int sy = bottomY; sy <= y; sy++) {
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (sy == bottomY && d <= 4.9) {
                        w.getBlockAt(x + dx, sy, z + dz).setType(d <= 1.8 ? Material.MAGMA_BLOCK : Material.OBSIDIAN, false);
                    } else if (d >= 3.8 && d <= 4.9) {
                        Material wall = (sy % 3 == 0) ? Material.IRON_BLOCK : Material.DEEPSLATE_TILES;
                        w.getBlockAt(x + dx, sy, z + dz).setType(wall, false);
                    } else if (d < 3.8) {
                        w.getBlockAt(x + dx, sy, z + dz).setType(Material.AIR, false);
                    }
                }
            }
            // Service ladder down south shaft wall
            if (sy > bottomY) {
                w.getBlockAt(x, sy, z + 4).setType(Material.DEEPSLATE_BRICKS, false);
                setLadder(w, x, sy, z + 3, BlockFace.NORTH);
            }
        }

        // 3x3 ICBM Missile standing upright inside the silo — packed with real TNT inside the warhead!
        for (int sy = bottomY + 1; sy <= y - 2; sy++) {
            boolean warheadZone = sy >= y - 5;
            Material hull = warheadZone ? Material.RED_CONCRETE : Material.WHITE_CONCRETE;
            // Inner TNT explosive core (safely resting on inert iron thruster blocks, zero accidental redstone ignition!)
            w.getBlockAt(x, sy, z).setType(sy >= bottomY + 3 ? Material.TNT : Material.IRON_BLOCK, false);
            // Cross hull around TNT core (leave small north inspection window at warhead showing TNT!)
            w.getBlockAt(x + 1, sy, z).setType(hull, false);
            w.getBlockAt(x - 1, sy, z).setType(hull, false);
            w.getBlockAt(x, sy, z + 1).setType(hull, false);
            w.getBlockAt(x, sy, z - 1).setType((warheadZone && sy == y - 4) ? Material.TINTED_GLASS : hull, false);
            // Lower iron stabilizer fins
            if (sy <= bottomY + 3) {
                w.getBlockAt(x + 2, sy, z).setType(Material.IRON_BLOCK, false);
                w.getBlockAt(x - 2, sy, z).setType(Material.IRON_BLOCK, false);
                w.getBlockAt(x, sy, z + 2).setType(Material.IRON_BLOCK, false);
                w.getBlockAt(x, sy, z - 2).setType(Material.IRON_BLOCK, false);
            }
        }
        // Tapered missile nosecone (y - 1 .. y + 1)
        w.getBlockAt(x, y - 1, z).setType(Material.TNT, false);
        w.getBlockAt(x, y, z).setType(Material.RED_CONCRETE, false);
        w.getBlockAt(x, y + 1, z).setType(Material.LIGHTNING_ROD, false);

        // Bottom vault lighting
        w.getBlockAt(x - 3, bottomY + 1, z - 1).setType(Material.SEA_LANTERN, false);
        w.getBlockAt(x + 3, bottomY + 1, z - 1).setType(Material.SEA_LANTERN, false);

        // Surface control shack cleanly offset on east side (dx = 4..7, dz = -2..2) — completely clear doorway + Iron Door!
        clearBox(w, x + 4, y + 1, z - 2, x + 7, y + 4, z + 3);
        for (int dx = 4; dx <= 7; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean wall = dx == 4 || dx == 7 || dz == -2 || dz == 2;
                if (wall) {
                    for (int dy = 1; dy <= 3; dy++) {
                        // Doorway on south wall at dx = 5, dz = 2 (y+1 & y+2)
                        if (dz == 2 && dx == 5 && dy <= 2) continue;
                        // Observation window looking down into the missile shaft (dx == 4, dy == 2)
                        Material mat = (dx == 4 && dy == 2 && Math.abs(dz) <= 1)
                                ? Material.TINTED_GLASS
                                : Material.DEEPSLATE_BRICKS;
                        w.getBlockAt(x + dx, y + dy, z + dz).setType(mat, false);
                    }
                }
                w.getBlockAt(x + dx, y + 4, z + dz).setType(Material.SMOOTH_STONE, false);
            }
        }
        // Real Iron Door + Stone Buttons on the adjacent brick frame (outside south & inside north)
        placeIronDoorWithButtons(w, x + 5, y + 1, z + 2, BlockFace.NORTH, 1, 0, BlockFace.SOUTH, BlockFace.NORTH);
        setLantern(w, x + 5, y + 3, z, true);
        w.getBlockAt(x + 6, y + 1, z - 1).setType(Material.REDSTONE_LAMP, false);

        placeCrate(w, x + 5, y + 1, z - 1, LootCrateTier.MILITARY);
        placeCrate(w, x - 3, bottomY + 1, z, LootCrateTier.ELITE);
    }

    // ==================== 10. CONVOY WRECK (Ambushed Armored Trucks — NEW!) ====================
    private void buildConvoyWreck(World w, int x, int y, int z) {
        fillFoundation(w, x - 7, z - 4, x + 7, z + 4, y, Material.GRAVEL);
        clearBox(w, x - 7, y + 1, z - 4, x + 7, y + 6, z + 4);

        // Cracked asphalt roadbed with center yellow dashed line
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                Material road = (dz == 0 && (dx % 3 != 0)) ? Material.YELLOW_CONCRETE
                        : (random.nextDouble() < 0.2 ? Material.COBBLESTONE : Material.GRAY_CONCRETE);
                w.getBlockAt(x + dx, y, z + dz).setType(road, false);
            }
        }

        // Roadblock barricade (east end)
        for (int dz = -3; dz <= 3; dz++) {
            w.getBlockAt(x + 6, y + 1, z + dz).setType(dz % 2 == 0 ? Material.COBBLESTONE_WALL : Material.OAK_FENCE, false);
        }
        w.getBlockAt(x + 6, y + 2, z - 2).setType(Material.COBWEB, false);
        w.getBlockAt(x + 6, y + 2, z + 2).setType(Material.COBWEB, false);

        // Truck 1 (Lead armored truck, damaged & smoking, x = 0..4, z = -1..1)
        buildArmoredTruck(w, x + 1, y + 1, z, true);
        w.getBlockAt(x + 4, y + 2, z).setType(Material.CAMPFIRE, false);

        // Truck 2 (Rear cargo truck, intact loot bed, x = -6..-2, z = -1..1)
        buildArmoredTruck(w, x - 5, y + 1, z, false);

        // Scattered roadside supply barrels + tiered crates
        placeCrate(w, x + 5, y + 1, z - 3, LootCrateTier.COMMON);
        placeCrate(w, x + 1, y + 2, z, LootCrateTier.MEDICAL);
        placeCrate(w, x - 5, y + 2, z, LootCrateTier.MILITARY);
    }

    private void buildArmoredTruck(World w, int startX, int y, int z, boolean burning) {
        // Wheels (blackstone)
        for (int wx : new int[]{startX, startX + 3}) {
            w.getBlockAt(wx, y, z - 1).setType(Material.BLACKSTONE, false);
            w.getBlockAt(wx, y, z + 1).setType(Material.BLACKSTONE, false);
        }
        // Chassis & cargo bed
        for (int dx = 0; dx <= 3; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                w.getBlockAt(startX + dx, y + 1, z + dz).setType(Material.GREEN_TERRACOTTA, false);
            }
        }
        // Front armored cab (at startX + 3)
        w.getBlockAt(startX + 3, y + 2, z - 1).setType(Material.TINTED_GLASS, false);
        w.getBlockAt(startX + 3, y + 2, z).setType(Material.TINTED_GLASS, false);
        w.getBlockAt(startX + 3, y + 2, z + 1).setType(Material.TINTED_GLASS, false);
        w.getBlockAt(startX + 3, y + 3, z - 1).setType(Material.GREEN_TERRACOTTA, false);
        w.getBlockAt(startX + 3, y + 3, z).setType(Material.GREEN_TERRACOTTA, false);
        w.getBlockAt(startX + 3, y + 3, z + 1).setType(Material.GREEN_TERRACOTTA, false);
        // Headlights
        w.getBlockAt(startX + 4, y + 1, z - 1).setType(Material.GLOWSTONE, false);
        w.getBlockAt(startX + 4, y + 1, z + 1).setType(Material.GLOWSTONE, false);

        // Cargo canvas canopy over rear bed (if not burning)
        if (!burning) {
            for (int dx = 0; dx <= 2; dx++) {
                w.getBlockAt(startX + dx, y + 2, z - 1).setType(Material.GREEN_WOOL, false);
                w.getBlockAt(startX + dx, y + 2, z + 1).setType(Material.GREEN_WOOL, false);
                w.getBlockAt(startX + dx, y + 3, z - 1).setType(Material.GREEN_WOOL, false);
                w.getBlockAt(startX + dx, y + 3, z).setType(Material.GREEN_WOOL, false);
                w.getBlockAt(startX + dx, y + 3, z + 1).setType(Material.GREEN_WOOL, false);
            }
        }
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
