package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.service.DynamicMarketCalculator;
import com.rustcraft.service.EconomyService;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * 54-slot Clan Dynamic Market & Tactical Armory Shop GUI (fully configurable in config.yml -> shop:).
 * Top rows: Dynamic resource buy/sell with persisted trend arrows (▲/▼).
 * Bottom rows: RustCraft+ special tactical items gated by clan level.
 */
public class ClanShopMenu extends Menu {
    private final Clan clan;

    public ClanShopMenu(MenuManager manager, Player viewer, Clan clan) {
        super(manager, viewer);
        this.clan = clan;
    }

    @Override
    public int getSize() {
        return MenuLayout.LIST_SIZE;
    }

    @Override
    public Component getTitle() {
        boolean es = manager.isSpanish();
        return manager.getLocalizationService().parse(
                es ? "<rad><bold>🛒 Mercado · " + clan.getTag() + "</bold></rad>"
                   : "<rad><bold>🛒 Market · " + clan.getTag() + "</bold></rad>"
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillBorder(Material.GRAY_STAINED_GLASS_PANE);

        DynamicMarketCalculator market = manager.getEconomyService().getMarketCalculator();
        boolean vaultOk = manager.getEconomyService().isVaultAvailable();

        setItem(4, ItemBuilder.of(Material.EMERALD_BLOCK)
                .name(es ? "<rad><bold>🛒 Mercado</bold></rad>" : "<rad><bold>🛒 Market</bold></rad>")
                .lore(
                        (es ? "<metal>Nivel del clan:</metal> <warn>" : "<metal>Clan level:</metal> <warn>") + clan.getLevel() + "</warn>",
                        vaultOk ? (es ? "<rad>✔ Vault activo (tendencia persistente)</rad>" : "<rad>✔ Vault active (persistent pricing)</rad>")
                                : (es ? "<blood>✖ Vault no detectado</blood>" : "<blood>✖ Vault not detected</blood>")
                )
                .hideAll()
                .build());

        // Dynamic resource slots (rows 2 & 3: up to 14 resources from config.yml)
        List<Material> resources = manager.getEconomyService().getMarketMaterials();
        int[] resSlots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
        for (int i = 0; i < resources.size() && i < resSlots.length; i++) {
            Material mat = resources.get(i);
            double buy = market.getCurrentBuyPrice(mat.name()).doubleValue();
            double sell = market.getCurrentSellPrice(mat.name()).doubleValue();
            double mult = market.getCurrentMultiplier(mat.name());

            String trend;
            if (mult > 1.03) trend = "<rad>▲ +" + Math.round((mult - 1.0) * 100) + "%</rad>";
            else if (mult < 0.97) trend = "<blood>▼ " + Math.round((mult - 1.0) * 100) + "%</blood>";
            else trend = "<metal>● 0%</metal>";

            setItem(resSlots[i], ItemBuilder.of(mat)
                    .name("<white><bold>" + mat.name() + "</bold></white> " + trend)
                    .lore(
                            (es ? "<metal>Compra:</metal> <money>" : "<metal>Buy:</metal> <money>")
                                    + manager.getLocalizationService().formatMoney(buy) + "</money>",
                            (es ? "<metal>Venta:</metal> <rad>" : "<metal>Sell:</metal> <rad>")
                                    + manager.getLocalizationService().formatMoney(sell) + "</rad>",
                            "",
                            es ? "<warn>Clic izq.: Comprar ×1 · Shift+Izq: ×16</warn>" : "<warn>Left: Buy ×1 · Shift+Left: ×16</warn>",
                            es ? "<rad>Clic der.: Vender ×1 · Shift+Der: ×16</rad>" : "<rad>Right: Sell ×1 · Shift+Right: ×16</rad>"
                    )
                    .hideAll()
                    .build(), (p, click) -> {
                int qty = click.isShiftClick() ? 16 : 1;
                boolean ok;
                if (click.isRightClick()) {
                    ok = manager.getEconomyService().sellMarketItem(p, clan, mat, qty);
                } else {
                    ok = manager.getEconomyService().buyMarketItem(p, clan, mat, qty);
                }
                if (ok) {
                    manager.playConfirmSound(p);
                    refresh();
                } else {
                    manager.playErrorSound(p);
                }
            });
        }

        // Tactical Armory items (rows 4 & 5: up to 14 offers from config.yml)
        List<EconomyService.TacticalOffer> offers = manager.getEconomyService().getTacticalOffers();
        int[] tacSlots = {28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};
        for (int i = 0; i < offers.size() && i < tacSlots.length; i++) {
            EconomyService.TacticalOffer offer = offers.get(i);
            boolean unlocked = clan.getLevel() >= offer.minLevel();

            setItem(tacSlots[i], ItemBuilder.of(offer.icon())
                    .customModelData(offer.cmd())
                    .name((unlocked ? "<rust><bold>" : "<metal>") + (es ? offer.nameEs() : offer.nameEn()) + (unlocked ? "</bold></rust>" : "</metal>"))
                    .lore(
                            (es ? "<metal>Precio:</metal> <money>" : "<metal>Price:</metal> <money>")
                                    + manager.getLocalizationService().formatMoney(offer.price()) + "</money>",
                            (es ? "<metal>Nivel mínimo:</metal> " : "<metal>Min level:</metal> ")
                                    + (unlocked ? "<rad>Nv " + offer.minLevel() + " ✔</rad>" : "<blood>Nv " + offer.minLevel() + " ✖</blood>"),
                            "",
                            unlocked
                                    ? (es ? "<rad>▶ Clic para comprar</rad>" : "<rad>▶ Click to purchase</rad>")
                                    : (es ? "<blood>Sube tu clan de nivel para desbloquear</blood>" : "<blood>Level up clan to unlock</blood>")
                    )
                    .glow(unlocked)
                    .hideAll()
                    .build(), (p, click) -> {
                if (manager.getEconomyService().buyTacticalItem(p, clan, offer.key(), offer.price(), offer.minLevel())) {
                    manager.playConfirmSound(p);
                } else {
                    manager.playErrorSound(p);
                }
            });
        }

        setItem(MenuLayout.LIST_BACK, ItemBuilder.of(Material.ARROW)
                .name(es ? "<warn>« Volver</warn>" : "<warn>« Back</warn>")
                .hideAll()
                .build(), (p, c) -> new ClanMainMenu(manager, p, clan).open());
    }
}
