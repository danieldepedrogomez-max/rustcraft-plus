package com.rustcraft.ui;

import com.rustcraft.domain.model.StructureCategory;
import com.rustcraft.domain.model.StructureInstance;
import com.rustcraft.domain.model.StructureType;
import com.rustcraft.service.LocalizationService;
import com.rustcraft.service.StructureService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Renders giant floating TextDisplay titles above:
 * - Spawn / Outpost landmarks (configurable in floating-titles.yml)
 * - Unique Block 2 Monuments (with live loot / refill countdown)
 * - Block 1 Small Structures (discreet scale + live loot / refill countdown)
 *
 * All entities are non-persistent (setPersistent(false)), never force-load chunks,
 * and are cleaned up automatically on chunk unload, reload, and shutdown.
 */
public class FloatingTitleService implements Listener {
    private static final Color TRANSPARENT_BG = Color.fromARGB(0, 0, 0, 0);

    public record SpawnTitleConfig(
            String id,
            boolean enabled,
            String world,
            double x,
            double y,
            double z,
            String title,
            String subtitle,
            float titleScale,
            float subtitleScale,
            float viewRange,
            Display.Billboard billboard
    ) {}

    public record StructureStyle(String title, String subtitle, boolean pvpEnabled) {}

    private static final class TitlePair {
        TextDisplay titleDisplay;
        TextDisplay subtitleDisplay;
        String worldName;
        int chunkX;
        int chunkZ;

        void remove() {
            if (titleDisplay != null && titleDisplay.isValid()) {
                titleDisplay.remove();
            }
            if (subtitleDisplay != null && subtitleDisplay.isValid()) {
                subtitleDisplay.remove();
            }
            titleDisplay = null;
            subtitleDisplay = null;
        }

        boolean isTitleValid() {
            return titleDisplay != null && titleDisplay.isValid();
        }

        boolean isSubtitleValid() {
            return subtitleDisplay != null && subtitleDisplay.isValid();
        }
    }

    private final JavaPlugin plugin;
    private final LocalizationService localizationService;
    private final StructureService structureService;
    private final NamespacedKey titleTagKey;

    private File file;
    private YamlConfiguration yaml;

    private boolean enabled = true;
    private int refreshIntervalSeconds = 5;

    private String fmtLootReady = "<color:#4ADE80>✔ Loot disponible</color>";
    private String fmtLootActiveTimer = "<color:#4ADE80>✔ Loot activo</color> <gray>·</gray> <color:#FACC15>⏳ Refill en {TIME}</color>";
    private String fmtRefillCountdown = "<color:#FACC15>⏳ Refill en {TIME}</color>";

    // Spawn config
    private boolean spawnEnabled = true;
    private final LinkedHashMap<String, SpawnTitleConfig> spawnEntries = new LinkedHashMap<>();

    // Monuments config
    private boolean monumentsEnabled = true;
    private float monumentTitleScale = 4.5f;
    private float monumentSubtitleScale = 1.6f;
    private double monumentHeightAboveMaxY = 8.0;
    private float monumentViewRange = 2.5f;
    private Display.Billboard monumentBillboard = Display.Billboard.VERTICAL;
    private boolean monumentShowFlavor = true;
    private final Map<String, StructureStyle> monumentStyles = new HashMap<>();

    // Small structures config
    private boolean smallEnabled = true;
    private float smallTitleScale = 2.2f;
    private float smallSubtitleScale = 1.05f;
    private double smallHeightAboveMaxY = 4.5;
    private float smallViewRange = 1.0f;
    private Display.Billboard smallBillboard = Display.Billboard.VERTICAL;
    private boolean smallShowFlavor = false;
    private final Map<String, StructureStyle> smallStyles = new HashMap<>();

    // Live non-persistent entities
    private final Map<String, TitlePair> spawnDisplays = new ConcurrentHashMap<>();
    private final Map<Long, TitlePair> structureDisplays = new ConcurrentHashMap<>();
    private final Map<String, Long> monumentPrimaryId = new ConcurrentHashMap<>();

    private BukkitTask refreshTask;

    public FloatingTitleService(JavaPlugin plugin, LocalizationService localizationService, StructureService structureService) {
        this.plugin = plugin;
        this.localizationService = localizationService;
        this.structureService = structureService;
        this.titleTagKey = new NamespacedKey(plugin, "floating_title");
        loadConfig();
    }

    public void loadConfig() {
        if (plugin == null) return;
        this.file = new File(plugin.getDataFolder(), "floating-titles.yml");
        if (!file.exists()) {
            plugin.saveResource("floating-titles.yml", false);
        }
        this.yaml = YamlConfiguration.loadConfiguration(file);

        this.enabled = yaml.getBoolean("enabled", true);
        this.refreshIntervalSeconds = Math.max(1, yaml.getInt("refresh-interval-seconds", 5));

        this.fmtLootReady = yaml.getString("status-format.loot-ready",
                "<color:#4ADE80>✔ Loot disponible</color>");
        this.fmtLootActiveTimer = yaml.getString("status-format.loot-active-with-timer",
                "<color:#4ADE80>✔ Loot activo</color> <gray>·</gray> <color:#FACC15>⏳ Refill en {TIME}</color>");
        this.fmtRefillCountdown = yaml.getString("status-format.refill-countdown",
                "<color:#FACC15>⏳ Refill en {TIME}</color>");

        // Spawn
        this.spawnEnabled = yaml.getBoolean("spawn.enabled", true);
        spawnEntries.clear();
        ConfigurationSection spawnSec = yaml.getConfigurationSection("spawn.entries");
        if (spawnSec != null) {
            for (String id : spawnSec.getKeys(false)) {
                ConfigurationSection s = spawnSec.getConfigurationSection(id);
                if (s == null) continue;
                spawnEntries.put(id, new SpawnTitleConfig(
                        id,
                        s.getBoolean("enabled", true),
                        s.getString("world", "world"),
                        s.getDouble("x", 0.5),
                        s.getDouble("y", 80.0),
                        s.getDouble("z", 0.5),
                        s.getString("title", id.toUpperCase(Locale.ROOT)),
                        s.getString("subtitle", ""),
                        (float) Math.max(0.25, s.getDouble("title-scale", 3.0)),
                        (float) Math.max(0.25, s.getDouble("subtitle-scale", 1.2)),
                        (float) Math.max(0.2, s.getDouble("view-range", 1.5)),
                        parseBillboard(s.getString("billboard", "VERTICAL"))
                ));
            }
        }

        // Monuments
        this.monumentsEnabled = yaml.getBoolean("monuments.enabled", true);
        this.monumentTitleScale = (float) Math.max(0.5, yaml.getDouble("monuments.title-scale", 4.5));
        this.monumentSubtitleScale = (float) Math.max(0.25, yaml.getDouble("monuments.subtitle-scale", 1.6));
        this.monumentHeightAboveMaxY = yaml.getDouble("monuments.height-above-max-y", 8.0);
        this.monumentViewRange = (float) Math.max(0.2, yaml.getDouble("monuments.view-range", 2.5));
        this.monumentBillboard = parseBillboard(yaml.getString("monuments.billboard", "VERTICAL"));
        this.monumentShowFlavor = yaml.getBoolean("monuments.show-flavor-subtitle", true);
        loadStyles(yaml.getConfigurationSection("monuments.styles"), monumentStyles);

        // Small structures
        this.smallEnabled = yaml.getBoolean("small-structures.enabled", true);
        this.smallTitleScale = (float) Math.max(0.5, yaml.getDouble("small-structures.title-scale", 2.2));
        this.smallSubtitleScale = (float) Math.max(0.25, yaml.getDouble("small-structures.subtitle-scale", 1.05));
        this.smallHeightAboveMaxY = yaml.getDouble("small-structures.height-above-max-y", 4.5);
        this.smallViewRange = (float) Math.max(0.2, yaml.getDouble("small-structures.view-range", 1.0));
        this.smallBillboard = parseBillboard(yaml.getString("small-structures.billboard", "VERTICAL"));
        this.smallShowFlavor = yaml.getBoolean("small-structures.show-flavor-subtitle", false);
        loadStyles(yaml.getConfigurationSection("small-structures.styles"), smallStyles);
    }

    private void loadStyles(ConfigurationSection sec, Map<String, StructureStyle> target) {
        target.clear();
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(key);
            if (s == null) continue;
            target.put(key.toLowerCase(Locale.ROOT), new StructureStyle(
                    s.getString("title", ""),
                    s.getString("subtitle", ""),
                    s.getBoolean("pvp-enabled", true)
            ));
        }
    }

    public void start() {
        stop();
        if (!enabled) return;
        long periodTicks = refreshIntervalSeconds * 20L;
        this.refreshTask = Bukkit.getScheduler().runTaskTimer(plugin, this::refreshAllLoaded, 30L, periodTicks);
    }

    public void stop() {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }
        clearAll();
    }

    public void reload() {
        stop();
        loadConfig();
        start();
    }

    public void clearAll() {
        for (TitlePair pair : spawnDisplays.values()) {
            pair.remove();
        }
        spawnDisplays.clear();
        for (TitlePair pair : structureDisplays.values()) {
            pair.remove();
        }
        structureDisplays.clear();
        monumentPrimaryId.clear();
    }

    /**
     * Toggles one category ('global', 'spawn', 'monuments', 'small') and saves to floating-titles.yml.
     */
    public boolean toggleSection(String section) {
        if (yaml == null || file == null) loadConfig();
        boolean newState;
        switch (section.toLowerCase(Locale.ROOT)) {
            case "global", "all" -> {
                enabled = !enabled;
                yaml.set("enabled", enabled);
                newState = enabled;
            }
            case "spawn", "outpost" -> {
                spawnEnabled = !spawnEnabled;
                yaml.set("spawn.enabled", spawnEnabled);
                newState = spawnEnabled;
            }
            case "monuments", "monumentos" -> {
                monumentsEnabled = !monumentsEnabled;
                yaml.set("monuments.enabled", monumentsEnabled);
                newState = monumentsEnabled;
            }
            case "small", "pequenas", "structures" -> {
                smallEnabled = !smallEnabled;
                yaml.set("small-structures.enabled", smallEnabled);
                newState = smallEnabled;
            }
            default -> {
                return false;
            }
        }
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("[FloatingTitles] Could not save floating-titles.yml: " + e.getMessage());
        }
        stop();
        if (enabled) {
            start();
            refreshAllLoaded();
        }
        return newState;
    }

    // ==================== REFRESH LOOP ====================

    public void refreshAllLoaded() {
        if (!enabled) {
            clearAll();
            return;
        }
        refreshSpawnTitles();
        refreshStructureTitles();
    }

    private void refreshSpawnTitles() {
        if (!spawnEnabled) {
            if (!spawnDisplays.isEmpty()) {
                for (TitlePair p : spawnDisplays.values()) p.remove();
                spawnDisplays.clear();
            }
            return;
        }

        Set<String> activeIds = new HashSet<>();
        for (SpawnTitleConfig cfg : spawnEntries.values()) {
            if (!cfg.enabled()) continue;
            activeIds.add(cfg.id());

            World world = Bukkit.getWorld(cfg.world());
            if (world == null) continue;
            int cx = Math.floorDiv((int) Math.floor(cfg.x()), 16);
            int cz = Math.floorDiv((int) Math.floor(cfg.z()), 16);
            if (!world.isChunkLoaded(cx, cz)) {
                TitlePair old = spawnDisplays.remove(cfg.id());
                if (old != null) old.remove();
                continue;
            }

            boolean hasSubtitle = cfg.subtitle() != null && !cfg.subtitle().isBlank();
            Location titleLoc = new Location(world, cfg.x(), cfg.y(), cfg.z());
            Location subLoc = hasSubtitle
                    ? new Location(world, cfg.x(), cfg.y() - computeSubtitleOffset(1, cfg.subtitleScale()), cfg.z())
                    : null;

            TitlePair pair = spawnDisplays.computeIfAbsent(cfg.id(), k -> new TitlePair());
            pair.worldName = world.getName();
            pair.chunkX = cx;
            pair.chunkZ = cz;

            pair.titleDisplay = ensureDisplay(pair.titleDisplay, titleLoc, cfg.titleScale(), cfg.viewRange(), cfg.billboard());
            pair.titleDisplay.text(localizationService.parse(cfg.title()));

            if (hasSubtitle && subLoc != null) {
                pair.subtitleDisplay = ensureDisplay(pair.subtitleDisplay, subLoc, cfg.subtitleScale(), cfg.viewRange(), cfg.billboard());
                pair.subtitleDisplay.text(localizationService.parse(cfg.subtitle()));
            } else if (pair.subtitleDisplay != null) {
                if (pair.subtitleDisplay.isValid()) pair.subtitleDisplay.remove();
                pair.subtitleDisplay = null;
            }
        }

        // Remove stale spawn displays whose config was disabled/removed
        Iterator<Map.Entry<String, TitlePair>> it = spawnDisplays.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, TitlePair> e = it.next();
            if (!activeIds.contains(e.getKey())) {
                e.getValue().remove();
                it.remove();
            }
        }
    }

    private void refreshStructureTitles() {
        if (structureService == null) return;
        if (!monumentsEnabled && !smallEnabled) {
            if (!structureDisplays.isEmpty()) {
                for (TitlePair p : structureDisplays.values()) p.remove();
                structureDisplays.clear();
            }
            return;
        }

        List<StructureInstance> instances = structureService.getStructureInstances();
        Set<Long> validIds = new HashSet<>(instances.size());

        // Group monuments by (world, type) so multi-part monuments (e.g. ruined_city nw/ne/sw/se)
        // render a single centered title covering the combined bounding box.
        Map<String, List<StructureInstance>> monumentGroups = new LinkedHashMap<>();

        for (StructureInstance inst : instances) {
            boolean isMonument = inst.category() == StructureCategory.MONUMENT;
            if (isMonument && !monumentsEnabled) continue;
            if (!isMonument && !smallEnabled) continue;

            if (isMonument) {
                String gKey = monumentGroupKey(inst);
                monumentGroups.computeIfAbsent(gKey, k -> new ArrayList<>()).add(inst);
            } else {
                validIds.add(inst.id());
                updateStructureTitle(inst);
            }
        }

        monumentPrimaryId.clear();
        for (Map.Entry<String, List<StructureInstance>> entry : monumentGroups.entrySet()) {
            List<StructureInstance> group = entry.getValue();
            if (group.isEmpty()) continue;
            long primaryId = group.stream().mapToLong(StructureInstance::id).min().orElse(group.get(0).id());
            monumentPrimaryId.put(entry.getKey(), primaryId);
            validIds.add(primaryId);
            updateMonumentGroupTitle(primaryId, group);
        }

        // Clean up displays for structures that were undone/removed or whose category was disabled
        Iterator<Map.Entry<Long, TitlePair>> it = structureDisplays.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, TitlePair> e = it.next();
            if (!validIds.contains(e.getKey())) {
                e.getValue().remove();
                it.remove();
            }
        }
    }

    private static String monumentGroupKey(StructureInstance inst) {
        String w = inst.world() != null ? inst.world().toLowerCase(Locale.ROOT) : "";
        String t = inst.type() != null ? inst.type().toLowerCase(Locale.ROOT) : "";
        return w + ":" + t;
    }

    private void updateMonumentGroupTitle(long primaryId, List<StructureInstance> group) {
        if (!enabled || !monumentsEnabled || group == null || group.isEmpty() || structureService == null) return;
        StructureInstance first = group.get(0);
        World world = Bukkit.getWorld(first.world());
        if (world == null) return;

        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (StructureInstance inst : group) {
            minX = Math.min(minX, inst.minX());
            maxX = Math.max(maxX, inst.maxX());
            minZ = Math.min(minZ, inst.minZ());
            maxZ = Math.max(maxZ, inst.maxZ());
            maxY = Math.max(maxY, Math.max(inst.maxY(), inst.y()));
        }

        double centerX = (minX + maxX) / 2.0 + 0.5;
        double centerZ = (minZ + maxZ) / 2.0 + 0.5;
        int cx = Math.floorDiv((int) Math.floor(centerX), 16);
        int cz = Math.floorDiv((int) Math.floor(centerZ), 16);

        if (!world.isChunkLoaded(cx, cz)) {
            TitlePair old = structureDisplays.remove(primaryId);
            if (old != null) old.remove();
            return;
        }

        // Remove any stray per-quadrant displays from earlier reloads
        for (StructureInstance inst : group) {
            if (inst.id() != primaryId) {
                TitlePair stray = structureDisplays.remove(inst.id());
                if (stray != null) stray.remove();
            }
        }

        double baseY = maxY + monumentHeightAboveMaxY;
        Location titleLoc = new Location(world, centerX, baseY, centerZ);

        String typeKey = first.type() != null ? first.type().toLowerCase(Locale.ROOT) : "";
        StructureType parsedType = StructureType.parse(first.type());
        StructureStyle style = monumentStyles.get(typeKey);

        String rawTitle;
        if (style != null && style.title() != null && !style.title().isBlank()) {
            rawTitle = style.title();
        } else {
            String fallbackName = parsedType != null ? parsedType.getDisplayName().toUpperCase(Locale.ROOT) : typeKey.toUpperCase(Locale.ROOT);
            rawTitle = "<color:#EF4444><bold>" + fallbackName + "</bold></color>";
        }

        // Aggregate loot status across all parts of the monument
        boolean anyCycleActive = false;
        boolean anyActiveLoot = false;
        long maxRemaining = 0L;
        for (StructureInstance inst : group) {
            StructureService.StructureLootStatus st = structureService.getStructureLootStatus(inst);
            if (st.cycleActive()) {
                anyCycleActive = true;
                maxRemaining = Math.max(maxRemaining, st.remainingMillis());
            }
            if (st.hasActiveLoot()) {
                anyActiveLoot = true;
            }
        }
        boolean pvpOn = style == null || style.pvpEnabled();
        String statusLine = formatLootStatusLine(
                new StructureService.StructureLootStatus(anyCycleActive, anyActiveLoot, maxRemaining),
                pvpOn
        );
        String flavor = (monumentShowFlavor && style != null && style.subtitle() != null && !style.subtitle().isBlank())
                ? style.subtitle()
                : "";

        int subLines = flavor.isEmpty() ? 1 : 2;
        String rawSubtitle = flavor.isEmpty() ? statusLine : (flavor + "\n" + statusLine);
        Location subLoc = new Location(world, centerX, baseY - computeSubtitleOffset(subLines, monumentSubtitleScale), centerZ);

        TitlePair pair = structureDisplays.computeIfAbsent(primaryId, k -> new TitlePair());
        pair.worldName = world.getName();
        pair.chunkX = cx;
        pair.chunkZ = cz;

        pair.titleDisplay = ensureDisplay(pair.titleDisplay, titleLoc, monumentTitleScale, monumentViewRange, monumentBillboard);
        pair.titleDisplay.text(localizationService.parse(rawTitle));

        pair.subtitleDisplay = ensureDisplay(pair.subtitleDisplay, subLoc, monumentSubtitleScale, monumentViewRange, monumentBillboard);
        pair.subtitleDisplay.text(localizationService.parse(rawSubtitle));
    }

    /**
     * Updates (or spawns) the floating title for a single structure if its center chunk is loaded.
     * For multi-part monuments (e.g. ruined_city), delegates to the combined group title.
     * Safe to call immediately after a player opens a loot chest or an admin pastes a structure.
     */
    public void updateStructureTitle(StructureInstance inst) {
        if (!enabled || inst == null || structureService == null) return;
        boolean isMonument = inst.category() == StructureCategory.MONUMENT;
        if (isMonument) {
            if (!monumentsEnabled) return;
            String gKey = monumentGroupKey(inst);
            List<StructureInstance> group = new ArrayList<>();
            for (StructureInstance other : structureService.getStructureInstances()) {
                if (other.category() == StructureCategory.MONUMENT && gKey.equals(monumentGroupKey(other))) {
                    group.add(other);
                }
            }
            if (group.isEmpty()) return;
            long primaryId = group.stream().mapToLong(StructureInstance::id).min().orElse(group.get(0).id());
            monumentPrimaryId.put(gKey, primaryId);
            updateMonumentGroupTitle(primaryId, group);
            return;
        }
        if (!smallEnabled) return;

        World world = Bukkit.getWorld(inst.world());
        if (world == null) return;

        double centerX = (inst.minX() + inst.maxX()) / 2.0 + 0.5;
        double centerZ = (inst.minZ() + inst.maxZ()) / 2.0 + 0.5;
        int cx = Math.floorDiv((int) Math.floor(centerX), 16);
        int cz = Math.floorDiv((int) Math.floor(centerZ), 16);

        if (!world.isChunkLoaded(cx, cz)) {
            TitlePair old = structureDisplays.remove(inst.id());
            if (old != null) old.remove();
            return;
        }

        float titleScale = isMonument ? monumentTitleScale : smallTitleScale;
        float subScale = isMonument ? monumentSubtitleScale : smallSubtitleScale;
        double heightAbove = isMonument ? monumentHeightAboveMaxY : smallHeightAboveMaxY;
        float viewRange = isMonument ? monumentViewRange : smallViewRange;
        Display.Billboard billboard = isMonument ? monumentBillboard : smallBillboard;
        boolean showFlavor = isMonument ? monumentShowFlavor : smallShowFlavor;

        double baseY = Math.max(inst.maxY(), inst.y()) + heightAbove;
        Location titleLoc = new Location(world, centerX, baseY, centerZ);

        String typeKey = inst.type() != null ? inst.type().toLowerCase(Locale.ROOT) : "";
        StructureType parsedType = StructureType.parse(inst.type());
        StructureStyle style = isMonument ? monumentStyles.get(typeKey) : smallStyles.get(typeKey);

        String rawTitle;
        if (style != null && style.title() != null && !style.title().isBlank()) {
            rawTitle = style.title();
        } else {
            String fallbackName = parsedType != null ? parsedType.getDisplayName().toUpperCase(Locale.ROOT) : typeKey.toUpperCase(Locale.ROOT);
            rawTitle = (isMonument ? "<color:#EF4444><bold>" : "<color:#FACC15><bold>") + fallbackName + "</bold></color>";
        }

        boolean pvpOn = style == null || style.pvpEnabled();
        String statusLine = formatLootStatusLine(structureService.getStructureLootStatus(inst), pvpOn);
        String flavor = (showFlavor && style != null && style.subtitle() != null && !style.subtitle().isBlank())
                ? style.subtitle()
                : "";

        int subLines = flavor.isEmpty() ? 1 : 2;
        String rawSubtitle = flavor.isEmpty() ? statusLine : (flavor + "\n" + statusLine);
        Location subLoc = new Location(world, centerX, baseY - computeSubtitleOffset(subLines, subScale), centerZ);

        TitlePair pair = structureDisplays.computeIfAbsent(inst.id(), k -> new TitlePair());
        pair.worldName = world.getName();
        pair.chunkX = cx;
        pair.chunkZ = cz;

        pair.titleDisplay = ensureDisplay(pair.titleDisplay, titleLoc, titleScale, viewRange, billboard);
        pair.titleDisplay.text(localizationService.parse(rawTitle));

        pair.subtitleDisplay = ensureDisplay(pair.subtitleDisplay, subLoc, subScale, viewRange, billboard);
        pair.subtitleDisplay.text(localizationService.parse(rawSubtitle));
    }

    public void removeStructureTitle(long structureId) {
        TitlePair pair = structureDisplays.remove(structureId);
        if (pair != null) pair.remove();
    }

    private String formatLootStatusLine(StructureService.StructureLootStatus status, boolean pvpEnabled) {
        String raw;
        if (status == null || !status.cycleActive()) {
            raw = fmtLootReady;
        } else {
            String formattedTime = formatCountdown(status.remainingMillis());
            if (status.hasActiveLoot()) {
                raw = fmtLootActiveTimer.replace("{TIME}", formattedTime);
            } else {
                raw = fmtRefillCountdown.replace("{TIME}", formattedTime);
            }
        }
        if (!pvpEnabled) {
            raw = raw.replace("<color:#4ADE80>✔ PvP activo</color>", "<color:#EF4444>✖ PvP desactivado</color>")
                     .replace("✔ PvP activo", "✖ PvP desactivado")
                     .replace("PvP activo", "PvP desactivado");
        }
        return raw;
    }

    public static String formatCountdown(long remainingMillis) {
        long totalSeconds = Math.max(0L, (remainingMillis + 999L) / 1000L);
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0) {
            return String.format("%dh %02dm %02ds", hours, minutes, seconds);
        }
        return String.format("%02d:%02d", minutes, seconds);
    }

    // ==================== ENTITY HELPERS ====================

    private TextDisplay ensureDisplay(TextDisplay existing, Location loc, float scale, float viewRange, Display.Billboard billboard) {
        if (existing != null && existing.isValid()
                && existing.getWorld().equals(loc.getWorld())
                && existing.getLocation().distanceSquared(loc) <= 0.04) {
            return existing;
        }
        if (existing != null && existing.isValid()) {
            existing.remove();
        }
        return loc.getWorld().spawn(loc, TextDisplay.class, td -> {
            td.setPersistent(false);
            td.setBillboard(billboard);
            td.setShadowed(true);
            td.setSeeThrough(false);
            td.setBackgroundColor(TRANSPARENT_BG);
            td.setAlignment(TextDisplay.TextAlignment.CENTER);
            td.setLineWidth(400);
            td.setViewRange(viewRange);
            td.setBrightness(new Display.Brightness(15, 15));
            td.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f),
                    new AxisAngle4f(0f, 0f, 1f, 0f),
                    new Vector3f(scale, scale, scale),
                    new AxisAngle4f(0f, 0f, 1f, 0f)
            ));
            td.getPersistentDataContainer().set(titleTagKey, PersistentDataType.BYTE, (byte) 1);
        });
    }

    private static double computeSubtitleOffset(int subtitleLines, float subtitleScale) {
        return (subtitleLines * 0.28 * subtitleScale) + 0.18;
    }

    private static Display.Billboard parseBillboard(String raw) {
        if (raw == null || raw.isBlank()) return Display.Billboard.VERTICAL;
        try {
            return Display.Billboard.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Display.Billboard.VERTICAL;
        }
    }

    // ==================== CHUNK LIFECYCLE ====================

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        if (!enabled) return;
        String wName = event.getWorld().getName();
        int cx = event.getChunk().getX();
        int cz = event.getChunk().getZ();

        // Spawn titles in this chunk
        if (spawnEnabled) {
            for (SpawnTitleConfig cfg : spawnEntries.values()) {
                if (!cfg.enabled() || !cfg.world().equalsIgnoreCase(wName)) continue;
                int tx = Math.floorDiv((int) Math.floor(cfg.x()), 16);
                int tz = Math.floorDiv((int) Math.floor(cfg.z()), 16);
                if (tx == cx && tz == cz) {
                    Bukkit.getScheduler().runTaskLater(plugin, this::refreshSpawnTitles, 2L);
                    break;
                }
            }
        }

        // Structure titles centered in this chunk
        if (structureService != null && (monumentsEnabled || smallEnabled)) {
            for (StructureInstance inst : structureService.getStructureInstances()) {
                if (!inst.world().equalsIgnoreCase(wName)) continue;
                double centerX = (inst.minX() + inst.maxX()) / 2.0 + 0.5;
                double centerZ = (inst.minZ() + inst.maxZ()) / 2.0 + 0.5;
                if (Math.floorDiv((int) Math.floor(centerX), 16) == cx
                        && Math.floorDiv((int) Math.floor(centerZ), 16) == cz) {
                    final StructureInstance target = inst;
                    Bukkit.getScheduler().runTaskLater(plugin, () -> updateStructureTitle(target), 2L);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        String wName = event.getWorld().getName();
        int cx = event.getChunk().getX();
        int cz = event.getChunk().getZ();

        spawnDisplays.entrySet().removeIf(e -> {
            TitlePair p = e.getValue();
            if (p.chunkX == cx && p.chunkZ == cz && wName.equalsIgnoreCase(p.worldName)) {
                p.remove();
                return true;
            }
            return false;
        });

        structureDisplays.entrySet().removeIf(e -> {
            TitlePair p = e.getValue();
            if (p.chunkX == cx && p.chunkZ == cz && wName.equalsIgnoreCase(p.worldName)) {
                p.remove();
                return true;
            }
            return false;
        });
    }

    // ==================== STATUS GETTERS FOR /rc titles ====================

    public boolean isEnabled() { return enabled; }
    public boolean isSpawnEnabled() { return spawnEnabled; }
    public boolean isMonumentsEnabled() { return monumentsEnabled; }
    public boolean isSmallEnabled() { return smallEnabled; }
    public int getActiveSpawnCount() { return spawnDisplays.size(); }
    public int getActiveStructureCount() { return structureDisplays.size(); }
    public int getConfiguredSpawnCount() { return spawnEntries.size(); }
}
