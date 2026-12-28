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

            // Orange/red flare smoke column rising into the sky
            if (configService.isUiParticlesEnabled()) {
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

    private void spawnSupplyCrate(Location dropLoc) {
        World world = dropLoc.getWorld();
        if (world == null) return;
        int x = dropLoc.getBlockX();
        int z = dropLoc.getBlockZ();
        int y = Math.min(world.getMaxHeight() - 2, world.getHighestBlockYAt(x, z) + 1);
        Block block = world.getBlockAt(x, y, z);
        if (!block.getType().isAir() && !block.isReplaceable()) {
            return;
        }
        block.setType(Material.BARREL);

        if (block.getState() instanceof Container container) {
            Inventory inv = container.getInventory();
            inv.clear();
            putEmpty(inv, new ItemStack(Material.DIAMOND, 2 + random.nextInt(4)));
            putEmpty(inv, new ItemStack(Material.IRON_INGOT, 8 + random.nextInt(12)));
            putEmpty(inv, new ItemStack(Material.TNT, 2 + random.nextInt(3)));
            putEmpty(inv, new ItemStack(Material.GOLDEN_APPLE, 2 + random.nextInt(3)));
            if (specialItemService != null) {
                String[] drops = {"c4", "syringe", "radar", "landmine", "lock", "key", "banner", "berserk", "core", "flamethrower", "hazmat", "crossbow", "cleaver"};
                String chosen = drops[random.nextInt(drops.length)];
                ItemStack special = specialItemService.createByType(chosen, "Airdrop");
                if (special != null) {
                    putEmpty(inv, special);
                }
            }
        }

        if (configService.isUiParticlesEnabled()) {
            world.spawnParticle(Particle.EXPLOSION, dropLoc, 2, 0.5, 0.5, 0.5, 0.05);
            world.spawnParticle(Particle.END_ROD, dropLoc.clone().add(0, 1, 0), 30, 0.8, 1.5, 0.8, 0.05);
        }
        if (hudService != null) {
            hudService.playSoundAt(dropLoc, "level-up", 0.9f);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            localizationService.sendMessage(p, "airdrop-landed",
                    "{X}", String.valueOf(dropLoc.getBlockX()),
                    "{Y}", String.valueOf(dropLoc.getBlockY()),
                    "{Z}", String.valueOf(dropLoc.getBlockZ()));
        }
        if (blockVisualService != null) {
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
