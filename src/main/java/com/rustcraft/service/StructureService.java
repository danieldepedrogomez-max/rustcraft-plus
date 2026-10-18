package com.rustcraft.service;

import com.rustcraft.domain.model.LootEntry;
import com.rustcraft.domain.model.LootTable;
import com.rustcraft.domain.model.StructureType;
import com.rustcraft.domain.service.StructureDistributionValidator;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import java.util.random.RandomGenerator;

public class StructureService implements Listener {
    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final Logger logger;
    private final RandomGenerator random = RandomGenerator.getDefault();

    private final Map<StructureType, Double> structureChances = new EnumMap<>(StructureType.class);
    private final List<long[]> generatedStructureChunks = Collections.synchronizedList(new ArrayList<>());

    // Loot Chest Tracking: LocationKey -> LootChestState
    private final Map<String, LootChestState> lootChests = new ConcurrentHashMap<>();

    private LootTable commonLootTable;
    private LootTable advancedLootTable;

    private int minDistanceChunks;
    private int maxPerRegion;
    private long commonRespawnMillis;
    private long advancedRespawnMillis;

    public StructureService(JavaPlugin plugin, ConfigService configService) {
        this.plugin = plugin;
        this.configService = configService;
        this.logger = plugin.getLogger();
        reload();
    }

    public void reload() {
        structureChances.clear();
        for (StructureType type : StructureType.values()) {
            double c = plugin.getConfig().getDouble("structures.chances." + type.name().toLowerCase(), type.getDefaultChance());
            structureChances.put(type, c);
        }

        List<String> warnings = StructureDistributionValidator.validateProbabilities(structureChances);
        for (String w : warnings) {
            logger.warning("[Structures Config Warning] " + w);
        }

        this.minDistanceChunks = plugin.getConfig().getInt("structures.min-distance-chunks", 16);
        this.maxPerRegion = plugin.getConfig().getInt("structures.max-structures-per-region", 10);
        this.commonRespawnMillis = plugin.getConfig().getLong("structures.common-chest-respawn-seconds", 300L) * 1000L;
        this.advancedRespawnMillis = plugin.getConfig().getLong("structures.advanced-chest-respawn-seconds", 900L) * 1000L;

        // Default Common Loot Table
        List<LootEntry> commonEntries = List.of(
                new LootEntry("IRON_INGOT", 2, 6, 0.8),
                new LootEntry("BREAD", 3, 8, 0.9),
                new LootEntry("OAK_LOG", 8, 16, 0.7),
                new LootEntry("ARROW", 5, 15, 0.6),
                new LootEntry("COOKED_BEEF", 2, 5, 0.75),
                new LootEntry("COAL", 4, 12, 0.85)
        );
        this.commonLootTable = new LootTable("CommonLoot", commonEntries, 3, 5);

        // Default Advanced Loot Table
        List<LootEntry> advancedEntries = List.of(
                new LootEntry("DIAMOND", 1, 3, 0.5),
                new LootEntry("NETHERITE_SCRAP", 1, 2, 0.25),
                new LootEntry("GOLD_INGOT", 3, 8, 0.7),
                new LootEntry("GOLDEN_APPLE", 1, 2, 0.4),
                new LootEntry("TNT", 1, 4, 0.6),
                new LootEntry("EXPERIENCE_BOTTLE", 2, 6, 0.75)
        );
        this.advancedLootTable = new LootTable("AdvancedLoot", advancedEntries, 3, 6);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!event.isNewChunk()) {
            return;
        }

        Chunk chunk = event.getChunk();
        World world = chunk.getWorld();

        // Check region limit & separation
        int cx = chunk.getX();
        int cz = chunk.getZ();

        if (!StructureDistributionValidator.isSeparationValid(cx, cz, generatedStructureChunks, minDistanceChunks)) {
            return;
        }

        // Check if a structure should spawn
        StructureType chosen = null;
        for (Map.Entry<StructureType, Double> entry : structureChances.entrySet()) {
            if (random.nextDouble() <= entry.getValue()) {
                chosen = entry.getKey();
                break;
            }
        }

        if (chosen != null) {
            generatedStructureChunks.add(new long[]{cx, cz});
            StructureType finalChosen = chosen;
            // Progressive block placement scheduled next tick to avoid loading stutter
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                generateStructure(world, cx * 16 + 8, cz * 16 + 8, finalChosen);
            });
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerOpenLootChest(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null) return;
        Block b = event.getClickedBlock();
        if (b.getType() != Material.CHEST && b.getType() != Material.BARREL && b.getType() != Material.TRAPPED_CHEST) return;

        String key = locationKey(b.getLocation());
        LootChestState state = lootChests.get(key);
        if (state != null) {
            long now = System.currentTimeMillis();
            if (state.looted && now >= state.nextRefillTime) {
                // Refill!
                refillChest(b, state.isAdvanced);
                state.looted = false;
            } else if (!state.looted) {
                // First loot
                refillChest(b, state.isAdvanced);
                state.looted = true;
                state.nextRefillTime = now + (state.isAdvanced ? advancedRespawnMillis : commonRespawnMillis);
            }
        }
    }

    private void refillChest(Block block, boolean isAdvanced) {
        if (block.getState() instanceof Chest chest) {
            Inventory inv = chest.getInventory();
            inv.clear();
            LootTable table = isAdvanced ? advancedLootTable : commonLootTable;
            Map<String, Integer> items = table.generateLoot(random);

            for (Map.Entry<String, Integer> entry : items.entrySet()) {
                Material mat = Material.matchMaterial(entry.getKey());
                if (mat != null) {
                    int slot = random.nextInt(inv.getSize());
                    inv.setItem(slot, new ItemStack(mat, entry.getValue()));
                }
            }
        }
    }

    private void generateStructure(World world, int x, int z, StructureType type) {
        int highestY = world.getHighestBlockYAt(x, z);
        if (highestY <= 0 || highestY > 250) return;

        switch (type) {
            case WATCHTOWER -> buildWatchtower(world, x, highestY, z);
            case BUNKER -> buildBunker(world, x, highestY, z);
            case ABANDONED_CAMP -> buildAbandonedCamp(world, x, highestY, z);
            case RADTOWN_OUTPOST -> buildRadtownOutpost(world, x, highestY, z);
            case SUPPLY_DEPOT -> buildSupplyDepot(world, x, highestY, z);
            case CRASHED_HELI -> buildCrashedHeli(world, x, highestY, z);
        }
    }

    // 1. WATCHTOWER
    private void buildWatchtower(World world, int x, int y, int z) {
        for (int dy = 0; dy < 10; dy++) {
            world.getBlockAt(x - 2, y + dy, z - 2).setType(Material.COBBLESTONE);
            world.getBlockAt(x + 2, y + dy, z - 2).setType(Material.COBBLESTONE);
            world.getBlockAt(x - 2, y + dy, z + 2).setType(Material.COBBLESTONE);
            world.getBlockAt(x + 2, y + dy, z + 2).setType(Material.COBBLESTONE);
            world.getBlockAt(x, y + dy, z).setType(Material.LADDER);
        }
        // Top platform
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                world.getBlockAt(x + dx, y + 10, z + dz).setType(Material.OAK_PLANKS);
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                    world.getBlockAt(x + dx, y + 11, z + dz).setType(Material.OAK_FENCE);
                }
            }
        }
        // Roof
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                world.getBlockAt(x + dx, y + 13, z + dz).setType(Material.OAK_SLAB);
            }
        }
        // Loot Chest
        Block chestBlock = world.getBlockAt(x, y + 11, z + 1);
        chestBlock.setType(Material.CHEST);
        registerLootChest(chestBlock.getLocation(), true);
    }

    // 2. BUNKER
    private void buildBunker(World world, int x, int y, int z) {
        int by = Math.max(20, y - 6);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = 0; dy <= 4; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (Math.abs(dx) == 3 || Math.abs(dz) == 3 || dy == 0 || dy == 4) {
                        world.getBlockAt(x + dx, by + dy, z + dz).setType(Material.SMOOTH_STONE);
                    } else {
                        world.getBlockAt(x + dx, by + dy, z + dz).setType(Material.AIR);
                    }
                }
            }
        }
        // Entrance hatch
        for (int dy = by; dy <= y; dy++) {
            world.getBlockAt(x, dy, z).setType(Material.LADDER);
        }
        world.getBlockAt(x, y + 1, z).setType(Material.IRON_TRAPDOOR);

        // Advanced chest
        Block chestBlock = world.getBlockAt(x, by + 1, z + 2);
        chestBlock.setType(Material.CHEST);
        registerLootChest(chestBlock.getLocation(), true);
    }

    // 3. ABANDONED CAMP
    private void buildAbandonedCamp(World world, int x, int y, int z) {
        world.getBlockAt(x, y, z).setType(Material.CAMPFIRE);
        world.getBlockAt(x + 2, y, z).setType(Material.HAY_BLOCK);
        world.getBlockAt(x + 2, y, z + 1).setType(Material.BARREL);

        // Tent
        for (int dz = -2; dz <= 0; dz++) {
            world.getBlockAt(x - 2, y + 1, z + dz).setType(Material.WHITE_WOOL);
            world.getBlockAt(x - 1, y + 2, z + dz).setType(Material.RED_WOOL);
            world.getBlockAt(x, y + 1, z + dz).setType(Material.WHITE_WOOL);
        }

        Block chestBlock = world.getBlockAt(x - 1, y + 1, z - 1);
        chestBlock.setType(Material.CHEST);
        registerLootChest(chestBlock.getLocation(), false);
    }

    // 4. RADTOWN OUTPOST
    private void buildRadtownOutpost(World world, int x, int y, int z) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                world.getBlockAt(x + dx, y, z + dz).setType(Material.MOSSY_COBBLESTONE);
                if (Math.abs(dx) == 3 || Math.abs(dz) == 3) {
                    world.getBlockAt(x + dx, y + 1, z + dz).setType(Material.IRON_BARS);
                }
            }
        }
        world.getBlockAt(x + 1, y + 1, z).setType(Material.CAULDRON);
        world.getBlockAt(x - 1, y + 1, z).setType(Material.COPPER_BLOCK);

        Block chestBlock = world.getBlockAt(x, y + 1, z + 2);
        chestBlock.setType(Material.CHEST);
        registerLootChest(chestBlock.getLocation(), false);
    }

    // 5. SUPPLY DEPOT
    private void buildSupplyDepot(World world, int x, int y, int z) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                world.getBlockAt(x + dx, y, z + dz).setType(Material.STONE_BRICKS);
            }
        }
        world.getBlockAt(x - 2, y + 1, z - 2).setType(Material.BARREL);
        world.getBlockAt(x - 2, y + 2, z - 2).setType(Material.BARREL);
        world.getBlockAt(x - 1, y + 1, z - 2).setType(Material.BARREL);

        Block commonChest = world.getBlockAt(x + 2, y + 1, z - 2);
        commonChest.setType(Material.CHEST);
        registerLootChest(commonChest.getLocation(), false);

        Block advancedChest = world.getBlockAt(x + 2, y + 1, z + 2);
        advancedChest.setType(Material.CHEST);
        registerLootChest(advancedChest.getLocation(), true);
    }

    // 6. CRASHED HELI
    private void buildCrashedHeli(World world, int x, int y, int z) {
        for (int dx = -2; dx <= 2; dx++) {
            world.getBlockAt(x + dx, y + 1, z).setType(Material.IRON_BLOCK);
            world.getBlockAt(x + dx, y + 2, z).setType(Material.TINTED_GLASS);
        }
        world.getBlockAt(x, y + 3, z).setType(Material.ANVIL);
        world.getBlockAt(x + 1, y + 3, z).setType(Material.IRON_BARS);
        world.getBlockAt(x - 1, y + 3, z).setType(Material.IRON_BARS);

        world.getBlockAt(x + 2, y + 1, z + 1).setType(Material.FIRE);

        Block chest = world.getBlockAt(x, y + 1, z + 1);
        chest.setType(Material.CHEST);
        registerLootChest(chest.getLocation(), true);
    }

    private void registerLootChest(Location loc, boolean isAdvanced) {
        String key = locationKey(loc);
        lootChests.put(key, new LootChestState(isAdvanced, false, 0L));
    }

    private String locationKey(Location loc) {
        return loc.getWorld().getName() + "_" + loc.getBlockX() + "_" + loc.getBlockY() + "_" + loc.getBlockZ();
    }

    public static class LootChestState {
        public final boolean isAdvanced;
        public boolean looted;
        public long nextRefillTime;

        public LootChestState(boolean isAdvanced, boolean looted, long nextRefillTime) {
            this.isAdvanced = isAdvanced;
            this.looted = looted;
            this.nextRefillTime = nextRefillTime;
        }
    }
}
