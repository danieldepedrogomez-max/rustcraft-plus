package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.domain.service.ResupplyManager;
import com.rustcraft.domain.service.TerritoryValuationService;
import com.rustcraft.storage.SqliteClanRepository;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.configuration.ConfigurationSection;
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

    private EconomyService economyService;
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

    public void setEconomyService(EconomyService economyService) {
        this.economyService = economyService;
    }

    public void reload() {
        Map<String, Integer> requiredItems = new HashMap<>();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("resupply.required-items");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                int val = sec.getInt(key);
                if (val > 0) {
                    requiredItems.put(key.toUpperCase(), val);
                }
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

        Map<String, Double> itemValuesConfig = new HashMap<>();
        ConfigurationSection valSec = plugin.getConfig().getConfigurationSection("economy.item-values");
        if (valSec != null) {
            for (String key : valSec.getKeys(false)) {
                double val = valSec.getDouble(key);
                if (val > 0) {
                    itemValuesConfig.put(key.toUpperCase(), val);
                }
            }
        }
        this.valuationService = new TerritoryValuationService(itemValuesConfig);
    }

    public void start() {
        if (scheduledTask != null) {
            scheduledTask.cancel();
        }
        // Run check every 60 seconds (1200 ticks) on main thread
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

            // Update cached territory valuation
            BigDecimal territoryVal = calculateTerritoryValue(clan);
            clan.setCachedTerritoryValue(territoryVal);

            // If clan has dragon egg protection, resupply is waived
            if (clan.isDragonEggProtected()) continue;

            // Check if current cycle has expired
            if (now >= clan.getResupplyExpiresAt()) {
                Map<String, Integer> chestItems = getChestContents(territory);
                ResupplyManager.ResupplyCycleResult result = resupplyManager.processCycle(clan, chestItems, now);

                if (result.status() == ResupplyManager.ResupplyStatus.EXTENDED) {
                    consumeItemsFromChest(territory, resupplyManager.getRequiredItems());
                    if (economyService != null) {
                        economyService.processTerritoryTax(clan, territoryVal, valuationService);
                    }
                    repository.saveClan(clan);
                    clanService.broadcastToClan(clan, "resupply-status-active", "{TIME}", formatRemainingTime(clan.getResupplyExpiresAt() - now));
                } else if (result.status() == ResupplyManager.ResupplyStatus.EXPIRED) {
                    repository.saveClan(clan);
                    clanService.broadcastToClan(clan, "resupply-status-expired");
                }
            }
        }
    }

    /**
     * Reads contents of the Clan Chest (supports Chest, TrappedChest, and Barrel via Container interface).
     */
    public Map<String, Integer> getChestContents(Territory territory) {
        if (territory == null) {
            return Collections.emptyMap();
        }
        World world = Bukkit.getWorld(territory.getWorld());
        if (world == null) {
            return Collections.emptyMap();
        }

        Block block = world.getBlockAt(territory.getCenterX(), territory.getCenterY(), territory.getCenterZ());
        if (block.getState() instanceof Container container) {
            Map<String, Integer> counts = new HashMap<>();
            Inventory inv = container.getInventory();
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
        if (territory == null) return;
        World world = Bukkit.getWorld(territory.getWorld());
        if (world == null) return;

        Block block = world.getBlockAt(territory.getCenterX(), territory.getCenterY(), territory.getCenterZ());
        if (block.getState() instanceof Container container) {
            Inventory inv = container.getInventory();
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

        BigDecimal val = valuationService.calculateTotalValue(current);
        clan.setCachedTerritoryValue(val);

        long now = System.currentTimeMillis();
        boolean isActive = clan.isProtectionActive(now);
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
