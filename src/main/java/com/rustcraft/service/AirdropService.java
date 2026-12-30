package com.rustcraft.service;

import com.rustcraft.ui.BlockVisualService;
import com.rustcraft.ui.HudService;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.random.RandomGenerator;

/**
 * Handles Rust-style Supply Airdrops summoned with the Airdrop Flare:
 * - Smoke flare beacon + global BossBar countdown (20s)
 * - Drops a Military Supply Barrel packed with high-tier loot & special items
 */
public class AirdropService {
    private static final int DROP_DELAY_SECONDS = 20;

    private final JavaPlugin plugin;
    private final LocalizationService localizationService;
    private final ConfigService configService;
    private final SpecialItemService specialItemService;
    private final HudService hudService;
    private final BlockVisualService blockVisualService;
    private final RandomGenerator random = RandomGenerator.getDefault();

    private final Set<BossBar> activeBars = ConcurrentHashMap.newKeySet();
    private final Set<BukkitTask> activeTasks = ConcurrentHashMap.newKeySet();

    public AirdropService(JavaPlugin plugin, LocalizationService localizationService, ConfigService configService,
                          SpecialItemService specialItemService, HudService hudService, BlockVisualService blockVisualService) {
        this.plugin = plugin;
        this.localizationService = localizationService;
        this.configService = configService;
        this.specialItemService = specialItemService;
        this.hudService = hudService;
        this.blockVisualService = blockVisualService;
    }

    public boolean callAirdrop(Player caller, Location flareLoc) {
        if (flareLoc == null || flareLoc.getWorld() == null) return false;
        World world = flareLoc.getWorld();
        if (world.getEnvironment() != World.Environment.NORMAL) {
            if (caller != null) localizationService.sendMessage(caller, "airdrop-overworld-only");
            return false;
        }
        int safeRadius = Math.max(0, plugin.getConfig().getInt("protection.spawn-safe-radius", 72));
        Location spawn = world.getSpawnLocation();
        if (!com.rustcraft.domain.service.StructureDistributionValidator.isOutsideSpawnExclusion(
                flareLoc.getBlockX(), flareLoc.getBlockZ(), spawn.getBlockX(), spawn.getBlockZ(), safeRadius)) {
            if (caller != null) {
                caller.sendMessage(localizationService.parse(
                        "<#E85D04><bold>PIPIRODMC</bold></#E85D04> <#64748B>»</#64748B> <#EF4444>No puedes lanzar un Airdrop dentro de la Zona Segura del Spawn."));
            }
            return false;
        }
        if (plugin instanceof com.rustcraft.RustCraftPlugin rc) {
            if (rc.getStructureService() != null && rc.getStructureService().isInsideProtectedStructure(flareLoc, 2)) {
                if (caller != null) localizationService.sendMessage(caller, "structure-protected");
                return false;
            }
            if (rc.getClanService() != null) {
                com.rustcraft.domain.model.Clan atLoc = rc.getClanService().getClanAtLocation(flareLoc);
                com.rustcraft.domain.model.Clan callerClan = caller != null ? rc.getClanService().getClanByPlayer(caller.getUniqueId()) : null;
                if (atLoc != null && (callerClan == null || !atLoc.getId().equals(callerClan.getId()))
                        && atLoc.isProtectionActive(System.currentTimeMillis())) {
                    if (caller != null) localizationService.sendMessage(caller, "protection-denied", "{CLAN}", atLoc.getName());
                    return false;
                }
            }
        }
        int dropX = flareLoc.getBlockX();
        int dropZ = flareLoc.getBlockZ();
        int surfaceY = Math.min(world.getMaxHeight() - 2, world.getHighestBlockYAt(dropX, dropZ) + 1);
        Location dropLoc = new Location(world, dropX + 0.5, surfaceY, dropZ + 0.5);

        for (Player p : Bukkit.getOnlinePlayers()) {
            localizationService.sendMessage(p, "airdrop-incoming",
                    "{X}", String.valueOf(dropX),
                    "{Z}", String.valueOf(dropZ),
                    "{SECONDS}", String.valueOf(DROP_DELAY_SECONDS));
        }

        Component initialTitle = localizationService.getComponent("airdrop-bossbar",
                "{X}", String.valueOf(dropX),
                "{Z}", String.valueOf(dropZ),
                "{SECONDS}", String.valueOf(DROP_DELAY_SECONDS));

        BossBar bar = BossBar.bossBar(initialTitle, 1.0f, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
        activeBars.add(bar);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showBossBar(bar);
        }

        final int[] remaining = {DROP_DELAY_SECONDS};
        BukkitTask[] holder = new BukkitTask[1];
        holder[0] = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            int rem = remaining[0]--;
            if (rem <= 0) {
                activeTasks.remove(holder[0]);
                holder[0].cancel();
                removeBar(bar);
                spawnSupplyCrate(dropLoc);
                return;
            }

            float progress = Math.max(0f, Math.min(1f, (float) rem / DROP_DELAY_SECONDS));
            bar.progress(progress);
            bar.name(localizationService.getComponent("airdrop-bossbar",
                    "{X}", String.valueOf(dropX),
                    "{Z}", String.valueOf(dropZ),
                    "{SECONDS}", String.valueOf(rem)));

            // Orange/red flare smoke column rising into the sky (skip if chunk unloaded)
            if (configService.isUiParticlesEnabled() && world.isChunkLoaded(dropX >> 4, dropZ >> 4)) {
                Particle.DustOptions flareDust = new Particle.DustOptions(Color.fromRGB(0xF25C2A), 2.0f);
                for (int dy = 0; dy < 16; dy += 2) {
                    world.spawnParticle(Particle.DUST, dropLoc.getX(), dropLoc.getY() + dy, dropLoc.getZ(), 3, 0.25, 0.3, 0.25, 0, flareDust);
                }
                world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, dropLoc.getX(), dropLoc.getY() + 1.0, dropLoc.getZ(), 6, 0.2, 0.4, 0.2, 0.04);
            }
        }, 0L, 20L);
        activeTasks.add(holder[0]);
        return true;
    }

    public void syncBossBarsForPlayer(Player player) {
        if (player == null || !player.isOnline()) return;
        for (BossBar bar : activeBars) {
            player.showBossBar(bar);
        }
    }

    private Block findSafeDropBlock(World world, int x, int baseY, int z) {
        int maxY = world.getMaxHeight() - 2;
        int minY = world.getMinHeight() + 1;
        int[][] offsets = {
                {0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1},
                {1, 1}, {-1, -1}, {1, -1}, {-1, 1}
        };
        for (int[] off : offsets) {
            int tx = x + off[0];
            int tz = z + off[1];
            int startY = (off[0] == 0 && off[1] == 0) ? baseY : Math.max(minY, Math.min(maxY, world.getHighestBlockYAt(tx, tz) + 1));
            for (int dy = 0; dy <= 3; dy++) {
                int ty = startY + dy;
                if (ty < minY || ty > maxY) continue;
                Block candidate = world.getBlockAt(tx, ty, tz);
                if (candidate.getType().isAir() || candidate.isReplaceable()) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private List<ItemStack> buildAirdropLoot() {
        List<ItemStack> loot = new ArrayList<>();
        loot.add(new ItemStack(Material.DIAMOND, 2 + random.nextInt(4)));
        loot.add(new ItemStack(Material.IRON_INGOT, 8 + random.nextInt(12)));
        loot.add(new ItemStack(Material.TNT, 2 + random.nextInt(3)));
        loot.add(new ItemStack(Material.GOLDEN_APPLE, 2 + random.nextInt(3)));
        if (specialItemService != null) {
            String[] drops = {"c4", "syringe", "radar", "landmine", "lock", "key", "banner", "berserk", "core",
                    "flamethrower", "hazmat", "crossbow", "cleaver", "rocket_launcher", "rocket_ammo",
                    "t60_helmet", "t60_chest", "t60_legs", "t60_boots",
                    "arctic_hood", "arctic_chest", "arctic_legs", "arctic_boots",
                    "outlaw_hat", "outlaw_chest", "roadsign_helmet", "roadsign_chest"};
            String chosen = drops[random.nextInt(drops.length)];
            ItemStack special = specialItemService.createByType(chosen, "Airdrop");
            if (special != null) {
                loot.add(special);
            }
        }
        return loot;
    }

    private void spawnSupplyCrate(Location dropLoc) {
        World world = dropLoc.getWorld();
        if (world == null) return;
        int x = dropLoc.getBlockX();
        int z = dropLoc.getBlockZ();
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            world.loadChunk(x >> 4, z >> 4);
        }
        int baseY = Math.max(world.getMinHeight() + 1, Math.min(world.getMaxHeight() - 2, world.getHighestBlockYAt(x, z) + 1));
        Block block = findSafeDropBlock(world, x, baseY, z);
        List<ItemStack> loot = buildAirdropLoot();
        Location actualLoc;

        if (block != null) {
            block.setType(Material.BARREL);
            actualLoc = block.getLocation().add(0.5, 0.5, 0.5);
            if (block.getState() instanceof Container container) {
                Inventory inv = container.getInventory();
                inv.clear();
                for (ItemStack item : loot) {
                    putEmpty(inv, item);
                }
            }
        } else {
            // Fallback so an airdrop is never silently lost even in obstructed terrain
            actualLoc = new Location(world, x + 0.5, baseY, z + 0.5);
            plugin.getLogger().warning("Airdrop fallback drop used at " + x + ", " + baseY + ", " + z + " (no replaceable block found).");
            for (ItemStack item : loot) {
                world.dropItemNaturally(actualLoc, item);
            }
        }

        if (configService.isUiParticlesEnabled()) {
            world.spawnParticle(Particle.EXPLOSION, actualLoc, 2, 0.5, 0.5, 0.5, 0.05);
            world.spawnParticle(Particle.END_ROD, actualLoc.clone().add(0, 1, 0), 30, 0.8, 1.5, 0.8, 0.05);
        }
        if (hudService != null) {
            hudService.playSoundAt(actualLoc, "level-up", 0.9f);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            localizationService.sendMessage(p, "airdrop-landed",
                    "{X}", String.valueOf(actualLoc.getBlockX()),
                    "{Y}", String.valueOf(actualLoc.getBlockY()),
                    "{Z}", String.valueOf(actualLoc.getBlockZ()));
        }
        if (block != null && blockVisualService != null) {
            blockVisualService.spawnTemporaryMilitaryCrate(block.getLocation(), 180);
        }
    }

    private void putEmpty(Inventory inv, ItemStack item) {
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

    private void removeBar(BossBar bar) {
        activeBars.remove(bar);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.hideBossBar(bar);
        }
    }

    public void stop() {
        for (BukkitTask t : activeTasks) t.cancel();
        activeTasks.clear();
        for (BossBar bar : new ArrayList<>(activeBars)) removeBar(bar);
    }
}
