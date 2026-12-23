package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.domain.service.ClanLevelCurve;
import com.rustcraft.ui.Bars;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * 27-slot Clan Info panel: level progress, combat stats, economy, coordinates (click to paste).
 */
public class ClanInfoMenu extends Menu {
    private final Clan clan;

    public ClanInfoMenu(MenuManager manager, Player viewer, Clan clan) {
        super(manager, viewer);
        this.clan = clan;
    }

    @Override
    public int getSize() {
        return MenuLayout.INFO_SIZE;
    }

    @Override
    public Component getTitle() {
        boolean es = manager.isSpanish();
        return manager.getLocalizationService().parse(
                (es ? "<rust><bold>📜 Info · " : "<rust><bold>📜 Info · ") + clan.getName() + "</bold></rust>"
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillBorder(Material.GRAY_STAINED_GLASS_PANE);

        int level = clan.getLevel();
        int maxLevel = ClanLevelCurve.MAX_LEVEL;
        int currentRadius = clan.getTerritory() != null
                ? clan.getTerritory().getRadius()
                : manager.getProgressionService().getEffectiveRadius(clan);
        int nextRadius = manager.getConfigService().getNextLevelRadius(level)
                + (manager.getProgressionService().getEffectiveRadius(clan) - manager.getConfigService().getRadiusForLevel(level));
        double xpRatio = ClanLevelCurve.progressToNextLevel(clan.getXp());
        long nextXp = ClanLevelCurve.xpRequiredForLevel(Math.min(maxLevel, level + 1));
        String dateStr = new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date(clan.getCreatedAt()));

        setItem(MenuLayout.INFO_LEVEL, ItemBuilder.of(Material.EXPERIENCE_BOTTLE)
                .name(es ? "<warn><bold>★ Nivel y Progreso</bold></warn>" : "<warn><bold>★ Level & Progress</bold></warn>")
                .lore(
                        (es ? "<metal>Nivel actual:</metal> <warn>" : "<metal>Current level:</metal> <warn>") + level + "/" + maxLevel + "</warn>",
                        (es ? "<metal>XP:</metal> <white>" : "<metal>XP:</metal> <white>") + clan.getXp() + "/" + nextXp + "</white> <metal>· ★ " + clan.getPoints() + " pts</metal>",
                        Bars.miniBar(xpRatio, 10),
                        (es ? "<metal>Radio actual:</metal> <white>" : "<metal>Current radius:</metal> <white>") + currentRadius + "</white>",
                        (es ? "<metal>Siguiente radio:</metal> <rad>" : "<metal>Next radius:</metal> <rad>") + nextRadius + "</rad>",
                        (es ? "<metal>Fundado:</metal> <white>" : "<metal>Founded:</metal> <white>") + dateStr + "</white>"
                )
                .hideAll()
                .build());

        String leaderName = clan.getLeader().map(ClanMember::getName).orElse("—");
        setItem(MenuLayout.INFO_COMBAT, ItemBuilder.of(Material.IRON_SWORD)
                .name(es ? "<blood><bold>⚔ Historial de Combate</bold></blood>" : "<blood><bold>⚔ Combat Record</bold></blood>")
                .lore(
                        (es ? "<metal>Líder:</metal> <white>" : "<metal>Leader:</metal> <white>") + leaderName + "</white>",
                        (es ? "<metal>Bajas totales:</metal> <white>" : "<metal>Total kills:</metal> <white>") + clan.getKills() + "</white>",
                        (es ? "<metal>Guerras ganadas:</metal> <rad>" : "<metal>Wars won:</metal> <rad>") + clan.getWarWins() + "</rad>",
                        (es ? "<metal>Guerras perdidas:</metal> <blood>" : "<metal>Wars lost:</metal> <blood>") + clan.getWarLosses() + "</blood>"
                )
                .hideAll()
                .build());

        setItem(MenuLayout.INFO_ECONOMY, ItemBuilder.of(Material.EMERALD)
                .name(es ? "<money><bold>💰 Riqueza Territorial</bold></money>" : "<money><bold>💰 Territory Wealth</bold></money>")
                .lore(
                        (es ? "<metal>Tesorería:</metal> <money>" : "<metal>Treasury:</metal> <money>")
                                + manager.getLocalizationService().formatMoney(clan.getBalance()) + "</money>",
                        (es ? "<metal>Valor del cofre:</metal> <warn>" : "<metal>Chest value:</metal> <warn>")
                                + manager.getLocalizationService().formatMoney(clan.getCachedTerritoryValue()) + "</warn>",
                        clan.isDragonEggProtected()
                                ? (es ? "<relic>★ Huevo del Dragón activo</relic>" : "<relic>★ Dragon Egg active</relic>")
                                : (es ? "<metal>Sin Huevo del Dragón</metal>" : "<metal>No Dragon Egg</metal>")
                )
                .hideAll()
                .build());

        Territory t = clan.getTerritory();
        if (t != null) {
            String coords = t.getWorld() + " (" + t.getCenterX() + ", " + t.getCenterY() + ", " + t.getCenterZ() + ")";
            setItem(MenuLayout.INFO_TERRITORY, ItemBuilder.of(Material.FILLED_MAP)
                    .name(es ? "<rad><bold>🗺 Cofre y Territorio</bold></rad>" : "<rad><bold>🗺 Chest & Territory</bold></rad>")
                    .lore(
                            (es ? "<metal>Coordenadas:</metal> <white>" : "<metal>Coordinates:</metal> <white>") + coords + "</white>",
                            (es ? "<metal>Radio:</metal> <warn>" : "<metal>Radius:</metal> <warn>") + t.getRadius() + (es ? " bloques</warn>" : " blocks</warn>"),
                            "",
                            es ? "<rad>▶ Clic para copiar al chat</rad>" : "<rad>▶ Click to paste in chat</rad>"
                    )
                    .hideAll()
                    .build(), (p, c) -> {
                p.closeInventory();
                Component msg = manager.getLocalizationService().parse(
                        "<rad>📍 " + coords + "</rad> <metal>" + (es ? "(clic para sugerir)" : "(click to copy)") + "</metal>"
                ).clickEvent(ClickEvent.suggestCommand(t.getCenterX() + " " + t.getCenterY() + " " + t.getCenterZ()));
                manager.getLocalizationService().sendPrefixed(p, msg);
            });
        }

        setItem(MenuLayout.INFO_BACK, ItemBuilder.of(Material.ARROW)
                .name(es ? "<warn>« Volver</warn>" : "<warn>« Back</warn>")
                .hideAll()
                .build(), (p, c) -> new ClanMainMenu(manager, p, clan).open());
    }
}
