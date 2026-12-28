package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanPermission;
import com.rustcraft.ui.CustomModelIds;
import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 27-slot Clan Treasury panel aligned with PipirodMC Industrial UI.
 */
public class ClanTreasuryMenu extends Menu {
    private final Clan clan;

    public ClanTreasuryMenu(MenuManager manager, Player viewer, Clan clan) {
        super(manager, viewer);
        this.clan = clan;
    }

    @Override
    public int getSize() {
        return MenuLayout.TREASURY_SIZE;
    }

    @Override
    public Component getTitle() {
        boolean es = manager.isSpanish();
        return manager.getLocalizationService().parse(
                Theme.clanTitle(clan.getTag(), es ? "Tesorería" : "Treasury")
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillIndustrialFrame();

        BigDecimal territoryVal = clan.getCachedTerritoryValue();
        double taxRate = manager.getConfigService().getTerritoryTaxRate();
        if (manager.getProgressionService() != null) {
            taxRate *= (1.0 - manager.getProgressionService().getTaxDiscount(clan));
        }
        BigDecimal estTax = territoryVal.multiply(BigDecimal.valueOf(taxRate)).setScale(2, RoundingMode.HALF_UP);

        boolean vaultOk = manager.getEconomyService().isVaultAvailable();
        boolean canWithdraw = clan.hasPermission(viewer.getUniqueId(), ClanPermission.WITHDRAW);

        // Summary (slot 4)
        setItem(MenuLayout.TREASURY_SUMMARY, ItemBuilder.of(Material.GOLD_INGOT)
                .customModelData(CustomModelIds.UI_CLAN_TREASURY)
                .name(es ? "<money><bold>SALDO DE TESORERÍA</bold></money>" : "<money><bold>TREASURY BALANCE</bold></money>")
                .lore(
                        es ? "<dark_gray>▪ Banco de Chatarra</dark_gray>" : "<dark_gray>▪ Clan Bank</dark_gray>",
                        "",
                        (es ? "<metal>▪ Disponible:</metal> <money>" : "<metal>▪ Available:</metal> <money>")
                                + manager.getLocalizationService().formatMoney(clan.getBalance()) + "</money>",
                        (es ? "<metal>▪ Valor territorial:</metal> <warn>" : "<metal>▪ Territory value:</metal> <warn>")
                                + manager.getLocalizationService().formatMoney(territoryVal) + "</warn>",
                        (es ? "<metal>▪ Impuesto estimado:</metal> <blood>" : "<metal>▪ Estimated cycle tax:</metal> <blood>")
                                + manager.getLocalizationService().formatMoney(estTax) + "</blood> <metal>(" + Math.round(taxRate * 100) + "%)</metal>",
                        vaultOk ? (es ? "<rad>✔ Vault conectado</rad>" : "<rad>✔ Vault linked</rad>")
                                : (es ? "<blood>✖ Vault no detectado</blood>" : "<blood>✖ Vault not detected</blood>")
                )
                .glow(true)
                .hideAll()
                .build());

        // Center divider between Withdraw (left) and Deposit (right)
        setItem(MenuLayout.TREASURY_CENTER_DIVIDER, ItemBuilder.pane(Material.GRAY_STAINED_GLASS_PANE).build());

        // Quick Withdraws on LEFT (12=-100, 11=-1k, 10=-10k)
        addWithdrawButton(MenuLayout.TREASURY_WD_100, 100.0, Material.ORANGE_DYE, canWithdraw, es);
        addWithdrawButton(MenuLayout.TREASURY_WD_1K, 1000.0, Material.GOLD_INGOT, canWithdraw, es);
        addWithdrawButton(MenuLayout.TREASURY_WD_10K, 10000.0, Material.NETHERITE_INGOT, canWithdraw, es);

        setItem(MenuLayout.TREASURY_WD_CUSTOM, ItemBuilder.of(canWithdraw ? Material.WRITABLE_BOOK : Material.GRAY_DYE)
                .name(canWithdraw
                        ? (es ? "<blood><bold>- RETIRAR PERSONALIZADO</bold></blood>" : "<blood><bold>- CUSTOM WITHDRAW</bold></blood>")
                        : (es ? "<metal>- RETIRAR (SIN PERMISO)</metal>" : "<metal>- WITHDRAW (NO PERM)</metal>"))
                .lore(canWithdraw
                        ? (es ? "<yellow>▸ Clic para escribir cantidad en chat</yellow>" : "<yellow>▸ Click to type amount in chat</yellow>")
                        : (es ? "<blood>✖ Requiere permiso WITHDRAW</blood>" : "<blood>✖ Requires WITHDRAW permission</blood>"))
                .hideAll()
                .build(), canWithdraw ? (p, c) -> promptAmount(p, false) : (p, c) -> manager.playErrorSound(p));

        // Quick Deposits on RIGHT (14=+100, 15=+1k, 16=+10k)
        addDepositButton(MenuLayout.TREASURY_DEP_100, 100.0, Material.LIME_DYE, es);
        addDepositButton(MenuLayout.TREASURY_DEP_1K, 1000.0, Material.EMERALD, es);
        addDepositButton(MenuLayout.TREASURY_DEP_10K, 10000.0, Material.EMERALD_BLOCK, es);

        setItem(MenuLayout.TREASURY_DEP_CUSTOM, ItemBuilder.of(Material.NAME_TAG)
                .name(es ? "<rad><bold>+ DEPOSITAR PERSONALIZADO</bold></rad>" : "<rad><bold>+ CUSTOM DEPOSIT</bold></rad>")
                .lore(es ? "<yellow>▸ Clic para escribir cantidad en chat</yellow>" : "<yellow>▸ Click to type amount in chat</yellow>")
                .hideAll()
                .build(), (p, c) -> promptAmount(p, true));

        setFooterDock(() -> new ClanMainMenu(manager, viewer, clan).open(),
                es ? "<warn><bold>« Volver al Clan</bold></warn>" : "<warn><bold>« Back to Clan</bold></warn>",
                true, true);
    }

    private void addDepositButton(int slot, double amount, Material mat, boolean es) {
        String amtStr = manager.getLocalizationService().formatMoney(amount);
        setItem(slot, ItemBuilder.of(mat)
                .name("<rad><bold>+ " + amtStr + "</bold></rad>")
                .lore(es ? "<metal>▸ Deposita en la tesorería del clan</metal>" : "<metal>▸ Deposit into clan treasury</metal>")
                .hideAll()
                .build(), (p, c) -> {
            if (!p.hasPermission("rustcraft.clan.deposit")) {
                manager.getLocalizationService().sendMessage(p, "no-permission");
                manager.playErrorSound(p);
                return;
            }
            if (manager.getEconomyService().depositToClan(p, amount)) {
                manager.playConfirmSound(p);
                refresh();
            } else {
                manager.playErrorSound(p);
            }
        });
    }

    private void addWithdrawButton(int slot, double amount, Material mat, boolean allowed, boolean es) {
        String amtStr = manager.getLocalizationService().formatMoney(amount);
        setItem(slot, ItemBuilder.of(allowed ? mat : Material.GRAY_DYE)
                .name((allowed ? "<blood><bold>- " : "<metal>- ") + amtStr + (allowed ? "</bold></blood>" : "</metal>"))
                .lore(allowed
                        ? (es ? "<metal>▸ Retira de la tesorería del clan</metal>" : "<metal>▸ Withdraw from clan treasury</metal>")
                        : (es ? "<blood>✖ Requiere permiso WITHDRAW</blood>" : "<blood>✖ Requires WITHDRAW permission</blood>"))
                .hideAll()
                .build(), (p, c) -> {
            if (!allowed || !p.hasPermission("rustcraft.clan.withdraw")) {
                if (!p.hasPermission("rustcraft.clan.withdraw")) {
                    manager.getLocalizationService().sendMessage(p, "no-permission");
                }
                manager.playErrorSound(p);
                return;
            }
            if (manager.getEconomyService().withdrawFromClan(p, amount)) {
                manager.playConfirmSound(p);
                refresh();
            } else {
                manager.playErrorSound(p);
            }
        });
    }

    private void promptAmount(Player p, boolean deposit) {
        p.closeInventory();
        String actionKey = deposit ? "gui-action-deposit" : "gui-action-withdraw";
        String actionWord = manager.getLocalizationService().getRaw(actionKey);
        manager.getLocalizationService().sendMessage(p, "gui-prompt-amount", "{ACTION}", actionWord);

        manager.getChatPromptManager().prompt(p, 20, input -> {
            try {
                double val = Double.parseDouble(input.replace(",", "."));
                if (deposit) {
                    manager.getEconomyService().depositToClan(p, val);
                } else {
                    manager.getEconomyService().withdrawFromClan(p, val);
                }
                new ClanTreasuryMenu(manager, p, clan).open();
            } catch (NumberFormatException ex) {
                manager.getLocalizationService().sendMessage(p, "invalid-number");
                manager.playErrorSound(p);
            }
        });
    }
}
