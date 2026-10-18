package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.domain.service.DynamicMarketCalculator;
import com.rustcraft.domain.service.TerritoryValuationService;
import com.rustcraft.storage.SqliteClanRepository;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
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

    private Economy vaultEconomy;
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
        if (Bukkit.getPluginManager().getPlugin("Vault") != null) {
            RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager().getRegistration(Economy.class);
            if (rsp != null) {
                this.vaultEconomy = rsp.getProvider();
                logger.info("[Vault] Economy provider linked: " + vaultEconomy.getName());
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

    public boolean depositToClan(Player player, double amount) {
        if (amount <= 0) {
            player.sendMessage(ChatColor.RED + "La cantidad debe ser mayor que 0.");
            return false;
        }

        Clan clan = clanService.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(player, "clan-not-in-clan");
            return false;
        }

        if (vaultEconomy != null) {
            if (!vaultEconomy.has(player, amount)) {
                player.sendMessage(ChatColor.RED + "No tienes suficiente dinero personal ($" + String.format("%.2f", amount) + ") en tu cuenta.");
                return false;
            }
            vaultEconomy.withdrawPlayer(player, amount);
        }

        clan.deposit(amount);
        repository.saveClan(clan);

        player.sendMessage(ChatColor.GREEN + "Has depositado " + ChatColor.GOLD + "$" + String.format("%.2f", amount) + ChatColor.GREEN + " en la tesorería del clan.");
        clanService.broadcastToClan(clan, ChatColor.GRAY + "[Tesorería] " + ChatColor.YELLOW + player.getName() + " depositó $" + String.format("%.2f", amount) + " (Saldo: $" + String.format("%.2f", clan.getBalance()) + ")");
        return true;
    }

    public boolean withdrawFromClan(Player player, double amount) {
        if (amount <= 0) {
            player.sendMessage(ChatColor.RED + "La cantidad debe ser mayor que 0.");
            return false;
        }

        Clan clan = clanService.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(player, "clan-not-in-clan");
            return false;
        }

        ClanMember member = clan.getMember(player.getUniqueId());
        if (!member.getRole().isAtLeast(ClanRole.OFFICER)) {
            localizationService.sendMessage(player, "no-permission");
            return false;
        }

        if (clan.getBalance() < amount) {
            player.sendMessage(ChatColor.RED + "El clan no tiene suficiente saldo disponible ($" + String.format("%.2f", clan.getBalance()) + ").");
            return false;
        }

        clan.withdraw(amount);
        repository.saveClan(clan);

        if (vaultEconomy != null) {
            vaultEconomy.depositPlayer(player, amount);
        }

        player.sendMessage(ChatColor.GREEN + "Has retirado " + ChatColor.GOLD + "$" + String.format("%.2f", amount) + ChatColor.GREEN + " de la tesorería.");
        clanService.broadcastToClan(clan, ChatColor.GRAY + "[Tesorería] " + ChatColor.YELLOW + player.getName() + " retiró $" + String.format("%.2f", amount) + " (Saldo: $" + String.format("%.2f", clan.getBalance()) + ")");
        return true;
    }

    public void processTerritoryTax(Clan clan, BigDecimal territoryValue) {
        double taxRate = plugin.getConfig().getDouble("economy.territory-tax-rate", 0.05);
        TerritoryValuationService.TaxCalculationResult tax = new TerritoryValuationService(null).calculateTax(territoryValue, taxRate);

        double amountDue = tax.payableTax().doubleValue();
        if (amountDue > 0) {
            if (clan.getBalance() >= amountDue) {
                clan.withdraw(amountDue);
                repository.saveClan(clan);
                clanService.broadcastToClan(clan, ChatColor.YELLOW + "[Impuesto Territorial] Se han cobrado $" + String.format("%.2f", amountDue) + " de la tesorería (Valor base: $" + territoryValue + ").");
            } else {
                clan.setBalance(0.0);
                repository.saveClan(clan);
                clanService.broadcastToClan(clan, ChatColor.RED + "[Impuesto Territorial] Fondos insuficientes para pagar el impuesto. El saldo ha quedado a cero.");
            }
        }
    }

    public void transferWarPlunder(Clan winner, Clan loser) {
        double plunderRate = plugin.getConfig().getDouble("economy.war-plunder-percentage", 0.25);
        double stolen = loser.getBalance() * plunderRate;
        if (stolen > 0) {
            loser.withdraw(stolen);
            winner.deposit(stolen);
            repository.saveClan(winner);
            repository.saveClan(loser);

            clanService.broadcastToClan(winner, ChatColor.GOLD + "¡Botín de guerra obtenido! Has saqueado $" + String.format("%.2f", stolen) + " de " + loser.getName() + ".");
            clanService.broadcastToClan(loser, ChatColor.RED + "¡Botín perdido! El clan " + winner.getName() + " ha saqueado $" + String.format("%.2f", stolen) + " de tu tesorería.");
        }
    }

    public boolean addBounty(Player setter, Player target, double amount) {
        if (amount <= 0) return false;

        if (vaultEconomy != null) {
            if (!vaultEconomy.has(setter, amount)) {
                setter.sendMessage(ChatColor.RED + "No tienes suficiente dinero personal ($" + amount + ") para fijar esta recompensa.");
                return false;
            }
            vaultEconomy.withdrawPlayer(setter, amount);
        }

        bounties.put(target.getUniqueId(), bounties.getOrDefault(target.getUniqueId(), 0.0) + amount);

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(ChatColor.DARK_RED + "[Recompensa] " + ChatColor.YELLOW + setter.getName() +
                    ChatColor.RED + " ha puesto un precio de " + ChatColor.GOLD + "$" + String.format("%.2f", amount) +
                    ChatColor.RED + " sobre la cabeza de " + ChatColor.YELLOW + target.getName() + "!");
        }
        return true;
    }

    public void claimBounty(Player killer, Player victim) {
        Double bounty = bounties.remove(victim.getUniqueId());
        if (bounty != null && bounty > 0) {
            if (vaultEconomy != null) {
                vaultEconomy.depositPlayer(killer, bounty);
            }
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendMessage(ChatColor.GOLD + "[Recompensa Cobrada] " + ChatColor.YELLOW + killer.getName() +
                        ChatColor.GREEN + " cobró la recompensa de " + ChatColor.GOLD + "$" + String.format("%.2f", bounty) +
                        ChatColor.GREEN + " por abatir a " + ChatColor.YELLOW + victim.getName() + "!");
            }
        }
    }

    public DynamicMarketCalculator getMarketCalculator() {
        return marketCalculator;
    }

    public Economy getVaultEconomy() {
        return vaultEconomy;
    }
}
