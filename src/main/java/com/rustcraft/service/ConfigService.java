package com.rustcraft.service;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

public class ConfigService {
    private final JavaPlugin plugin;
    private final Logger logger;

    private int maxNameLength;
    private int minNameLength;
    private int maxMembers;
    private int inviteTimeoutSeconds;
    private int tpWarmupSeconds;
    private int minDistanceBetweenClans;
    private final Map<Integer, Integer> radiusPerLevel = new HashMap<>();

    private boolean offlineRaidAllowed;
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
        this.minNameLength = config.getInt("clan.min-name-length", 3);
        this.maxNameLength = config.getInt("clan.max-name-length", 16);
        this.maxMembers = config.getInt("clan.max-members", 10);
        this.inviteTimeoutSeconds = config.getInt("clan.invite-timeout-seconds", 60);
        this.tpWarmupSeconds = config.getInt("clan.tp-warmup-seconds", 5);
        this.minDistanceBetweenClans = config.getInt("territory.min-distance-between-clans", 10);

        radiusPerLevel.clear();
        if (config.isConfigurationSection("territory.radius-per-level")) {
            for (String key : config.getConfigurationSection("territory.radius-per-level").getKeys(false)) {
                try {
                    int lvl = Integer.parseInt(key);
                    int rad = config.getInt("territory.radius-per-level." + key);
                    radiusPerLevel.put(lvl, rad);
                } catch (NumberFormatException ignored) {}
            }
        }
        if (radiusPerLevel.isEmpty()) {
            radiusPerLevel.put(1, 20);
            radiusPerLevel.put(2, 30);
            radiusPerLevel.put(3, 45);
            radiusPerLevel.put(4, 60);
            radiusPerLevel.put(5, 80);
        }

        this.offlineRaidAllowed = config.getBoolean("protection.offline-raid-allowed", false);
        this.tntFuseTicks = config.getInt("protection.tnt-fuse-ticks", 100);
        this.slowDigAmplifier = config.getInt("protection.slow-dig-amplifier", 2);
        this.dragonEggMinY = config.getInt("protection.dragon-egg-min-y", 120);

        this.resupplyCycleSeconds = config.getLong("resupply.cycle-seconds", 1200L);
        this.resupplyRequireActivity = config.getBoolean("resupply.require-activity-previous-cycle", true);

        this.warMinMembersDifference = config.getInt("war.min-members-difference", 2);
        this.warDurationSeconds = config.getLong("war.duration-seconds", 1800L);
        this.warKillCooldownSeconds = config.getInt("war.kill-cooldown-seconds", 300);

        this.chatFormatGlobal = config.getString("chat.format-global", "&8[&6{CLAN_TAG}&8] &r{PLAYER}: {MESSAGE}");
        this.chatFormatClan = config.getString("chat.format-clan", "&8[&aClan &2{CLAN_TAG}&8] &e{ROLE} &r{PLAYER}: &a{MESSAGE}");
    }

    public int getRadiusForLevel(int level) {
        return radiusPerLevel.getOrDefault(level, radiusPerLevel.getOrDefault(1, 20));
    }

    public int getMaxNameLength() { return maxNameLength; }
    public int getMinNameLength() { return minNameLength; }
    public int getMaxMembers() { return maxMembers; }
    public int getInviteTimeoutSeconds() { return inviteTimeoutSeconds; }
    public int getTpWarmupSeconds() { return tpWarmupSeconds; }
    public int getMinDistanceBetweenClans() { return minDistanceBetweenClans; }
    public boolean isOfflineRaidAllowed() { return offlineRaidAllowed; }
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
}
