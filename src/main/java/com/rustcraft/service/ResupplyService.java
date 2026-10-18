package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.domain.service.ResupplyManager;
import com.rustcraft.domain.service.TerritoryValuationService;
import com.rustcraft.storage.SqliteClanRepository;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

public class ResupplyService {
    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final LocalizationService localizationService;
    private final ClanService clanService;
    private final SqliteClanRepository repository;
    private final Logger logger;

    private ResupplyManager resupplyManager;
    private TerritoryValuationService valuationService;
    private BukkitTask scheduledTask;

    public ResupplyService(JavaPlugin plugin, ConfigService configService, LocalizationService localizationService, ClanService clanService, SqliteClanRepository repository) {
        this.plugin = plugin;
        this.configService = configService;
        this.localizationService = localizationService;
        this.clanService = clanService;
        this.repository = repository;
        this.logger = plugin.getLogger();
        reload();
    }

    public void reload() {
        Map<String, Integer> requiredItems = new HashMap<>();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("resupply.required-items");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                requiredItems.put(key.toUpperCase(), sec.getInt(key));
            }
        }
        if (requiredItems.isEmpty()) {
            requiredItems.put("IRON_INGOT", 5);
            requiredItems.put("OAK_LOG", 16);
            requiredItems.put("BREAD", 8);
        }

        this.resupplyManager = new ResupplyManager(
                requiredItems,
                configService.getResupplyCycleSeconds(),
                configService.isResupplyRequireActivity()
        );

        this.valuationService = new TerritoryValuationService(null);
    }

    public void start() {
        if (scheduledTask != null) {
            scheduledTask.cancel();
        }
        // Run check every 60 seconds (1200 ticks) - super lightweight, does not run per-tick
        scheduledTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkAllClansResupply, 1200L, 1200L);
    }

    public void stop() {
        if (scheduledTask != null) {
            scheduledTask.cancel();
            scheduledTask = null;
        }
    }

    public void checkAllClansResupply() {
        long now = System.currentTimeMillis();

        for (Clan clan : clanService.getAllClans()) {
            Territory territory = clan.getTerritory();
            if (territory == null) continue;

            // If clan has dragon egg protection, resupply is waived
            if (clan.isDragonEggProtected()) continue;

            // Check if current cycle has expired
            if (now >= clan.getResupplyExpiresAt()) {
                Map<String, Integer> chestItems = getChestContents(territory);
                ResupplyManager.ResupplyCycleResult result = resupplyManager.processCycle(clan, chestItems, now);

                if (result.status() == ResupplyManager.ResupplyStatus.EXTENDED) {
                    consumeItemsFromChest(territory, resupplyManager.getRequiredItems());
                    repository.saveClan(clan);
                    clanService.broadcastToClan(clan, "resupply-status-active", "{TIME}", formatRemainingTime(clan.getResupplyExpiresAt() - now));
                } else if (result.status() == ResupplyManager.ResupplyStatus.EXPIRED) {
                    repository.saveClan(clan);
                    clanService.broadcastToClan(clan, "resupply-status-expired");
                }
            }
        }
    }

    public Map<String, Integer> getChestContents(Territory territory) {
        if (territory == null || Bukkit.getWorld(territory.getWorld()) == null) {
            return Collections.emptyMap();
        }

        Location loc = new Location(
                Bukkit.getWorld(territory.getWorld()),
                territory.getCenterX(),
                territory.getCenterY(),
                territory.getCenterZ()
        );

        Block block = loc.getBlock();
        if (block.getState() instanceof Chest chest) {
            Map<String, Integer> counts = new HashMap<>();
            Inventory inv = chest.getInventory();
            for (ItemStack item : inv.getContents()) {
                if (item != null && item.getType() != Material.AIR) {
                    String name = item.getType().name();
                    counts.put(name, counts.getOrDefault(name, 0) + item.getAmount());
                }
            }
            return counts;
        }
        return Collections.emptyMap();
    }

    public void consumeItemsFromChest(Territory territory, Map<String, Integer> toConsume) {
        if (territory == null || Bukkit.getWorld(territory.getWorld()) == null) return;

        Location loc = new Location(
                Bukkit.getWorld(territory.getWorld()),
                territory.getCenterX(),
                territory.getCenterY(),
                territory.getCenterZ()
        );

        Block block = loc.getBlock();
        if (block.getState() instanceof Chest chest) {
            Inventory inv = chest.getInventory();
            for (Map.Entry<String, Integer> entry : toConsume.entrySet()) {
                Material mat = Material.matchMaterial(entry.getKey());
                if (mat == null) continue;

                int remainingToConsume = entry.getValue();
                for (int i = 0; i < inv.getSize() && remainingToConsume > 0; i++) {
                    ItemStack is = inv.getItem(i);
                    if (is != null && is.getType() == mat) {
                        int amount = is.getAmount();
                        if (amount <= remainingToConsume) {
                            remainingToConsume -= amount;
                            inv.setItem(i, null);
                        } else {
                            is.setAmount(amount - remainingToConsume);
                            remainingToConsume = 0;
                        }
                    }
                }
            }
        }
    }

    public ResupplyNeedsReport getNeedsReport(Clan clan) {
        Territory t = clan.getTerritory();
        Map<String, Integer> current = getChestContents(t);
        Map<String, Integer> missing = resupplyManager.calculateMissingItems(current);

        long now = System.currentTimeMillis();
        boolean isActive = clan.isDragonEggProtected() || clan.getResupplyExpiresAt() > now;
        long remainingMillis = Math.max(0, clan.getResupplyExpiresAt() - now);

        return new ResupplyNeedsReport(
                isActive,
                clan.isDragonEggProtected(),
                formatRemainingTime(remainingMillis),
                resupplyManager.getRequiredItems(),
                current,
                missing
        );
    }

    public BigDecimal calculateTerritoryValue(Clan clan) {
        Territory t = clan.getTerritory();
        Map<String, Integer> contents = getChestContents(t);
        return valuationService.calculateTotalValue(contents);
    }

    public TerritoryValuationService getValuationService() {
        return valuationService;
    }

    public ResupplyManager getResupplyManager() {
        return resupplyManager;
    }

    public static String formatRemainingTime(long millis) {
        if (millis <= 0) return "0s";
        long seconds = millis / 1000L;
        long hours = seconds / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long secs = seconds % 60L;
        if (hours > 0) {
            return String.format("%dh %dm", hours, minutes);
        } else if (minutes > 0) {
            return String.format("%dm %ds", minutes, secs);
        } else {
            return secs + "s";
        }
    }

    public record ResupplyNeedsReport(
            boolean isProtected,
            boolean isDragonEggProtected,
            String remainingTimeString,
            Map<String, Integer> requiredItems,
            Map<String, Integer> currentItems,
            Map<String, Integer> missingItems
    ) {}
}
