package com.rustcraft.service;

import com.rustcraft.ui.Theme;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.logging.Logger;

public class ConfigService {
    public record SoundConfig(String sound, float volume, float pitch) {
        public boolean isEnabled() {
            return sound != null && !sound.isBlank() && !"none".equalsIgnoreCase(sound);
        }
    }

    private final JavaPlugin plugin;
    private final Logger logger;

    private int maxNameLength;
    private int minNameLength;
    private int maxMembers;
    private int inviteTimeoutSeconds;
    private int tpWarmupSeconds;
    private int minDistanceBetweenClans;
    private final NavigableMap<Integer, Integer> radiusPerLevel = new TreeMap<>();

    private boolean offlineRaidAllowed;
    private boolean allowUnlockedChestLooting;
    private boolean advancedChestRequireKey;
    private int tntFuseTicks;
    private int slowDigAmplifier;
    private int dragonEggMinY;

    private long resupplyCycleSeconds;
    private boolean resupplyRequireActivity;

    private int warMinMembersDifference;
    private long warDurationSeconds;
    private int warKillCooldownSeconds;

    private String language;
    private String chatFormatGlobal;
    private String chatFormatClan;

    // UI settings
    private boolean uiGuiEnabled;
    private boolean uiExternalMenuBridge;
    private boolean uiBossbarWar;
    private boolean uiActionbarTerritory;
    private boolean uiTitles;
    private boolean uiHolograms;
    private boolean uiParticlesEnabled;
    private double uiParticleDensity;
    private int uiParticleViewDistance;
    private final Map<String, SoundConfig> uiSounds = new HashMap<>();

    // Dynmap settings
    private boolean dynmapEnabled;
    private String dynmapLayerName;
    private double dynmapFillOpacity;
    private boolean dynmapShowStructures;

    // Resource Pack settings (v1.2.0)
    private boolean rpEnabled;
    private boolean rpRequired;
    private String rpUrl;
    private String rpSha1;
    private String rpPrompt;
    private boolean rpCustomBlockModels;
    private boolean rpCustomSounds;
    private boolean rpCustomFontIcons;

    public ConfigService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        loadConfig();
    }

    public void loadConfig() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        FileConfiguration config = plugin.getConfig();

        this.language = config.getString("language", "es");
        this.minNameLength = Math.max(1, config.getInt("clan.min-name-length", 3));
        this.maxNameLength = Math.max(this.minNameLength, Math.min(32, config.getInt("clan.max-name-length", 16)));
        this.maxMembers = Math.max(1, config.getInt("clan.max-members", 10));
        this.inviteTimeoutSeconds = Math.max(5, config.getInt("clan.invite-timeout-seconds", 60));
        this.tpWarmupSeconds = Math.max(0, config.getInt("clan.tp-warmup-seconds", 5));
        this.minDistanceBetweenClans = Math.max(0, config.getInt("territory.min-distance-between-clans", 10));

        radiusPerLevel.clear();
        ConfigurationSection radiusSec = config.getConfigurationSection("territory.radius-per-level");
        if (radiusSec != null) {
            for (String key : radiusSec.getKeys(false)) {
                try {
                    int lvl = Integer.parseInt(key);
                    int rad = radiusSec.getInt(key);
                    if (lvl >= 1 && rad >= 1) {
                        radiusPerLevel.put(lvl, rad);
                    }
                } catch (NumberFormatException ignored) {
                    logger.warning("[Config] Invalid level number in territory.radius-per-level: " + key);
                }
            }
        }
        if (radiusPerLevel.isEmpty()) {
            radiusPerLevel.put(1, 20);
            radiusPerLevel.put(2, 30);
            radiusPerLevel.put(3, 40);
            radiusPerLevel.put(4, 50);
            radiusPerLevel.put(5, 62);
            radiusPerLevel.put(6, 74);
            radiusPerLevel.put(7, 88);
            radiusPerLevel.put(8, 102);
            radiusPerLevel.put(9, 118);
            radiusPerLevel.put(10, 135);
        }

        this.offlineRaidAllowed = config.getBoolean("protection.offline-raid-allowed", false);
        this.allowUnlockedChestLooting = config.getBoolean("protection.allow-unlocked-chest-looting", true);
        this.advancedChestRequireKey = config.getBoolean("structures.advanced-chest-require-key", true);
        this.tntFuseTicks = Math.max(20, config.getInt("protection.tnt-fuse-ticks", 100));
        this.slowDigAmplifier = Math.max(0, Math.min(10, config.getInt("protection.slow-dig-amplifier", 2)));
        this.dragonEggMinY = config.getInt("protection.dragon-egg-min-y", 120);

        this.resupplyCycleSeconds = Math.max(60L, config.getLong("resupply.cycle-seconds", 1200L));
        this.resupplyRequireActivity = config.getBoolean("resupply.require-activity-previous-cycle", true);

        this.warMinMembersDifference = Math.max(0, config.getInt("war.min-members-difference", 2));
        this.warDurationSeconds = Math.max(60L, config.getLong("war.duration-seconds", 1800L));
        this.warKillCooldownSeconds = Math.max(0, config.getInt("war.kill-cooldown-seconds", 300));

        this.chatFormatGlobal = config.getString("chat.format-global", "<dark_gray>[<{CLAN_COLOR}>{CLAN_TAG}</{CLAN_COLOR}><dark_gray>] <white>{PLAYER}<gray>: <white>{MESSAGE}");
        this.chatFormatClan = config.getString("chat.format-clan", "<dark_gray>[<rad>Clan <bold>{CLAN_TAG}</bold><dark_gray>] <warn>{ROLE} <white>{PLAYER}<gray>: <rad>{MESSAGE}");

        // UI configuration
        this.uiGuiEnabled = config.getBoolean("ui.gui-enabled", true);
        this.uiExternalMenuBridge = config.getBoolean("ui.external-menu-bridge", true);
        this.uiBossbarWar = config.getBoolean("ui.bossbar-war", true);
        this.uiActionbarTerritory = config.getBoolean("ui.actionbar-territory", true);
        this.uiTitles = config.getBoolean("ui.titles", true);
        this.uiHolograms = config.getBoolean("ui.holograms", true);
        this.uiParticlesEnabled = config.getBoolean("ui.particles.enabled", true);
        this.uiParticleDensity = Math.max(0.1, Math.min(1.0, config.getDouble("ui.particles.density", 0.5)));
        this.uiParticleViewDistance = Math.max(16, Math.min(128, config.getInt("ui.particles.view-distance", 48)));

        // Palette overrides
        Theme.resetDefaults();
        ConfigurationSection paletteSec = config.getConfigurationSection("ui.palette");
        if (paletteSec != null) {
            for (String token : paletteSec.getKeys(false)) {
                String hex = paletteSec.getString(token);
                if (hex != null) {
                    Theme.setColor(token, hex);
                }
            }
        }

        // Sounds
        loadSounds(config);

        // Dynmap
        this.dynmapEnabled = config.getBoolean("dynmap.enabled", true);
        this.dynmapLayerName = config.getString("dynmap.layer-name", "Territorios de Clanes");
        this.dynmapFillOpacity = Math.max(0.05, Math.min(1.0, config.getDouble("dynmap.fill-opacity", 0.35)));
        this.dynmapShowStructures = config.getBoolean("dynmap.show-structures", true);

        // Resource Pack
        this.rpEnabled = config.getBoolean("resource-pack.enabled", false);
        this.rpRequired = config.getBoolean("resource-pack.required", false);
        this.rpUrl = config.getString("resource-pack.url", "");
        this.rpSha1 = config.getString("resource-pack.sha1", "");
        this.rpPrompt = config.getString("resource-pack.prompt",
                "<rust><bold>RustCraft+</bold></rust> <metal>· Texturas y sonidos de RustCraft+ (opcional).</metal>");
        this.rpCustomBlockModels = config.getBoolean("resource-pack.custom-block-models", true);
        this.rpCustomSounds = config.getBoolean("resource-pack.custom-sounds", true);
        this.rpCustomFontIcons = config.getBoolean("resource-pack.custom-font-icons", true);
    }

    private void loadSounds(FileConfiguration config) {
        uiSounds.clear();
        // Defaults
        uiSounds.put("war-start", new SoundConfig("EVENT_RAID_HORN", 1.0f, 1.0f));
        uiSounds.put("war-end", new SoundConfig("UI_TOAST_CHALLENGE_COMPLETE", 0.9f, 1.0f));
        uiSounds.put("war-defeat", new SoundConfig("ENTITY_WITHER_DEATH", 0.5f, 1.0f));
        uiSounds.put("war-kill", new SoundConfig("ENTITY_EXPERIENCE_ORB_PICKUP", 0.8f, 1.2f));
        uiSounds.put("territory-enter", new SoundConfig("BLOCK_NOTE_BLOCK_HAT", 0.4f, 1.4f));
        uiSounds.put("tp-tick", new SoundConfig("BLOCK_NOTE_BLOCK_BIT", 0.4f, 1.2f));
        uiSounds.put("tp-done", new SoundConfig("ENTITY_ENDERMAN_TELEPORT", 0.9f, 1.0f));
        uiSounds.put("upkeep-warn", new SoundConfig("BLOCK_BELL_USE", 0.8f, 0.9f));
        uiSounds.put("level-up", new SoundConfig("UI_TOAST_CHALLENGE_COMPLETE", 1.0f, 1.1f));
        uiSounds.put("dragon-egg", new SoundConfig("ENTITY_ENDER_DRAGON_GROWL", 0.8f, 1.0f));
        uiSounds.put("c4-beep", new SoundConfig("BLOCK_NOTE_BLOCK_PLING", 0.9f, 1.0f));
        uiSounds.put("c4-plant", new SoundConfig("BLOCK_ANVIL_PLACE", 0.5f, 1.4f));
        uiSounds.put("keycard-unlock", new SoundConfig("BLOCK_IRON_DOOR_OPEN", 0.8f, 1.3f));
        uiSounds.put("radar-ping", new SoundConfig("BLOCK_BEACON_ACTIVATE", 0.8f, 1.5f));
        uiSounds.put("lock-click", new SoundConfig("BLOCK_IRON_TRAPDOOR_CLOSE", 0.7f, 1.3f));
        uiSounds.put("error", new SoundConfig("ENTITY_VILLAGER_NO", 0.6f, 1.0f));
        uiSounds.put("gui-click", new SoundConfig("UI_BUTTON_CLICK", 0.4f, 1.2f));
        uiSounds.put("gui-confirm", new SoundConfig("ENTITY_EXPERIENCE_ORB_PICKUP", 0.7f, 1.3f));

        ConfigurationSection soundsSec = config.getConfigurationSection("ui.sounds");
        if (soundsSec != null) {
            for (String key : soundsSec.getKeys(false)) {
                ConfigurationSection entry = soundsSec.getConfigurationSection(key);
                if (entry != null) {
                    String sound = entry.getString("sound", "none");
                    float vol = (float) entry.getDouble("volume", 0.8);
                    float pitch = (float) entry.getDouble("pitch", 1.0);
                    uiSounds.put(key.toLowerCase(Locale.ROOT), new SoundConfig(sound, vol, pitch));
                }
            }
        }
    }

    public int getRadiusForLevel(int level) {
        if (radiusPerLevel.isEmpty()) {
            return 20;
        }
        Map.Entry<Integer, Integer> entry = radiusPerLevel.floorEntry(Math.max(1, level));
        return entry != null ? entry.getValue() : radiusPerLevel.firstEntry().getValue();
    }

    public int getNextLevelRadius(int currentLevel) {
        Map.Entry<Integer, Integer> higher = radiusPerLevel.higherEntry(Math.max(1, currentLevel));
        return higher != null ? higher.getValue() : getRadiusForLevel(currentLevel);
    }

    public int getMaxConfiguredLevel() {
        return radiusPerLevel.isEmpty() ? 5 : radiusPerLevel.lastKey();
    }

    public SoundConfig getSound(String eventKey) {
        return uiSounds.getOrDefault(eventKey.toLowerCase(Locale.ROOT), new SoundConfig("none", 0f, 1f));
    }

    public double getTerritoryTaxRate() {
        return plugin.getConfig().getDouble("economy.territory-tax-rate", 0.05);
    }

    public int getMaxNameLength() { return maxNameLength; }
    public int getMinNameLength() { return minNameLength; }
    public int getMaxMembers() { return maxMembers; }
    public int getInviteTimeoutSeconds() { return inviteTimeoutSeconds; }
    public int getTpWarmupSeconds() { return tpWarmupSeconds; }
    public int getMinDistanceBetweenClans() { return minDistanceBetweenClans; }
    public boolean isOfflineRaidAllowed() { return offlineRaidAllowed; }
    public boolean isAllowUnlockedChestLooting() { return allowUnlockedChestLooting; }
    public boolean isAdvancedChestRequireKey() { return advancedChestRequireKey; }
    public int getTntFuseTicks() { return tntFuseTicks; }
    public int getSlowDigAmplifier() { return slowDigAmplifier; }
    public int getDragonEggMinY() { return dragonEggMinY; }
    public long getResupplyCycleSeconds() { return resupplyCycleSeconds; }
    public boolean isResupplyRequireActivity() { return resupplyRequireActivity; }
    public int getWarMinMembersDifference() { return warMinMembersDifference; }
    public long getWarDurationSeconds() { return warDurationSeconds; }
    public int getWarKillCooldownSeconds() { return warKillCooldownSeconds; }
    public String getLanguage() { return language; }
    public String getChatFormatGlobal() { return chatFormatGlobal; }
    public String getChatFormatClan() { return chatFormatClan; }

    public boolean isUiGuiEnabled() { return uiGuiEnabled; }
    public boolean isUiExternalMenuBridge() { return uiExternalMenuBridge; }
    public boolean isUiBossbarWar() { return uiBossbarWar; }
    public boolean isUiActionbarTerritory() { return uiActionbarTerritory; }
    public boolean isUiTitles() { return uiTitles; }
    public boolean isUiHolograms() { return uiHolograms; }
    public boolean isUiParticlesEnabled() { return uiParticlesEnabled; }
    public double getUiParticleDensity() { return uiParticleDensity; }
    public int getUiParticleViewDistance() { return uiParticleViewDistance; }

    public boolean isDynmapEnabled() { return dynmapEnabled; }
    public String getDynmapLayerName() { return dynmapLayerName; }
    public double getDynmapFillOpacity() { return dynmapFillOpacity; }
    public boolean isDynmapShowStructures() { return dynmapShowStructures; }

    public boolean isRpEnabled() { return rpEnabled; }
    public boolean isRpRequired() { return rpRequired; }
    public String getRpUrl() { return rpUrl; }
    public String getRpSha1() { return rpSha1; }
    public String getRpPrompt() { return rpPrompt; }
    public boolean isRpCustomBlockModels() { return rpCustomBlockModels; }
    public boolean isRpCustomSounds() { return rpCustomSounds; }
    public boolean isRpCustomFontIcons() { return rpCustomFontIcons; }
}
