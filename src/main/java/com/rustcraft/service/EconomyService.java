package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanPermission;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.domain.service.DynamicMarketCalculator;
import com.rustcraft.domain.service.TerritoryValuationService;
import com.rustcraft.hook.VaultHook;
import com.rustcraft.storage.SqliteClanRepository;
import com.rustcraft.ui.CustomModelIds;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

public class EconomyService {
    public record TacticalOffer(String key, String nameEs, String nameEn, Material icon, int cmd, double price, int minLevel) {}

    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final LocalizationService localizationService;
    private final ClanService clanService;
    private final SqliteClanRepository repository;
    private final Logger logger;

    private VaultHook vaultHook;
    private DynamicMarketCalculator marketCalculator;
    private ClanProgressionService progressionService;
    private SpecialItemService specialItemService;
    private final Map<UUID, Double> bounties = new ConcurrentHashMap<>();
    private final List<Material> marketMaterials = new ArrayList<>();
    private final List<TacticalOffer> tacticalOffers = new ArrayList<>();

    public EconomyService(JavaPlugin plugin, ConfigService configService, LocalizationService localizationService, ClanService clanService, SqliteClanRepository repository) {
        this.plugin = plugin;
        this.configService = configService;
        this.localizationService = localizationService;
        this.clanService = clanService;
        this.repository = repository;
        this.logger = plugin.getLogger();

        setupVault();
        reloadShopConfig();
    }

    /**
     * Loads persisted player bounties and dynamic market supply/demand state from SQLite.
     */
    public void initialize() {
        if (repository == null) return;
        Map<UUID, Double> loadedBounties = repository.loadAllBounties().join();
        if (loadedBounties != null) {
            bounties.clear();
            bounties.putAll(loadedBounties);
        }
        Map<String, SqliteClanRepository.MarketStateRecord> marketState = repository.loadMarketState().join();
        if (marketState != null && marketCalculator != null) {
            for (SqliteClanRepository.MarketStateRecord rec : marketState.values()) {
                marketCalculator.restoreCounts(rec.itemId(), rec.buys(), rec.sells());
            }
        }
        logger.info("Loaded " + bounties.size() + " active bounties and "
                + (marketState != null ? marketState.size() : 0) + " dynamic market entries.");
    }

    public VaultHook getVaultHook() {
        return vaultHook;
    }

    public void reloadShopConfig() {
        double minMult = plugin.getConfig().getDouble("shop.market.min-multiplier", 0.5);
        double maxMult = plugin.getConfig().getDouble("shop.market.max-multiplier", 2.0);
        double sensitivity = plugin.getConfig().getDouble("shop.market.sensitivity", 50.0);

        Map<String, DynamicMarketCalculator.MarketItemState> previous = new HashMap<>();
        if (this.marketCalculator != null) {
            for (String key : this.marketCalculator.getRegisteredItems()) {
                DynamicMarketCalculator.MarketItemState st = this.marketCalculator.getState(key);
                if (st != null) previous.put(key, st);
            }
        }

        this.marketCalculator = new DynamicMarketCalculator(minMult, maxMult, sensitivity);
        this.marketMaterials.clear();

        ConfigurationSection resSec = plugin.getConfig().getConfigurationSection("shop.market.resources");
        if (resSec != null) {
            for (String matKey : resSec.getKeys(false)) {
                Material mat = Material.matchMaterial(matKey);
                if (mat == null || !mat.isItem()) continue;
                ConfigurationSection entry = resSec.getConfigurationSection(matKey);
                if (entry == null) continue;
                double buy = entry.getDouble("buy", 10.0);
                double sell = entry.getDouble("sell", 5.0);
                if (buy > 0 && sell > 0) {
                    marketCalculator.registerItem(mat.name(), buy, sell);
                    marketMaterials.add(mat);
                }
            }
        }
        if (marketMaterials.isEmpty()) {
            registerDefaultMarketItem(Material.IRON_INGOT, 12.0, 6.0);
            registerDefaultMarketItem(Material.GOLD_INGOT, 25.0, 12.0);
            registerDefaultMarketItem(Material.DIAMOND, 120.0, 60.0);
            registerDefaultMarketItem(Material.EMERALD, 35.0, 18.0);
            registerDefaultMarketItem(Material.OAK_LOG, 4.0, 2.0);
            registerDefaultMarketItem(Material.COBBLESTONE, 2.0, 1.0);
            registerDefaultMarketItem(Material.GUNPOWDER, 18.0, 9.0);
            registerDefaultMarketItem(Material.BREAD, 5.0, 2.0);
        }

        // Preserve existing in-memory demand counts across /rustcraft reload
        for (Map.Entry<String, DynamicMarketCalculator.MarketItemState> e : previous.entrySet()) {
            marketCalculator.restoreCounts(e.getKey(), e.getValue().buys, e.getValue().sells);
        }

        // Load configurable tactical armory offers (includes banner & keycard so all gear is obtainable!)
        this.tacticalOffers.clear();
        addConfigurableTactical("lock", "🔒 Candado Blindado", "🔒 Armored Padlock", Material.IRON_NUGGET, CustomModelIds.CLAN_LOCK, 150.0, 1);
        addConfigurableTactical("hammer", "🔨 Martillo de Clan", "🔨 Clan Hammer", Material.BRICK, CustomModelIds.CLAN_HAMMER, 200.0, 1);
        addConfigurableTactical("syringe", "💉 Jeringa Médica", "💉 Medical Syringe", Material.AMETHYST_SHARD, CustomModelIds.MEDICAL_SYRINGE, 250.0, 1);
        addConfigurableTactical("key", "🔑 Tarjeta Militar", "🔑 Military Keycard", Material.TRIPWIRE_HOOK, CustomModelIds.ADVANCED_KEY, 450.0, 2);
        addConfigurableTactical("landmine", "💥 Mina Terrestre", "💥 Landmine", Material.HEAVY_WEIGHTED_PRESSURE_PLATE, CustomModelIds.LANDMINE, 400.0, 2);
        addConfigurableTactical("banner", "⚑ Estandarte Sagrado", "⚑ Sacred Clan Banner", Material.RED_BANNER, CustomModelIds.CLAN_BANNER, 900.0, 2);
        addConfigurableTactical("radar", "📡 Radar de Raideo", "📡 Raid Radar", Material.RECOVERY_COMPASS, CustomModelIds.RAID_RADAR, 750.0, 2);
        addConfigurableTactical("c4", "💣 C4 Explosivo", "💣 Military C4", Material.TNT, CustomModelIds.C4_EXPLOSIVE, 1200.0, 3);
        addConfigurableTactical("flare", "🔥 Bengala de Airdrop", "🔥 Airdrop Flare", Material.BLAZE_ROD, CustomModelIds.AIRDROP_FLARE, 1500.0, 3);
    }

    private void registerDefaultMarketItem(Material mat, double buy, double sell) {
        marketCalculator.registerItem(mat.name(), buy, sell);
        marketMaterials.add(mat);
    }

    private void addConfigurableTactical(String key, String nameEs, String nameEn, Material icon, int cmd, double defaultPrice, int defaultMinLevel) {
        String basePath = "shop.armory." + key;
        if (!plugin.getConfig().getBoolean(basePath + ".enabled", true)) return;
        double price = Math.max(1.0, plugin.getConfig().getDouble(basePath + ".price", defaultPrice));
        int minLevel = Math.max(1, plugin.getConfig().getInt(basePath + ".min-level", defaultMinLevel));
        tacticalOffers.add(new TacticalOffer(key, nameEs, nameEn, icon, cmd, price, minLevel));
    }

    public List<Material> getMarketMaterials() {
        return Collections.unmodifiableList(marketMaterials);
    }

    public List<TacticalOffer> getTacticalOffers() {
        return Collections.unmodifiableList(tacticalOffers);
    }

    public int getActiveBountyCount() {
        return bounties.size();
    }

    private void setupVault() {
        if (Bukkit.getPluginManager().isPluginEnabled("Vault")) {
            try {
                VaultHook hook = new VaultHook();
                if (hook.setup()) {
                    this.vaultHook = hook;
                    logger.info("[Vault] Economy provider linked: " + hook.getProviderName());
                } else {
                    logger.warning("[Vault] Vault is installed, but no Economy provider (e.g. EssentialsX/CMI) was registered.");
                }
            } catch (Throwable t) {
                logger.warning("[Vault] Failed to link Vault economy: " + t.getMessage());
            }
        }
    }

    public void setProgressionService(ClanProgressionService progressionService) {
        this.progressionService = progressionService;
    }

    public void setSpecialItemService(SpecialItemService specialItemService) {
        this.specialItemService = specialItemService;
    }

    public boolean isVaultAvailable() {
        return vaultHook != null && vaultHook.isAvailable();
    }

    public boolean depositToClan(Player player, double amount) {
        if (!Double.isFinite(amount) || amount <= 0) {
            localizationService.sendMessage(player, "economy-invalid-amount");
            return false;
        }

        Clan clan = clanService.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(player, "clan-not-in-clan");
            return false;
        }

        if (!isVaultAvailable()) {
            localizationService.sendMessage(player, "economy-vault-required");
            return false;
        }

        if (!vaultHook.has(player, amount)) {
            localizationService.sendMessage(player, "economy-insufficient-funds");
            return false;
        }

        if (!vaultHook.withdraw(player, amount)) {
            localizationService.sendMessage(player, "economy-insufficient-funds");
            return false;
        }

        clan.deposit(amount);
        repository.saveClan(clan);

        String formattedAmount = localizationService.formatMoney(amount);
        String formattedBalance = localizationService.formatMoney(clan.getBalance());
        localizationService.sendMessage(player, "economy-deposit-success", "{AMOUNT}", formattedAmount);
        clanService.broadcastToClan(clan, "economy-treasury-deposit-broadcast",
                "{PLAYER}", player.getName(),
                "{AMOUNT}", formattedAmount,
                "{BALANCE}", formattedBalance);
        return true;
    }

    public boolean withdrawFromClan(Player player, double amount) {
        if (!Double.isFinite(amount) || amount <= 0) {
            localizationService.sendMessage(player, "economy-invalid-amount");
            return false;
        }

        Clan clan = clanService.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(player, "clan-not-in-clan");
            return false;
        }

        if (!clan.hasPermission(player.getUniqueId(), ClanPermission.WITHDRAW)) {
            localizationService.sendMessage(player, "no-permission");
            return false;
        }

        if (!isVaultAvailable()) {
            localizationService.sendMessage(player, "economy-vault-required");
            return false;
        }

        // Atomic synchronized withdrawal on Clan
        if (!clan.withdraw(amount)) {
            localizationService.sendMessage(player, "economy-clan-insufficient-funds",
                    "{BALANCE}", localizationService.formatMoney(clan.getBalance()));
            return false;
        }

        if (!vaultHook.deposit(player, amount)) {
            // Rollback clan withdrawal if Vault transaction failed
            clan.deposit(amount);
            localizationService.sendMessage(player, "economy-insufficient-funds");
            return false;
        }

        repository.saveClan(clan);

        String formattedAmount = localizationService.formatMoney(amount);
        String formattedBalance = localizationService.formatMoney(clan.getBalance());
        localizationService.sendMessage(player, "economy-withdraw-success", "{AMOUNT}", formattedAmount);
        clanService.broadcastToClan(clan, "economy-treasury-withdraw-broadcast",
                "{PLAYER}", player.getName(),
                "{AMOUNT}", formattedAmount,
                "{BALANCE}", formattedBalance);
        return true;
    }

    public void processTerritoryTax(Clan clan, BigDecimal territoryValue, TerritoryValuationService valuationService) {
        double taxRate = plugin.getConfig().getDouble("economy.territory-tax-rate", 0.05);
        if (progressionService != null) {
            taxRate *= (1.0 - progressionService.getTaxDiscount(clan));
        }
        if (taxRate <= 0) return;

        TerritoryValuationService.TaxCalculationResult tax = valuationService.calculateTax(territoryValue, taxRate);

        double amountDue = tax.payableTax().doubleValue();
        if (amountDue > 0) {
            if (clan.withdraw(amountDue)) {
                repository.saveClan(clan);
                clanService.broadcastToClan(clan, "economy-tax-paid",
                        "{AMOUNT}", localizationService.formatMoney(amountDue),
                        "{VALUE}", localizationService.formatMoney(territoryValue));
            } else {
                clan.setBalance(0.0);
                repository.saveClan(clan);
                clanService.broadcastToClan(clan, "economy-tax-unpaid");
            }
        }
    }

    public void rewardWarKill(Clan killerClan) {
        rewardWarKill(killerClan, 1.0);
    }

    public void rewardWarKill(Clan killerClan, double multiplier) {
        double reward = plugin.getConfig().getDouble("economy.kill-reward", 100.0) * Math.max(1.0, multiplier);
        if (reward > 0) {
            killerClan.deposit(reward);
            repository.saveClan(killerClan);
        }
    }

    public void payPlayerDirect(UUID playerUuid, double amount) {
        if (playerUuid == null || !Double.isFinite(amount) || amount <= 0 || !isVaultAvailable()) return;
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerUuid);
        vaultHook.deposit(target, amount);
    }

    /**
     * Clan Dynamic Market: buy resource stack using personal Vault funds.
     */
    public boolean buyMarketItem(Player player, Clan clan, Material material, int amount) {
        if (clan == null || !clan.hasPermission(player.getUniqueId(), ClanPermission.USE_SHOP)) {
            localizationService.sendMessage(player, "no-permission");
            return false;
        }
        if (!isVaultAvailable()) {
            localizationService.sendMessage(player, "economy-vault-required");
            return false;
        }
        if (amount <= 0) return false;
        double total = marketCalculator.calculateBatchBuyTotal(material.name(), amount).doubleValue();
        if (total <= 0) return false;
        if (!vaultHook.has(player, total) || !vaultHook.withdraw(player, total)) {
            localizationService.sendMessage(player, "economy-insufficient-funds");
            return false;
        }
        marketCalculator.recordBuy(material.name(), amount);
        persistMarketState(material.name());
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(new ItemStack(material, amount));
        for (ItemStack extra : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), extra);
        }
        localizationService.sendMessage(player, "shop-bought",
                "{AMOUNT}", String.valueOf(amount),
                "{ITEM}", material.name(),
                "{PRICE}", localizationService.formatMoney(total));
        return true;
    }

    /**
     * Clan Dynamic Market: sell resources from player's inventory into Vault funds.
     */
    public boolean sellMarketItem(Player player, Clan clan, Material material, int maxAmount) {
        if (clan == null || !clan.hasPermission(player.getUniqueId(), ClanPermission.USE_SHOP)) {
            localizationService.sendMessage(player, "no-permission");
            return false;
        }
        if (!isVaultAvailable()) {
            localizationService.sendMessage(player, "economy-vault-required");
            return false;
        }
        if (maxAmount <= 0) return false;
        if (marketCalculator.getCurrentSellPrice(material.name()).doubleValue() <= 0) return false;

        ItemStack[] storage = player.getInventory().getStorageContents();
        int found = 0;
        for (ItemStack is : storage) {
            if (is != null && is.getType() == material && !is.hasItemMeta()
                    && (specialItemService == null || !specialItemService.isSpecialItem(is))) {
                found += is.getAmount();
            }
        }
        int toSell = Math.min(found, maxAmount);
        if (toSell <= 0) {
            localizationService.sendMessage(player, "shop-no-items", "{ITEM}", material.name());
            return false;
        }

        double total = marketCalculator.calculateBatchSellTotal(material.name(), toSell).doubleValue();
        if (total <= 0) return false;

        int rem = toSell;
        for (int i = 0; i < storage.length && rem > 0; i++) {
            ItemStack is = storage[i];
            if (is != null && is.getType() == material && !is.hasItemMeta()
                    && (specialItemService == null || !specialItemService.isSpecialItem(is))) {
                int amt = is.getAmount();
                if (amt <= rem) {
                    rem -= amt;
                    storage[i] = null;
                } else {
                    is.setAmount(amt - rem);
                    storage[i] = is;
                    rem = 0;
                }
            }
        }
        player.getInventory().setStorageContents(storage);

        if (!vaultHook.deposit(player, total)) {
            // Refund items if Vault deposit failed (dropping overflow safely)
            Map<Integer, ItemStack> refundOverflow = player.getInventory().addItem(new ItemStack(material, toSell));
            for (ItemStack extra : refundOverflow.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), extra);
            }
            localizationService.sendMessage(player, "economy-vault-required");
            return false;
        }
        marketCalculator.recordSell(material.name(), toSell);
        persistMarketState(material.name());
        localizationService.sendMessage(player, "shop-sold",
                "{AMOUNT}", String.valueOf(toSell),
                "{ITEM}", material.name(),
                "{PRICE}", localizationService.formatMoney(total));
        return true;
    }

    /**
     * Clan Tactical Shop: purchase a special tactical item using clan treasury or personal Vault balance.
     */
    public boolean buyTacticalItem(Player player, Clan clan, String itemType, double price, int minClanLevel) {
        if (clan == null || !clan.hasPermission(player.getUniqueId(), ClanPermission.USE_SHOP)) {
            localizationService.sendMessage(player, "no-permission");
            return false;
        }
        if (clan.getLevel() < minClanLevel) {
            localizationService.sendMessage(player, "shop-level-required", "{LEVEL}", String.valueOf(minClanLevel));
            return false;
        }
        if (specialItemService == null) return false;
        if (!isVaultAvailable()) {
            localizationService.sendMessage(player, "economy-vault-required");
            return false;
        }
        if (!vaultHook.has(player, price) || !vaultHook.withdraw(player, price)) {
            localizationService.sendMessage(player, "economy-insufficient-funds");
            return false;
        }
        ItemStack item = specialItemService.createByType(itemType, clan.getName());
        if (item == null) {
            vaultHook.deposit(player, price);
            return false;
        }
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(item);
        for (ItemStack extra : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), extra);
        }
        localizationService.sendMessage(player, "shop-bought",
                "{AMOUNT}", "1",
                "{ITEM}", itemType.toUpperCase(),
                "{PRICE}", localizationService.formatMoney(price));
        return true;
    }

    public void transferWarPlunder(Clan winner, Clan loser) {
        double plunderRate = Math.max(0.0, Math.min(1.0, plugin.getConfig().getDouble("economy.war-plunder-percentage", 0.25)));
        double stolen = loser.getBalance() * plunderRate;
        if (stolen > 0 && loser.withdraw(stolen)) {
            winner.deposit(stolen);
            repository.saveClan(winner);
            repository.saveClan(loser);

            String formattedStolen = localizationService.formatMoney(stolen);
            clanService.broadcastToClan(winner, "economy-war-plunder-won",
                    "{AMOUNT}", formattedStolen,
                    "{CLAN}", loser.getName());
            clanService.broadcastToClan(loser, "economy-war-plunder-lost",
                    "{AMOUNT}", formattedStolen,
                    "{CLAN}", winner.getName());
        }
    }

    public boolean addBounty(Player setter, Player target, double amount) {
        if (!Double.isFinite(amount) || amount <= 0) {
            localizationService.sendMessage(setter, "economy-invalid-amount");
            return false;
        }
        if (setter.getUniqueId().equals(target.getUniqueId())) {
            localizationService.sendMessage(setter, "economy-invalid-amount");
            return false;
        }

        if (!isVaultAvailable()) {
            localizationService.sendMessage(setter, "economy-vault-required");
            return false;
        }

        if (!vaultHook.has(setter, amount) || !vaultHook.withdraw(setter, amount)) {
            localizationService.sendMessage(setter, "economy-insufficient-funds");
            return false;
        }

        double newTotal = bounties.merge(target.getUniqueId(), amount, Double::sum);
        if (repository != null) {
            repository.saveBounty(target.getUniqueId(), newTotal);
        }

        String formattedAmount = localizationService.formatMoney(amount);
        for (Player p : Bukkit.getOnlinePlayers()) {
            localizationService.sendMessage(p, "economy-bounty-set",
                    "{PLAYER}", setter.getName(),
                    "{AMOUNT}", formattedAmount,
                    "{TARGET}", target.getName());
        }
        return true;
    }

    public void claimBounty(Player killer, Player victim) {
        if (killer == null || victim == null || killer.getUniqueId().equals(victim.getUniqueId())) return;
        // Prevent clanmates or same-IP alts from farming bounties on each other
        if (killer.getAddress() != null && victim.getAddress() != null
                && killer.getAddress().getAddress() != null && victim.getAddress().getAddress() != null
                && killer.getAddress().getAddress().getHostAddress().equals(victim.getAddress().getAddress().getHostAddress())) {
            return;
        }
        Clan killerClan = clanService.getClanByPlayer(killer.getUniqueId());
        Clan victimClan = clanService.getClanByPlayer(victim.getUniqueId());
        if (killerClan != null && victimClan != null && killerClan.getId().equals(victimClan.getId())) {
            return;
        }
        if (!isVaultAvailable()) return;
        Double bounty = bounties.remove(victim.getUniqueId());
        if (bounty != null && bounty > 0) {
            if (repository != null) {
                repository.deleteBounty(victim.getUniqueId());
            }
            vaultHook.deposit(killer, bounty);
            String formattedBounty = localizationService.formatMoney(bounty);
            for (Player p : Bukkit.getOnlinePlayers()) {
                localizationService.sendMessage(p, "economy-bounty-claimed",
                        "{KILLER}", killer.getName(),
                        "{AMOUNT}", formattedBounty,
                        "{VICTIM}", victim.getName());
            }
        }
    }

    private void persistMarketState(String materialName) {
        if (repository == null || marketCalculator == null) return;
        DynamicMarketCalculator.MarketItemState state = marketCalculator.getState(materialName);
        if (state != null) {
            repository.saveMarketState(materialName, state.buys, state.sells);
        }
    }

    public DynamicMarketCalculator getMarketCalculator() {
        return marketCalculator;
    }
}
