package com.rustcraft.ui;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanWar;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.service.ClanService;
import com.rustcraft.service.ConfigService;
import com.rustcraft.service.LocalizationService;
import com.rustcraft.service.ResupplyService;
import com.rustcraft.service.WarService;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Main-thread HUD manager using Adventure API:
 * - Active War BossBars (per war, visible only to participating clans, blinks in final 60s)
 * - Territory enter/exit ActionBars (using O(1) TerritoryIndex)
 * - Teleport warmup ActionBar + particle ring + ticks
 * - Titles for war start/end, level up, upkeep expiry, Dragon Egg, and structure discovery
 * - Configurable sound events
 */
public class HudService implements Listener {
    private static final Title.Times DEFAULT_TITLE_TIMES = Title.Times.times(
            Duration.ofMillis(300), Duration.ofMillis(2600), Duration.ofMillis(700)
    );

    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final LocalizationService localizationService;
    private final ClanService clanService;
    private final WarService warService;
    private final NamespacedKey cosmeticFireworkKey;
    private ResourcePackService resourcePackService;

    private final Set<UUID> hudMutedPlayers = ConcurrentHashMap.newKeySet();
    private final Map<UUID, UUID> lastTerritoryClan = new ConcurrentHashMap<>();
    private final Map<UUID, BossBar> warBossBarsVanilla = new ConcurrentHashMap<>();
    private final Map<UUID, BossBar> warBossBarsRp = new ConcurrentHashMap<>();
    private final Map<UUID, Set<UUID>> warBossBarViewersVanilla = new ConcurrentHashMap<>();
    private final Map<UUID, Set<UUID>> warBossBarViewersRp = new ConcurrentHashMap<>();
    private final Map<String, Optional<Sound>> soundCache = new ConcurrentHashMap<>();

    private BukkitTask bossBarTask;
    private boolean blinkPhase = false;

    public HudService(JavaPlugin plugin, ConfigService configService, LocalizationService localizationService,
                      ClanService clanService, WarService warService) {
        this.plugin = plugin;
        this.configService = configService;
        this.localizationService = localizationService;
        this.clanService = clanService;
        this.warService = warService;
        this.cosmeticFireworkKey = new NamespacedKey(plugin, "rc_cosmetic_fw");
    }

    public void setResourcePackService(ResourcePackService resourcePackService) {
        this.resourcePackService = resourcePackService;
    }

    public void start() {
        stop();
        // Single 20-tick (1s) ticker for active war BossBars
        this.bossBarTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickWarBossBars, 20L, 20L);
    }

    public void stop() {
        if (bossBarTask != null) {
            bossBarTask.cancel();
            bossBarTask = null;
        }
        clearAllBossBars();
        lastTerritoryClan.clear();
        soundCache.clear();
    }

    public boolean toggleHud(Player player) {
        UUID id = player.getUniqueId();
        if (hudMutedPlayers.remove(id)) {
            refreshWarBossBars();
            return true; // now enabled
        } else {
            hudMutedPlayers.add(id);
            hideAllBossBarsFor(player);
            return false; // now muted
        }
    }

    public boolean isHudMuted(UUID playerUuid) {
        return hudMutedPlayers.contains(playerUuid);
    }

    public void onPlayerQuit(Player player) {
        lastTerritoryClan.remove(player.getUniqueId());
        hudMutedPlayers.remove(player.getUniqueId());
        hideAllBossBarsFor(player);
    }

    // ==================== SOUNDS ====================

    public void playSound(Player player, String eventKey) {
        playSound(player, eventKey, -1f);
    }

    public void playSound(Player player, String eventKey, float pitchOverride) {
        if (player == null || !player.isOnline()) return;
        ConfigService.SoundConfig cfg = configService.getSound(eventKey);
        if (!cfg.isEnabled()) return;
        float pitch = pitchOverride > 0f ? pitchOverride : cfg.pitch();

        String customKey = customSoundKeyFor(eventKey);
        if (customKey != null && resourcePackService != null && resourcePackService.useCustomSounds(player.getUniqueId())) {
            player.playSound(player.getLocation(), customKey, cfg.volume(), pitch);
            return;
        }
        Sound sound = resolveSound(cfg.sound());
        if (sound != null) {
            player.playSound(player.getLocation(), sound, cfg.volume(), pitch);
        }
    }

    public void playSoundAt(Location location, String eventKey, float pitchOverride) {
        if (location == null || location.getWorld() == null) return;
        ConfigService.SoundConfig cfg = configService.getSound(eventKey);
        if (!cfg.isEnabled()) return;
        float pitch = pitchOverride > 0f ? pitchOverride : cfg.pitch();

        String customKey = customSoundKeyFor(eventKey);
        Sound vanillaSound = resolveSound(cfg.sound());
        if (customKey == null || resourcePackService == null) {
            if (vanillaSound != null) {
                location.getWorld().playSound(location, vanillaSound, cfg.volume(), pitch);
            }
            return;
        }

        // Dispatch per nearby player so RP users hear custom .ogg and vanilla players hear vanilla fallback
        double maxDistSq = 48.0 * 48.0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.getWorld().equals(location.getWorld())) continue;
            if (p.getLocation().distanceSquared(location) > maxDistSq) continue;
            if (resourcePackService.useCustomSounds(p.getUniqueId())) {
                p.playSound(location, customKey, cfg.volume(), pitch);
            } else if (vanillaSound != null) {
                p.playSound(location, vanillaSound, cfg.volume(), pitch);
            }
        }
    }

    private String customSoundKeyFor(String eventKey) {
        if (eventKey == null) return null;
        return switch (eventKey.toLowerCase(Locale.ROOT)) {
            case "war-start" -> CustomModelIds.SOUND_RAID_SIREN;
            case "c4-beep" -> CustomModelIds.SOUND_C4_BEEP;
            case "c4-plant" -> CustomModelIds.SOUND_C4_PLANT;
            case "keycard-unlock" -> CustomModelIds.SOUND_KEYCARD_UNLOCK;
            case "radar-ping" -> CustomModelIds.SOUND_RADAR_PING;
            case "lock-click" -> CustomModelIds.SOUND_LOCK_CLICK;
            default -> null;
        };
    }

    private Sound resolveSound(String rawName) {
        if (rawName == null || rawName.isBlank() || "none".equalsIgnoreCase(rawName)) {
            return null;
        }
        return soundCache.computeIfAbsent(rawName, key -> {
            // 1. Try NamespacedKey lookup in Registry.SOUNDS (handles minecraft dot keys like "event.raid.horn")
            try {
                String lower = key.toLowerCase(Locale.ROOT);
                NamespacedKey nsKey = lower.contains(":")
                        ? NamespacedKey.fromString(lower)
                        : NamespacedKey.minecraft(lower);
                if (nsKey != null) {
                    Sound s = Registry.SOUNDS.get(nsKey);
                    if (s != null) return Optional.of(s);
                }
            } catch (Throwable ignored) {}

            // 2. Try static constant field lookup on org.bukkit.Sound (handles "EVENT_RAID_HORN", etc.)
            try {
                Field f = Sound.class.getField(key.toUpperCase(Locale.ROOT));
                Object val = f.get(null);
                if (val instanceof Sound s) {
                    return Optional.of(s);
                }
            } catch (Throwable ignored) {}

            return Optional.empty();
        }).orElse(null);
    }

    // ==================== WAR BOSSBARS ====================

    public void refreshWarBossBars() {
        tickWarBossBars();
    }

    public void clearSoundCache() {
        soundCache.clear();
    }

    private void tickWarBossBars() {
        if (!configService.isUiBossbarWar()) {
            clearAllBossBars();
            return;
        }

        blinkPhase = !blinkPhase;
        Collection<ClanWar> activeWars = warService.getActiveWars();
        Set<UUID> activeWarIds = new HashSet<>();
        long now = System.currentTimeMillis();

        for (ClanWar war : activeWars) {
            if (!war.isActive()) continue;
            activeWarIds.add(war.getId());

            Clan attacker = clanService.getClanById(war.getAttackerClanId());
            Clan defender = clanService.getClanById(war.getDefenderClanId());
            if (attacker == null || defender == null) continue;

            long remMillis = war.getRemainingMillis(now);
            float progress = war.getDurationMillis() > 0
                    ? Math.max(0.0f, Math.min(1.0f, (float) remMillis / war.getDurationMillis()))
                    : 0.0f;

            Component vanillaTitle = localizationService.getComponent("hud-war-bossbar",
                    "{ATK}", attacker.getTag(),
                    "{ATK_KILLS}", String.valueOf(war.getAttackerKills()),
                    "{DEF_KILLS}", String.valueOf(war.getDefenderKills()),
                    "{DEF}", defender.getTag(),
                    "{TIME}", ResupplyService.formatRemainingTime(remMillis));

            String rpRaw = localizationService.getRaw("hud-war-bossbar")
                    .replace("⚔", CustomModelIds.iconMini(CustomModelIds.ICON_WAR, "⚔", true));
            Component rpTitle = localizationService.parse(rpRaw
                    .replace("{ATK}", attacker.getTag())
                    .replace("{ATK_KILLS}", String.valueOf(war.getAttackerKills()))
                    .replace("{DEF_KILLS}", String.valueOf(war.getDefenderKills()))
                    .replace("{DEF}", defender.getTag())
                    .replace("{TIME}", ResupplyService.formatRemainingTime(remMillis)));

            BossBar.Color color = (remMillis <= 60_000L && blinkPhase)
                    ? BossBar.Color.YELLOW
                    : BossBar.Color.RED;

            BossBar vanillaBar = warBossBarsVanilla.computeIfAbsent(war.getId(),
                    id -> BossBar.bossBar(vanillaTitle, progress, color, BossBar.Overlay.NOTCHED_10));
            vanillaBar.name(vanillaTitle);
            vanillaBar.progress(progress);
            vanillaBar.color(color);

            BossBar rpBar = warBossBarsRp.computeIfAbsent(war.getId(),
                    id -> BossBar.bossBar(rpTitle, progress, color, BossBar.Overlay.NOTCHED_10));
            rpBar.name(rpTitle);
            rpBar.progress(progress);
            rpBar.color(color);

            // Split viewers between RP custom-font bar and vanilla Unicode bar
            Set<UUID> expectedAll = new HashSet<>();
            addOnlineMembers(attacker, expectedAll);
            addOnlineMembers(defender, expectedAll);

            Set<UUID> expectedRp = new HashSet<>();
            Set<UUID> expectedVanilla = new HashSet<>();
            for (UUID uid : expectedAll) {
                if (resourcePackService != null && resourcePackService.useCustomFontIcons(uid)) {
                    expectedRp.add(uid);
                } else {
                    expectedVanilla.add(uid);
                }
            }

            syncBossBarViewers(war.getId(), vanillaBar, warBossBarViewersVanilla, expectedVanilla);
            syncBossBarViewers(war.getId(), rpBar, warBossBarViewersRp, expectedRp);
        }

        // Remove bars for ended wars
        Set<UUID> allIds = new HashSet<>(warBossBarsVanilla.keySet());
        allIds.addAll(warBossBarsRp.keySet());
        for (UUID warId : allIds) {
            if (!activeWarIds.contains(warId)) {
                removeWarBossBar(warId);
            }
        }
    }

    private void syncBossBarViewers(UUID warId, BossBar bar, Map<UUID, Set<UUID>> viewerMap, Set<UUID> expected) {
        Set<UUID> current = viewerMap.computeIfAbsent(warId, id -> ConcurrentHashMap.newKeySet());
        for (UUID prev : new ArrayList<>(current)) {
            if (!expected.contains(prev)) {
                Player p = Bukkit.getPlayer(prev);
                if (p != null && p.isOnline()) p.hideBossBar(bar);
                current.remove(prev);
            }
        }
        for (UUID target : expected) {
            if (current.add(target)) {
                Player p = Bukkit.getPlayer(target);
                if (p != null && p.isOnline()) p.showBossBar(bar);
            }
        }
    }

    private void addOnlineMembers(Clan clan, Set<UUID> targetSet) {
        for (ClanMember m : clan.getMembers().values()) {
            if (isHudMuted(m.getUniqueId())) continue;
            Player p = Bukkit.getPlayer(m.getUniqueId());
            if (p != null && p.isOnline()) {
                targetSet.add(m.getUniqueId());
            }
        }
    }

    private void removeWarBossBar(UUID warId) {
        removeSingleBar(warId, warBossBarsVanilla, warBossBarViewersVanilla);
        removeSingleBar(warId, warBossBarsRp, warBossBarViewersRp);
    }

    private void removeSingleBar(UUID warId, Map<UUID, BossBar> bars, Map<UUID, Set<UUID>> viewerMap) {
        BossBar bar = bars.remove(warId);
        Set<UUID> viewers = viewerMap.remove(warId);
        if (bar != null && viewers != null) {
            for (UUID uuid : viewers) {
                Player p = Bukkit.getPlayer(uuid);
                if (p != null && p.isOnline()) {
                    p.hideBossBar(bar);
                }
            }
        }
    }

    private void hideAllBossBarsFor(Player player) {
        UUID id = player.getUniqueId();
        for (Map.Entry<UUID, BossBar> entry : warBossBarsVanilla.entrySet()) {
            Set<UUID> viewers = warBossBarViewersVanilla.get(entry.getKey());
            if (viewers != null && viewers.remove(id)) player.hideBossBar(entry.getValue());
        }
        for (Map.Entry<UUID, BossBar> entry : warBossBarsRp.entrySet()) {
            Set<UUID> viewers = warBossBarViewersRp.get(entry.getKey());
            if (viewers != null && viewers.remove(id)) player.hideBossBar(entry.getValue());
        }
    }

    private void clearAllBossBars() {
        Set<UUID> allIds = new HashSet<>(warBossBarsVanilla.keySet());
        allIds.addAll(warBossBarsRp.keySet());
        for (UUID warId : allIds) {
            removeWarBossBar(warId);
        }
    }

    // ==================== TERRITORY ACTIONBAR ====================

    public void handleTerritoryMove(Player player, Location to) {
        if (!configService.isUiActionbarTerritory() || isHudMuted(player.getUniqueId())) {
            return;
        }
        Clan currentClan = clanService.getClanAtLocation(to);
        UUID newId = currentClan != null ? currentClan.getId() : null;
        UUID prevId = lastTerritoryClan.get(player.getUniqueId());

        if (Objects.equals(prevId, newId)) {
            return;
        }

        if (newId == null) {
            lastTerritoryClan.remove(player.getUniqueId());
            if (prevId != null) {
                player.sendActionBar(localizationService.getComponent("hud-wilderness"));
            }
            return;
        }

        lastTerritoryClan.put(player.getUniqueId(), newId);
        Clan playerClan = clanService.getClanByPlayer(player.getUniqueId());

        Component bar;
        if (playerClan != null && playerClan.getId().equals(currentClan.getId())) {
            bar = localizationService.getComponent("hud-territory-own",
                    "{TAG}", currentClan.getTag(), "{CLAN}", currentClan.getName());
        } else {
            boolean atWar = false;
            if (playerClan != null) {
                ClanWar war = warService.getActiveWar(playerClan.getId());
                atWar = war != null && war.involvesClan(currentClan.getId());
            }
            String key = atWar ? "hud-territory-war" : "hud-territory-neutral";
            bar = localizationService.getComponent(key,
                    "{TAG}", currentClan.getTag(), "{CLAN}", currentClan.getName());
        }

        player.sendActionBar(bar);
        playSound(player, "territory-enter");
    }

    // ==================== WAR EVENTS ====================

    public void onWarStarted(Clan attacker, Clan defender, ClanWar war) {
        tickWarBossBars();

        Component title = localizationService.getComponent("hud-war-title-start");
        Component subtitle = localizationService.getComponent("hud-war-subtitle-start",
                "{ATTACKER}", attacker.getName(), "{DEFENDER}", defender.getName());

        notifyClanMembers(attacker, title, subtitle, "war-start");
        notifyClanMembers(defender, title, subtitle, "war-start");
    }

    public void onWarKill(Player killer, Player victim, ClanWar war) {
        if (killer != null && killer.isOnline() && !isHudMuted(killer.getUniqueId())) {
            killer.sendActionBar(localizationService.getComponent("hud-war-kill-actionbar",
                    "{VICTIM}", victim.getName(),
                    "{ATK_KILLS}", String.valueOf(war.getAttackerKills()),
                    "{DEF_KILLS}", String.valueOf(war.getDefenderKills())));
            playSound(killer, "war-kill");
        }
        tickWarBossBars();
    }

    public void onWarEnded(Clan attacker, Clan defender, Clan winner, ClanWar war) {
        removeWarBossBar(war.getId());

        String winnerName = winner != null ? winner.getName() : localizationService.getRaw("war-draw");
        Component subtitle = localizationService.getComponent("hud-war-subtitle-end",
                "{CLAN1}", attacker.getName(), "{CLAN2}", defender.getName(), "{WINNER}", winnerName);

        if (winner == null) {
            Component drawTitle = localizationService.getComponent("hud-war-title-draw");
            notifyClanMembers(attacker, drawTitle, subtitle, "war-end");
            notifyClanMembers(defender, drawTitle, subtitle, "war-end");
        } else {
            Clan loser = winner.getId().equals(attacker.getId()) ? defender : attacker;
            notifyClanMembers(winner, localizationService.getComponent("hud-war-title-win"), subtitle, "war-end");
            notifyClanMembers(loser, localizationService.getComponent("hud-war-title-loss"), subtitle, "war-defeat");
        }
    }

    // ==================== TELEPORT WARMUP ====================

    public void onTeleportTick(Player player, int remainingSeconds, int totalSeconds) {
        if (player == null || !player.isOnline()) return;
        double ratio = totalSeconds > 0 ? (double) (totalSeconds - remainingSeconds) / totalSeconds : 1.0;
        if (!isHudMuted(player.getUniqueId())) {
            Component barComp = localizationService.parse(Bars.miniBar(ratio, 10));
            Component actionBar = localizationService.getComponent("hud-tp-actionbar",
                    Placeholder.unparsed("seconds", String.valueOf(remainingSeconds)),
                    Placeholder.component("bar", barComp));
            player.sendActionBar(actionBar);
        }
        playSound(player, "tp-tick", 0.9f + (float) (ratio * 0.6));

        if (configService.isUiParticlesEnabled()) {
            Location center = player.getLocation().add(0, 0.4, 0);
            int points = Math.max(6, (int) Math.round(14 * configService.getUiParticleDensity()));
            for (int i = 0; i < points; i++) {
                double angle = (2.0 * Math.PI * i) / points;
                double px = center.getX() + Math.cos(angle) * 0.9;
                double pz = center.getZ() + Math.sin(angle) * 0.9;
                player.spawnParticle(Particle.PORTAL, px, center.getY(), pz, 1, 0, 0.2, 0, 0.05);
            }
        }
    }

    public void onTeleportSuccess(Player player) {
        if (player == null || !player.isOnline()) return;
        playSound(player, "tp-done");
        if (!isHudMuted(player.getUniqueId())) {
            Component barComp = localizationService.parse(Bars.miniBar(1.0, 10));
            Component completeBar = localizationService.getComponent("hud-tp-complete-actionbar",
                    Placeholder.component("bar", barComp));
            player.sendActionBar(completeBar);
            // Re-send 2 ticks later so crossing into the clan chunk on arrival does not instantly overwrite the 100% bar
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && !isHudMuted(player.getUniqueId())) {
                    player.sendActionBar(completeBar);
                }
            }, 2L);
        }
    }

    // ==================== MAINTENANCE, LEVEL & DRAGON EGG ====================

    public void onUpkeepWarningSoon(Clan clan, long remainingMillis) {
        String timeStr = ResupplyService.formatRemainingTime(remainingMillis);
        for (ClanMember m : clan.getMembers().values()) {
            Player p = Bukkit.getPlayer(m.getUniqueId());
            if (p != null && p.isOnline()) {
                localizationService.sendMessage(p, "resupply-warning-soon", "{TIME}", timeStr);
                playSound(p, "upkeep-warn");
            }
        }
    }

    public void onUpkeepExpired(Clan clan) {
        Component title = localizationService.getComponent("hud-upkeep-expired-title");
        Component subtitle = localizationService.getComponent("hud-upkeep-expired-subtitle");
        notifyClanMembers(clan, title, subtitle, "upkeep-warn");
    }

    public void onClanLevelUp(Clan clan, int newLevel, int newRadius) {
        Component title = localizationService.getComponent("hud-levelup-title", "{LEVEL}", String.valueOf(newLevel));
        Component subtitle = localizationService.getComponent("hud-levelup-subtitle", "{RADIUS}", String.valueOf(newRadius));
        notifyClanMembers(clan, title, subtitle, "level-up");

        // Celebratory harmless firework above the Clan Chest
        if (configService.isUiParticlesEnabled() && clan.getTerritory() != null) {
            Territory t = clan.getTerritory();
            World world = Bukkit.getWorld(t.getWorld());
            if (world != null && world.isChunkLoaded(Math.floorDiv(t.getCenterX(), 16), Math.floorDiv(t.getCenterZ(), 16))) {
                Location fwLoc = new Location(world, t.getCenterX() + 0.5, t.getCenterY() + 1.5, t.getCenterZ() + 0.5);
                Firework fw = world.spawn(fwLoc, Firework.class);
                fw.getPersistentDataContainer().set(cosmeticFireworkKey, PersistentDataType.BYTE, (byte) 1);
                FireworkMeta meta = fw.getFireworkMeta();
                meta.addEffect(FireworkEffect.builder()
                        .with(FireworkEffect.Type.STAR)
                        .withColor(Color.fromRGB(Theme.clanColorRgb(clan.getTag())), Color.fromRGB(0x9BE15D))
                        .withFade(Color.fromRGB(0xC0582B))
                        .trail(true)
                        .build());
                meta.setPower(1);
                fw.setFireworkMeta(meta);
            }
        }
    }

    public void onDragonEggPlaced(Clan clan) {
        Component title = localizationService.getComponent("hud-dragon-title-placed");
        Component subtitle = localizationService.getComponent("hud-dragon-subtitle-placed", "{CLAN}", clan.getName());
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!isHudMuted(p.getUniqueId()) && configService.isUiTitles()) {
                p.showTitle(Title.title(title, subtitle, DEFAULT_TITLE_TIMES));
            }
            playSound(p, "dragon-egg");
        }
    }

    public void onDragonEggRemoved(Clan clan) {
        Component title = localizationService.getComponent("hud-dragon-title-removed");
        Component subtitle = localizationService.getComponent("hud-dragon-subtitle-removed", "{CLAN}", clan.getName());
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!isHudMuted(p.getUniqueId()) && configService.isUiTitles()) {
                p.showTitle(Title.title(title, subtitle, DEFAULT_TITLE_TIMES));
            }
            playSound(p, "dragon-egg");
        }
    }

    public void onStructureDiscovered(Player player, String structureDisplayName) {
        if (player == null || !player.isOnline() || isHudMuted(player.getUniqueId())) return;
        String raw = localizationService.getRaw("hud-structure-discovered");
        if (resourcePackService != null && resourcePackService.useCustomFontIcons(player.getUniqueId())) {
            raw = raw.replace("☢", CustomModelIds.iconMini(CustomModelIds.ICON_RAD, "☢", true));
        }
        Component bar = localizationService.parse(raw.replace("{STRUCTURE}", "<structure>"),
                Placeholder.unparsed("structure", structureDisplayName));
        player.sendActionBar(bar);
        playSound(player, "territory-enter", 0.9f);
    }

    private void notifyClanMembers(Clan clan, Component title, Component subtitle, String soundKey) {
        for (ClanMember m : clan.getMembers().values()) {
            Player p = Bukkit.getPlayer(m.getUniqueId());
            if (p != null && p.isOnline()) {
                if (configService.isUiTitles() && !isHudMuted(p.getUniqueId())) {
                    p.showTitle(Title.title(title, subtitle, DEFAULT_TITLE_TIMES));
                }
                playSound(p, soundKey);
            }
        }
    }

    @EventHandler
    public void onCosmeticFireworkDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Firework fw
                && fw.getPersistentDataContainer().has(cosmeticFireworkKey, PersistentDataType.BYTE)) {
            event.setCancelled(true);
        }
    }
}
