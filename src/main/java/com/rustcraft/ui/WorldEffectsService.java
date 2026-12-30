package com.rustcraft.ui;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanWar;
import com.rustcraft.domain.model.LootCrateTier;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.service.ClanService;
import com.rustcraft.service.ConfigService;
import com.rustcraft.service.LocalizationService;
import com.rustcraft.service.ResupplyService;
import com.rustcraft.service.StructureService;
import com.rustcraft.service.WarService;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * World-space visual effects service designed for low-CPU / Raspberry Pi friendliness:
 * - D1: Per-player territory border particles (/clan border)
 * - D2: Non-persistent TextDisplay holograms above Clan Chests (refreshed every 5s, never force-loads chunks)
 * - D3: Live C4 countdown TextDisplay + rising-pitch beep + smoke/flame particles
 * - D4: Subtle loot chest ambient particles (only when a player is <= 24 blocks away)
 * - D6: Special item activation particle bursts (Banner, Berserk, Dragon Core)
 */
public class WorldEffectsService implements Listener {
    private static final int BORDER_DURATION_SECONDS = 10;

    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final LocalizationService localizationService;
    private final ClanService clanService;
    private final WarService warService;
    private final StructureService structureService;
    private final HudService hudService;
    private BlockVisualService blockVisualService;

    private final Map<UUID, BukkitTask> activeBorderTasks = new ConcurrentHashMap<>();
    private final Map<UUID, TextDisplay> clanHolograms = new ConcurrentHashMap<>();
    private final Set<TextDisplay> activeC4Displays = ConcurrentHashMap.newKeySet();

    private BukkitTask hologramRefreshTask;
    private BukkitTask lootParticleTask;

    public WorldEffectsService(JavaPlugin plugin, ConfigService configService, LocalizationService localizationService,
                               ClanService clanService, WarService warService, StructureService structureService,
                               HudService hudService) {
        this.plugin = plugin;
        this.configService = configService;
        this.localizationService = localizationService;
        this.clanService = clanService;
        this.warService = warService;
        this.structureService = structureService;
        this.hudService = hudService;
    }

    public void setBlockVisualService(BlockVisualService blockVisualService) {
        this.blockVisualService = blockVisualService;
    }

    public void start() {
        stop();
        // Refresh Clan Chest holograms every 5 seconds (100 ticks)
        this.hologramRefreshTask = Bukkit.getScheduler().runTaskTimer(plugin, this::refreshLoadedHolograms, 40L, 100L);
        // Subtle loot chest particles every 2 seconds (40 ticks)
        this.lootParticleTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickLootChestParticles, 60L, 40L);
    }

    public void stop() {
        if (hologramRefreshTask != null) {
            hologramRefreshTask.cancel();
            hologramRefreshTask = null;
        }
        if (lootParticleTask != null) {
            lootParticleTask.cancel();
            lootParticleTask = null;
        }
        for (BukkitTask t : activeBorderTasks.values()) {
            t.cancel();
        }
        activeBorderTasks.clear();
        removeAllHolograms();
        for (TextDisplay d : activeC4Displays) {
            if (d != null && d.isValid()) d.remove();
        }
        activeC4Displays.clear();
    }

    // ==================== D1: TERRITORY BORDER PARTICLES ====================

    public void showBorder(Player player, Clan clan) {
        if (player == null || clan == null) return;
        if (!configService.isUiParticlesEnabled()) {
            localizationService.sendMessage(player, "border-disabled");
            return;
        }
        Territory t = clan.getTerritory();
        if (t == null) {
            localizationService.sendMessage(player, "no-territory-chest");
            return;
        }

        BukkitTask previous = activeBorderTasks.remove(player.getUniqueId());
        if (previous != null) previous.cancel();

        boolean inWar = warService.getActiveWar(clan.getId()) != null;
        int rgb = inWar ? 0xB3261E : Theme.clanColorRgb(clan.getTag());
        Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(rgb), 1.35f);

        int viewDist = configService.getUiParticleViewDistance();
        double viewDistSq = (double) viewDist * viewDist;
        int step = Math.max(1, (int) Math.round(1.0 / configService.getUiParticleDensity())); // default 0.5 -> step 2

        int minX = t.getCenterX() - t.getRadius();
        int maxX = t.getCenterX() + t.getRadius() + 1;
        int minZ = t.getCenterZ() - t.getRadius();
        int maxZ = t.getCenterZ() + t.getRadius() + 1;

        localizationService.sendMessage(player, "border-shown",
                "{CLAN}", clan.getName(),
                "{SECONDS}", String.valueOf(BORDER_DURATION_SECONDS),
                "{RADIUS}", String.valueOf(t.getRadius()));

        final int totalRuns = BORDER_DURATION_SECONDS * 2; // every 10 ticks = 0.5s
        final int[] counter = {0};

        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!player.isOnline() || counter[0]++ >= totalRuns) {
                BukkitTask self = activeBorderTasks.remove(player.getUniqueId());
                if (self != null) self.cancel();
                return;
            }
            if (!player.getWorld().getName().equalsIgnoreCase(t.getWorld())) {
                return;
            }

            Location pLoc = player.getLocation();
            double px = pLoc.getX();
            double py = pLoc.getY();
            double pz = pLoc.getZ();
            double[] heights = {py - 1.0, py + 1.0, py + 3.0};

            // North & South edges
            for (int x = minX; x <= maxX; x += step) {
                spawnBorderColumn(player, x, minZ, px, pz, viewDistSq, heights, dust);
                spawnBorderColumn(player, x, maxZ, px, pz, viewDistSq, heights, dust);
            }
            // West & East edges
            for (int z = minZ + step; z < maxZ; z += step) {
                spawnBorderColumn(player, minX, z, px, pz, viewDistSq, heights, dust);
                spawnBorderColumn(player, maxX, z, px, pz, viewDistSq, heights, dust);
            }
        }, 0L, 10L);

        activeBorderTasks.put(player.getUniqueId(), task);
    }

    private void spawnBorderColumn(Player player, double x, double z, double px, double pz,
                                   double viewDistSq, double[] heights, Particle.DustOptions dust) {
        double dx = x - px;
        double dz = z - pz;
        if ((dx * dx + dz * dz) > viewDistSq) return;
        for (double y : heights) {
            player.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0, dust);
        }
    }

    // ==================== D2: CLAN CHEST HOLOGRAMS (TextDisplay) ====================

    public void refreshAllHolograms() {
        removeAllHolograms();
        if (configService.isUiHolograms()) {
            refreshLoadedHolograms();
        }
        if (blockVisualService != null) {
            blockVisualService.refreshAll();
        }
    }

    public void updateHologram(Clan clan) {
        if (clan == null) return;
        if (blockVisualService != null) {
            blockVisualService.updateClanChestVisual(clan);
        }
        if (!configService.isUiHolograms()) {
            removeHologram(clan.getId());
            return;
        }
        Territory t = clan.getTerritory();
        if (t == null) {
            removeHologram(clan.getId());
            return;
        }
        World world = Bukkit.getWorld(t.getWorld());
        if (world == null) return;

        int cx = Math.floorDiv(t.getCenterX(), 16);
        int cz = Math.floorDiv(t.getCenterZ(), 16);
        if (!world.isChunkLoaded(cx, cz)) {
            return; // Never force-load chunks
        }

        Location holoLoc = new Location(world, t.getCenterX() + 0.5, t.getCenterY() + 2.35, t.getCenterZ() + 0.5);
        TextDisplay display = clanHolograms.get(clan.getId());

        if (display == null || !display.isValid() || !display.getWorld().equals(world)
                || display.getLocation().distanceSquared(holoLoc) > 0.25) {
            removeHologram(clan.getId());
            display = world.spawn(holoLoc, TextDisplay.class, td -> {
                td.setPersistent(false);
                td.setBillboard(Display.Billboard.CENTER);
                td.setShadowed(true);
                td.setSeeThrough(false);
                td.setBackgroundColor(Color.fromARGB(155, 18, 18, 22));
                td.setAlignment(TextDisplay.TextAlignment.CENTER);
            });
            clanHolograms.put(clan.getId(), display);
        }

        display.text(buildHologramText(clan));
    }

    private Component buildHologramText(Clan clan) {
        boolean es = configService.getLanguage().toLowerCase(Locale.ROOT).startsWith("es");
        String clanColor = Theme.clanColorHex(clan.getTag());
        long now = System.currentTimeMillis();

        StringBuilder sb = new StringBuilder();
        sb.append("<").append(clanColor).append("><bold>[").append(clan.getTag()).append("]</bold></").append(clanColor)
          .append("> <white><bold>").append(clan.getName()).append("</bold></white>\n");

        sb.append("<warn>").append(es ? "Nv " : "Lv ").append(clan.getLevel()).append("</warn> <metal>·</metal> ");
        if (clan.isDragonEggProtected()) {
            sb.append("<relic>🥚 ").append(es ? "Protección Indefinida" : "Indefinite Protection").append("</relic>");
        } else if (clan.isProtectionActive(now)) {
            String rem = ResupplyService.formatRemainingTime(Math.max(0L, clan.getResupplyExpiresAt() - now));
            sb.append("<rad>🛡 ").append(es ? "Protegido " : "Protected ").append(rem).append("</rad>");
        } else {
            sb.append("<blood><bold>⚠ ").append(es ? "VENCIDO" : "EXPIRED").append("</bold></blood>");
        }

        ClanWar activeWar = warService.getActiveWar(clan.getId());
        if (activeWar != null) {
            sb.append("\n<blood><bold>⚔ ").append(es ? "EN GUERRA" : "AT WAR").append("</bold></blood>");
        }
        return localizationService.parse(sb.toString());
    }

    public void removeHologram(UUID clanId) {
        if (clanId == null) return;
        if (blockVisualService != null) {
            blockVisualService.removeClanChestVisual(clanId);
        }
        TextDisplay display = clanHolograms.remove(clanId);
        if (display != null && display.isValid()) {
            display.remove();
        }
    }

    private void removeAllHolograms() {
        for (TextDisplay d : clanHolograms.values()) {
            if (d != null && d.isValid()) d.remove();
        }
        clanHolograms.clear();
    }

    private void refreshLoadedHolograms() {
        if (!configService.isUiHolograms()) {
            if (!clanHolograms.isEmpty()) removeAllHolograms();
            return;
        }
        Set<UUID> validIds = new HashSet<>();
        for (Clan clan : clanService.getAllClans()) {
            validIds.add(clan.getId());
            updateHologram(clan);
        }
        for (UUID existingId : new ArrayList<>(clanHolograms.keySet())) {
            if (!validIds.contains(existingId)) {
                removeHologram(existingId);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!configService.isUiHolograms()) return;
        String worldName = event.getWorld().getName();
        int cx = event.getChunk().getX();
        int cz = event.getChunk().getZ();
        for (Clan clan : clanService.getAllClans()) {
            Territory t = clan.getTerritory();
            if (t != null && t.getWorld().equalsIgnoreCase(worldName)
                    && Math.floorDiv(t.getCenterX(), 16) == cx
                    && Math.floorDiv(t.getCenterZ(), 16) == cz) {
                updateHologram(clan);
            }
        }
    }

    // ==================== D3: C4 VISUAL COUNTDOWN & BEEPS ====================

    public void attachC4Effects(TNTPrimed tnt) {
        if (tnt == null || !tnt.isValid()) return;
        int initialFuse = Math.max(20, tnt.getFuseTicks());
        Location loc = tnt.getLocation().add(0, 1.2, 0);

        TextDisplay display = null;
        if (configService.isUiHolograms() && loc.getWorld() != null) {
            display = loc.getWorld().spawn(loc, TextDisplay.class, td -> {
                td.setPersistent(false);
                td.setBillboard(Display.Billboard.CENTER);
                td.setShadowed(true);
                td.setBackgroundColor(Color.fromARGB(180, 50, 8, 8));
            });
            activeC4Displays.add(display);
        }

        final TextDisplay finalDisplay = display;
        final int[] tickCount = {0};

        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!tnt.isValid() || tnt.isDead() || tnt.getFuseTicks() <= 0) {
                if (finalDisplay != null) {
                    activeC4Displays.remove(finalDisplay);
                    if (finalDisplay.isValid()) finalDisplay.remove();
                }
                task.cancel();
                return;
            }

            int fuse = tnt.getFuseTicks();
            double sec = fuse / 20.0;
            Location tntLoc = tnt.getLocation();

            if (finalDisplay != null && finalDisplay.isValid()) {
                finalDisplay.teleport(tntLoc.clone().add(0, 1.2, 0));
                String colorTag = (fuse <= 20 && (tickCount[0] % 2 == 0)) ? "<white>" : "<blood>";
                String closeTag = (fuse <= 20 && (tickCount[0] % 2 == 0)) ? "</white>" : "</blood>";
                finalDisplay.text(localizationService.parse(
                        colorTag + "<bold>💣 C4 · " + String.format(Locale.US, "%.1fs", sec) + "</bold>" + closeTag
                ));
            }

            // Rising-pitch beep: every 10 ticks normally, every 5 ticks in final second
            if (fuse <= 20 || (tickCount[0] % 2 == 0)) {
                float progress = 1.0f - Math.min(1.0f, (float) fuse / initialFuse);
                float pitch = 0.8f + (progress * 1.2f);
                hudService.playSoundAt(tntLoc, "c4-beep", pitch);
            }

            if (configService.isUiParticlesEnabled() && tntLoc.getWorld() != null) {
                Location pLoc = tntLoc.clone().add(0, 0.9, 0);
                tntLoc.getWorld().spawnParticle(Particle.SMOKE, pLoc, 3, 0.15, 0.15, 0.15, 0.02);
                tntLoc.getWorld().spawnParticle(Particle.FLAME, pLoc, 2, 0.1, 0.1, 0.1, 0.02);
            }
            tickCount[0]++;
        }, 0L, 5L);
    }

    // ==================== D4: LOOT CHEST AMBIENT PARTICLES ====================

    private void tickLootChestParticles() {
        if (!configService.isUiParticlesEnabled() || structureService == null) return;
        Collection<? extends Player> online = Bukkit.getOnlinePlayers();
        if (online.isEmpty()) return;

        long now = System.currentTimeMillis();
        for (Map.Entry<Location, StructureService.LootChestState> entry : structureService.getTrackedLootChests().entrySet()) {
            Location loc = entry.getKey();
            StructureService.LootChestState state = entry.getValue();
            if (loc == null || loc.getWorld() == null) continue;
            if (!loc.getWorld().isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) continue;

            // Only ready (non-looted or refilled) chests emit particles
            if (state.looted && now < state.nextRefillTime) {
                continue;
            }

            Location center = loc.clone().add(0.5, 1.0, 0.5);
            for (Player p : online) {
                if (!p.getWorld().equals(loc.getWorld())) continue;
                if (p.getLocation().distanceSquared(center) <= 576.0) { // <= 24 blocks
                    switch (state.tier) {
                        case ELITE -> {
                            p.spawnParticle(Particle.PORTAL, center, 4, 0.35, 0.3, 0.35, 0.05);
                            p.spawnParticle(Particle.END_ROD, center, 2, 0.25, 0.25, 0.25, 0.01);
                        }
                        case MILITARY -> p.spawnParticle(Particle.END_ROD, center, 2, 0.3, 0.25, 0.3, 0.01);
                        case MEDICAL -> p.spawnParticle(Particle.HEART, center, 1, 0.25, 0.2, 0.25, 0.0);
                        case COMMON -> p.spawnParticle(Particle.HAPPY_VILLAGER, center, 1, 0.3, 0.2, 0.3, 0.0);
                    }
                }
            }
        }
    }

    public void playChestRefillBurst(Location blockLoc, LootCrateTier tier) {
        if (!configService.isUiParticlesEnabled() || blockLoc == null || blockLoc.getWorld() == null) return;
        Location center = blockLoc.clone().add(0.5, 1.0, 0.5);
        LootCrateTier safeTier = tier != null ? tier : LootCrateTier.COMMON;
        switch (safeTier) {
            case ELITE -> {
                blockLoc.getWorld().spawnParticle(Particle.PORTAL, center, 16, 0.4, 0.35, 0.4, 0.08);
                blockLoc.getWorld().spawnParticle(Particle.END_ROD, center, 10, 0.35, 0.3, 0.35, 0.03);
            }
            case MILITARY -> blockLoc.getWorld().spawnParticle(Particle.END_ROD, center, 8, 0.35, 0.3, 0.35, 0.03);
            case MEDICAL -> blockLoc.getWorld().spawnParticle(Particle.HEART, center, 6, 0.35, 0.3, 0.35, 0.02);
            case COMMON -> blockLoc.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, center, 8, 0.35, 0.3, 0.35, 0.03);
        }
    }

    // ==================== D6: SPECIAL ITEM EFFECTS ====================

    public void playBannerEffect(Location center) {
        if (!configService.isUiParticlesEnabled() || center == null || center.getWorld() == null) return;
        int points = Math.max(8, (int) Math.round(24 * configService.getUiParticleDensity()));
        for (int i = 0; i < points; i++) {
            double angle = (2.0 * Math.PI * i) / points;
            double x = center.getX() + Math.cos(angle) * 3.5;
            double z = center.getZ() + Math.sin(angle) * 3.5;
            center.getWorld().spawnParticle(Particle.HEART, x, center.getY() + 1.0, z, 1, 0, 0.2, 0, 0.02);
        }
    }

    public void playBerserkEffect(Player player) {
        if (!configService.isUiParticlesEnabled() || player == null) return;
        Location loc = player.getLocation().add(0, 1.0, 0);
        player.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, loc, 8, 0.45, 0.45, 0.45, 0.05);
        player.getWorld().spawnParticle(Particle.FLAME, loc, 10, 0.35, 0.4, 0.35, 0.04);
    }

    public void playDragonCoreEffect(Player player) {
        if (!configService.isUiParticlesEnabled() || player == null) return;
        Location loc = player.getLocation().add(0, 1.0, 0);
        player.getWorld().spawnParticle(Particle.ENCHANT, loc, 25, 0.6, 0.7, 0.6, 0.4);
        player.getWorld().spawnParticle(Particle.PORTAL, loc, 15, 0.5, 0.6, 0.5, 0.2);
    }

    public void cancelBorder(UUID playerUuid) {
        BukkitTask task = activeBorderTasks.remove(playerUuid);
        if (task != null) task.cancel();
    }
}
