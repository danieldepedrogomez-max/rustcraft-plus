package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.service.ResupplyService;
import com.rustcraft.ui.Bars;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.Map;

/**
 * 54-slot Clan Maintenance (Resupply) panel.
 * Displays required materials with progress bars, glint when satisfied,
 * live remaining-time clock, and a button to render territory border particles.
 */
public class ClanMaintenanceMenu extends Menu {
    private final Clan clan;

    public ClanMaintenanceMenu(MenuManager manager, Player viewer, Clan clan) {
        super(manager, viewer);
        this.clan = clan;
    }

    @Override
    public int getSize() {
        return MenuLayout.MAINT_SIZE;
    }

    @Override
    public Component getTitle() {
        boolean es = manager.isSpanish();
        return manager.getLocalizationService().parse(
                es ? "<rust><bold>🧱 Mantenimiento · " + clan.getTag() + "</bold></rust>"
                   : "<rust><bold>🧱 Maintenance · " + clan.getTag() + "</bold></rust>"
        );
    }

    @Override
    public boolean supportsLiveRefresh() {
        return true;
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        ResupplyService.ResupplyNeedsReport report = manager.getResupplyService().getNeedsReport(clan);

        fillBorder(report.isProtected() ? Material.GRAY_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE);

        // Top Clock (slot 4)
        String statusLine;
        if (report.isDragonEggProtected()) {
            statusLine = es ? "<relic>★ Protección Indefinida (Huevo de Dragón)</relic>"
                            : "<relic>★ Indefinite Protection (Dragon Egg)</relic>";
        } else if (report.isProtected()) {
            statusLine = (es ? "<rad>🛡 Protegido por: <warn>" : "<rad>🛡 Protected for: <warn>")
                    + report.remainingTimeString() + "</warn></rad>";
        } else {
            statusLine = es ? "<blood>⚠ ¡VENCIDO! Territorio vulnerable</blood>"
                            : "<blood>⚠ EXPIRED! Territory vulnerable</blood>";
        }

        long cycleMillis = manager.getConfigService().getResupplyCycleSeconds() * 1000L;
        long remMillis = Math.max(0L, clan.getResupplyExpiresAt() - System.currentTimeMillis());
        double timeRatio = report.isDragonEggProtected() ? 1.0 : (cycleMillis > 0 ? Math.min(1.0, (double) remMillis / cycleMillis) : 0.0);

        setItem(MenuLayout.MAINT_CLOCK, ItemBuilder.of(Material.CLOCK)
                .name(es ? "<warn><bold>⏱ Mantenimiento de la Base</bold></warn>" : "<warn><bold>⏱ Base Maintenance</bold></warn>")
                .lore(
                        statusLine,
                        (es ? "<metal>Ciclos cubiertos en barril:</metal> <rad>" : "<metal>Full cycles in barrel:</metal> <rad>")
                                + report.fullCyclesCovered() + "</rad>"
                                + (report.limitingMaterial() != null
                                ? (es ? " <metal>(limita: <warn>" + report.limitingMaterial() + "</warn>)</metal>" : " <metal>(limited by: <warn>" + report.limitingMaterial() + "</warn>)</metal>")
                                : ""),
                        (es ? "<metal>Construcción:</metal> <white>" : "<metal>Footprint:</metal> <white>")
                                + report.footprint().totalBuildingBlocks() + " blk · "
                                + report.footprint().containers() + (es ? " cofres/barriles</white>" : " containers</white>"),
                        Bars.miniBar(timeRatio, 10),
                        es ? "<metal>Mete más recursos en el Barril para sumar horas.</metal>"
                           : "<metal>Store more items in the Clan Barrel to stack hours.</metal>"
                )
                .glow(!report.isProtected())
                .hideAll()
                .build());

        // Required material items
        int[] contentSlots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34
        };
        int idx = 0;
        for (Map.Entry<String, Integer> entry : report.requiredItems().entrySet()) {
            if (idx >= contentSlots.length) break;
            String matName = entry.getKey();
            int required = entry.getValue();
            int have = report.currentItems().getOrDefault(matName, 0);
            int missing = report.missingItems().getOrDefault(matName, 0);
            boolean complete = missing <= 0;
            double ratio = required > 0 ? Math.min(1.0, (double) have / required) : 1.0;

            Material mat = Material.matchMaterial(matName);
            if (mat == null || !mat.isItem()) mat = Material.PAPER;

            setItem(contentSlots[idx++], ItemBuilder.of(mat)
                    .amount(complete ? 1 : Math.min(64, missing))
                    .name((complete ? "<rad>✔ " : "<blood>✖ ") + "<white>" + matName + "</white>" + (complete ? "</rad>" : "</blood>"))
                    .lore(
                            (es ? "<metal>En cofre:</metal> <white>" : "<metal>In chest:</metal> <white>") + have + "/" + required + "</white>",
                            Bars.miniBar(ratio, 10),
                            complete
                                    ? (es ? "<rad>Completado para el próximo ciclo</rad>" : "<rad>Ready for next cycle</rad>")
                                    : (es ? "<blood>Faltan: <warn>" + missing + "</warn></blood>" : "<blood>Missing: <warn>" + missing + "</warn></blood>")
                    )
                    .glow(complete)
                    .hideAll()
                    .build());
        }

        // Border Particles button (slot 48)
        setItem(MenuLayout.MAINT_BORDER_BTN, ItemBuilder.of(Material.GLOWSTONE_DUST)
                .name(es ? "<rad><bold>✦ Marcar Frontera</bold></rad>" : "<rad><bold>✦ Show Territory Border</bold></rad>")
                .lore(es ? "<metal>Muestra partículas en tu perímetro durante 10s</metal>"
                         : "<metal>Displays border particles for 10 seconds</metal>")
                .hideAll()
                .build(), (p, c) -> {
            p.closeInventory();
            if (manager.getWorldEffectsService() != null) {
                manager.getWorldEffectsService().showBorder(p, clan);
            }
        });

        setItem(MenuLayout.MAINT_BACK, ItemBuilder.of(Material.ARROW)
                .name(es ? "<warn>« Volver</warn>" : "<warn>« Back</warn>")
                .hideAll()
                .build(), (p, c) -> new ClanMainMenu(manager, p, clan).open());
    }
}
