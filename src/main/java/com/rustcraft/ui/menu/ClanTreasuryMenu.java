package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanPermission;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 27-slot Clan Treasury panel: live balance, next cycle tax estimate (with TAX_BREAK discount),
 * quick deposit/withdraw buttons (100 / 1k / 10k) and custom chat-prompt amounts.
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
                es ? "<money><bold>💰 Tesorería · " + clan.getTag() + "</bold></money>"
                   : "<money><bold>💰 Treasury · " + clan.getTag() + "</bold></money>"
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillBorder(Material.GRAY_STAINED_GLASS_PANE);

        BigDecimal territoryVal = clan.getCachedTerritoryValue();
        double taxRate = manager.getConfigService().getTerritoryTaxRate();
        if (manager.getProgressionService() != null) {
            taxRate *= (1.0 - manager.getProgressionService().getTaxDiscount(clan));
        }
        BigDecimal estTax = territoryVal.multiply(BigDecimal.valueOf(taxRate)).setScale(2, RoundingMode.HALF_UP);

        boolean vaultOk = manager.getEconomyService().isVaultAvailable();
        boolean canWithdraw = clan.hasPermission(viewer.getUniqueId(), ClanPermission.WITHDRAW);

        // Summary (slot 4)
        setItem(MenuLayout.TREASURY_SUMMARY, ItemBuilder.of(Material.GOLD_BLOCK)
                .name(es ? "<money><bold>💰 Saldo de Tesorería</bold></money>" : "<money><bold>💰 Treasury Balance</bold></money>")
                .lore(
                        (es ? "<metal>Disponible:</metal> <money>" : "<metal>Available:</metal> <money>")
                                + manager.getLocalizationService().formatMoney(clan.getBalance()) + "</money>",
                        (es ? "<metal>Valor del territorio:</metal> <warn>" : "<metal>Territory value:</metal> <warn>")
                                + manager.getLocalizationService().formatMoney(territoryVal) + "</warn>",
                        (es ? "<metal>Impuesto estimado:</metal> <blood>" : "<metal>Estimated cycle tax:</metal> <blood>")
                                + manager.getLocalizationService().formatMoney(estTax) + "</blood> <metal>(" + Math.round(taxRate * 100) + "%)</metal>",
                        vaultOk ? (es ? "<rad>✔ Vault conectado</rad>" : "<rad>✔ Vault linked</rad>")
                                : (es ? "<blood>✖ Vault no detectado</blood>" : "<blood>✖ Vault not detected</blood>")
                )
                .glow(true)
                .hideAll()
                .build());

        // Center divider between Withdraw (left) and Deposit (right)
        setItem(MenuLayout.TREASURY_CENTER_DIVIDER, ItemBuilder.pane(Material.BLACK_STAINED_GLASS_PANE).build());

        // Quick Withdraws on LEFT (less near center -> more outside: 12=-100, 11=-1k, 10=-10k)
        addWithdrawButton(MenuLayout.TREASURY_WD_100, 100.0, Material.ORANGE_DYE, canWithdraw, es);
        addWithdrawButton(MenuLayout.TREASURY_WD_1K, 1000.0, Material.GOLD_INGOT, canWithdraw, es);
        addWithdrawButton(MenuLayout.TREASURY_WD_10K, 10000.0, Material.NETHERITE_INGOT, canWithdraw, es);

        setItem(MenuLayout.TREASURY_WD_CUSTOM, ItemBuilder.of(canWithdraw ? Material.WRITABLE_BOOK : Material.GRAY_DYE)
                .name(canWithdraw
                        ? (es ? "<blood><bold>- Retirar Personalizado</bold></blood>" : "<blood><bold>- Custom Withdraw</bold></blood>")
                        : (es ? "<metal>- Retirar (Sin permiso)</metal>" : "<metal>- Withdraw (No permission)</metal>"))
                .lore(canWithdraw
                        ? (es ? "<metal>Escribe la cantidad exacta en el chat</metal>" : "<metal>Type exact amount in chat</metal>")
                        : (es ? "<blood>Requiere permiso WITHDRAW en tu rol</blood>" : "<blood>Requires WITHDRAW role permission</blood>"))
                .hideAll()
                .build(), canWithdraw ? (p, c) -> promptAmount(p, false) : (p, c) -> manager.playErrorSound(p));

        // Quick Deposits on RIGHT (less near center -> more outside: 14=+100, 15=+1k, 16=+10k)
        addDepositButton(MenuLayout.TREASURY_DEP_100, 100.0, Material.LIME_DYE, es);
        addDepositButton(MenuLayout.TREASURY_DEP_1K, 1000.0, Material.EMERALD, es);
        addDepositButton(MenuLayout.TREASURY_DEP_10K, 10000.0, Material.EMERALD_BLOCK, es);

        setItem(MenuLayout.TREASURY_DEP_CUSTOM, ItemBuilder.of(Material.NAME_TAG)
                .name(es ? "<rad><bold>+ Depositar Personalizado</bold></rad>" : "<rad><bold>+ Custom Deposit</bold></rad>")
                .lore(es ? "<metal>Escribe la cantidad exacta en el chat</metal>" : "<metal>Type exact amount in chat</metal>")
                .hideAll()
                .build(), (p, c) -> promptAmount(p, true));

        setItem(MenuLayout.TREASURY_BACK, ItemBuilder.of(Material.ARROW)
                .name(es ? "<warn>« Volver</warn>" : "<warn>« Back</warn>")
                .hideAll()
                .build(), (p, c) -> new ClanMainMenu(manager, p, clan).open());
    }

    private void addDepositButton(int slot, double amount, Material mat, boolean es) {
        String amtStr = manager.getLocalizationService().formatMoney(amount);
        setItem(slot, ItemBuilder.of(mat)
                .name("<rad><bold>+ " + amtStr + "</bold></rad>")
                .lore(es ? "<metal>Deposita en la tesorería del clan</metal>" : "<metal>Deposit into clan treasury</metal>")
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
                        ? (es ? "<metal>Retira de la tesorería del clan</metal>" : "<metal>Withdraw from clan treasury</metal>")
                        : (es ? "<blood>Requiere permiso WITHDRAW en tu rol</blood>" : "<blood>Requires WITHDRAW role permission</blood>"))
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
            } catch (NumberFormatException ex) {
                manager.getLocalizationService().sendMessage(p, "invalid-number");
                manager.playErrorSound(p);
            }
        });
    }
}
