package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.domain.service.DynamicMarketCalculator;
import com.rustcraft.domain.service.TerritoryValuationService;
import com.rustcraft.hook.VaultHook;
import com.rustcraft.storage.SqliteClanRepository;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

public class EconomyService {
    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final LocalizationService localizationService;
    private final ClanService clanService;
    private final SqliteClanRepository repository;
    private final Logger logger;

    private VaultHook vaultHook;
    private DynamicMarketCalculator marketCalculator;
    private final Map<UUID, Double> bounties = new ConcurrentHashMap<>();

    public EconomyService(JavaPlugin plugin, ConfigService configService, LocalizationService localizationService, ClanService clanService, SqliteClanRepository repository) {
        this.plugin = plugin;
        this.configService = configService;
        this.localizationService = localizationService;
        this.clanService = clanService;
        this.repository = repository;
        this.logger = plugin.getLogger();

        setupVault();
        setupMarket();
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

    private void setupMarket() {
        // Sensitivity: 50 transactions, Min multiplier: 0.5 (-50%), Max multiplier: 2.0 (+100%)
        this.marketCalculator = new DynamicMarketCalculator(0.5, 2.0, 50.0);
        marketCalculator.registerItem("IRON_INGOT", 4.0, 2.0);
        marketCalculator.registerItem("GOLD_INGOT", 10.0, 5.0);
        marketCalculator.registerItem("DIAMOND", 100.0, 50.0);
        marketCalculator.registerItem("EMERALD", 20.0, 10.0);
        marketCalculator.registerItem("BREAD", 2.0, 0.5);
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

        String formattedAmount = String.format("%.2f", amount);
        String formattedBalance = String.format("%.2f", clan.getBalance());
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

        ClanMember member = clan.getMember(player.getUniqueId());
        if (member == null || !member.getRole().isAtLeast(ClanRole.OFFICER)) {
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
                    "{BALANCE}", String.format("%.2f", clan.getBalance()));
            return false;
        }

        if (!vaultHook.deposit(player, amount)) {
            // Rollback clan withdrawal if Vault transaction failed
            clan.deposit(amount);
            localizationService.sendMessage(player, "economy-insufficient-funds");
            return false;
        }

        repository.saveClan(clan);

        String formattedAmount = String.format("%.2f", amount);
        String formattedBalance = String.format("%.2f", clan.getBalance());
        localizationService.sendMessage(player, "economy-withdraw-success", "{AMOUNT}", formattedAmount);
        clanService.broadcastToClan(clan, "economy-treasury-withdraw-broadcast",
                "{PLAYER}", player.getName(),
                "{AMOUNT}", formattedAmount,
                "{BALANCE}", formattedBalance);
        return true;
    }

    public void processTerritoryTax(Clan clan, BigDecimal territoryValue, TerritoryValuationService valuationService) {
        double taxRate = plugin.getConfig().getDouble("economy.territory-tax-rate", 0.05);
        if (taxRate <= 0) return;

        TerritoryValuationService.TaxCalculationResult tax = valuationService.calculateTax(territoryValue, taxRate);

        double amountDue = tax.payableTax().doubleValue();
        if (amountDue > 0) {
            if (clan.withdraw(amountDue)) {
                repository.saveClan(clan);
                clanService.broadcastToClan(clan, "economy-tax-paid",
                        "{AMOUNT}", String.format("%.2f", amountDue),
                        "{VALUE}", territoryValue.toPlainString());
            } else {
                clan.setBalance(0.0);
                repository.saveClan(clan);
                clanService.broadcastToClan(clan, "economy-tax-unpaid");
            }
        }
    }

    public void rewardWarKill(Clan killerClan) {
        double reward = plugin.getConfig().getDouble("economy.kill-reward", 100.0);
        if (reward > 0) {
            killerClan.deposit(reward);
            repository.saveClan(killerClan);
        }
    }

    public void transferWarPlunder(Clan winner, Clan loser) {
        double plunderRate = Math.max(0.0, Math.min(1.0, plugin.getConfig().getDouble("economy.war-plunder-percentage", 0.25)));
        double stolen = loser.getBalance() * plunderRate;
        if (stolen > 0 && loser.withdraw(stolen)) {
            winner.deposit(stolen);
            repository.saveClan(winner);
            repository.saveClan(loser);

            String formattedStolen = String.format("%.2f", stolen);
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

        bounties.merge(target.getUniqueId(), amount, Double::sum);

        String formattedAmount = String.format("%.2f", amount);
        for (Player p : Bukkit.getOnlinePlayers()) {
            localizationService.sendMessage(p, "economy-bounty-set",
                    "{PLAYER}", setter.getName(),
                    "{AMOUNT}", formattedAmount,
                    "{TARGET}", target.getName());
        }
        return true;
    }

    public void claimBounty(Player killer, Player victim) {
        if (killer.getUniqueId().equals(victim.getUniqueId())) return;
        Double bounty = bounties.remove(victim.getUniqueId());
        if (bounty != null && bounty > 0) {
            if (isVaultAvailable()) {
                vaultHook.deposit(killer, bounty);
            }
            String formattedBounty = String.format("%.2f", bounty);
            for (Player p : Bukkit.getOnlinePlayers()) {
                localizationService.sendMessage(p, "economy-bounty-claimed",
                        "{KILLER}", killer.getName(),
                        "{AMOUNT}", formattedBounty,
                        "{VICTIM}", victim.getName());
            }
        }
    }

    public DynamicMarketCalculator getMarketCalculator() {
        return marketCalculator;
    }
}
