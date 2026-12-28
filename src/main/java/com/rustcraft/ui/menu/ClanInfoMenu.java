package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.domain.service.ClanLevelCurve;
import com.rustcraft.ui.Bars;
import com.rustcraft.ui.CustomModelIds;
import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * 27-slot Clan Info panel: level progress, combat stats, economy, coordinates.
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
                Theme.clanTitle(clan.getTag(), es ? "Información" : "Info")
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillIndustrialFrame();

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
                .name(es ? "<warn><bold>NIVEL Y PROGRESO</bold></warn>" : "<warn><bold>LEVEL & PROGRESS</bold></warn>")
                .lore(
                        es ? "<dark_gray>▪ Experiencia de Clan</dark_gray>" : "<dark_gray>▪ Clan Experience</dark_gray>",
                        "",
                        (es ? "<metal>▪ Nivel actual:</metal> <warn>" : "<metal>▪ Current level:</metal> <warn>") + level + "/" + maxLevel + "</warn>",
                        (es ? "<metal>▪ XP:</metal> <white>" : "<metal>▪ XP:</metal> <white>") + clan.getXp() + "/" + nextXp + "</white> <dark_gray>·</dark_gray> <rad>" + clan.getPoints() + " ★</rad>",
                        Bars.miniBar(xpRatio, 10),
                        (es ? "<metal>▪ Radio actual:</metal> <white>" : "<metal>▪ Current radius:</metal> <white>") + currentRadius + "</white>",
                        (es ? "<metal>▪ Siguiente radio:</metal> <rad>" : "<metal>▪ Next radius:</metal> <rad>") + nextRadius + "</rad>",
                        (es ? "<metal>▪ Fundado:</metal> <white>" : "<metal>▪ Founded:</metal> <white>") + dateStr + "</white>"
                )
                .hideAll()
                .build());

        String leaderName = clan.getLeader().map(ClanMember::getName).orElse("—");
        setItem(MenuLayout.INFO_COMBAT, ItemBuilder.of(Material.NETHERITE_SWORD)
                .customModelData(CustomModelIds.UI_CLAN_WAR)
                .name(es ? "<blood><bold>HISTORIAL DE COMBATE</bold></blood>" : "<blood><bold>COMBAT RECORD</bold></blood>")
                .lore(
                        es ? "<dark_gray>▪ Guerras y Bajas</dark_gray>" : "<dark_gray>▪ Wars & Kills</dark_gray>",
                        "",
                        (es ? "<metal>▪ Líder:</metal> <white>" : "<metal>▪ Leader:</metal> <white>") + leaderName + "</white>",
                        (es ? "<metal>▪ Bajas totales:</metal> <white>" : "<metal>▪ Total kills:</metal> <white>") + clan.getKills() + "</white>",
                        (es ? "<metal>▪ Guerras ganadas:</metal> <rad>" : "<metal>▪ Wars won:</metal> <rad>") + clan.getWarWins() + "</rad>",
                        (es ? "<metal>▪ Guerras perdidas:</metal> <blood>" : "<metal>▪ Wars lost:</metal> <blood>") + clan.getWarLosses() + "</blood>"
                )
                .hideAll()
                .build());

        setItem(MenuLayout.INFO_ECONOMY, ItemBuilder.of(Material.GOLD_INGOT)
                .customModelData(CustomModelIds.UI_CLAN_TREASURY)
                .name(es ? "<money><bold>RIQUEZA TERRITORIAL</bold></money>" : "<money><bold>TERRITORY WEALTH</bold></money>")
                .lore(
                        es ? "<dark_gray>▪ Economía del Clan</dark_gray>" : "<dark_gray>▪ Clan Economy</dark_gray>",
                        "",
                        (es ? "<metal>▪ Tesorería:</metal> <money>" : "<metal>▪ Treasury:</metal> <money>")
                                + manager.getLocalizationService().formatMoney(clan.getBalance()) + "</money>",
                        (es ? "<metal>▪ Valor del cofre:</metal> <warn>" : "<metal>▪ Chest value:</metal> <warn>")
                                + manager.getLocalizationService().formatMoney(clan.getCachedTerritoryValue()) + "</warn>",
                        clan.isDragonEggProtected()
                                ? (es ? "<relic>★ Huevo del Dragón activo</relic>" : "<relic>★ Dragon Egg active</relic>")
                                : (es ? "<metal>▪ Sin Huevo del Dragón</metal>" : "<metal>▪ No Dragon Egg</metal>")
                )
                .hideAll()
                .build());

        Territory t = clan.getTerritory();
        if (t != null) {
            String coords = t.getWorld() + " (" + t.getCenterX() + ", " + t.getCenterY() + ", " + t.getCenterZ() + ")";
            setItem(MenuLayout.INFO_TERRITORY, ItemBuilder.of(Material.FILLED_MAP)
                    .name(es ? "<rad><bold>COFRE Y TERRITORIO</bold></rad>" : "<rad><bold>CHEST & TERRITORY</bold></rad>")
                    .lore(
                            es ? "<dark_gray>▪ Coordenadas de Base</dark_gray>" : "<dark_gray>▪ Base Coordinates</dark_gray>",
                            "",
                            (es ? "<metal>▪ Coordenadas:</metal> <white>" : "<metal>▪ Coordinates:</metal> <white>") + coords + "</white>",
                            (es ? "<metal>▪ Radio:</metal> <warn>" : "<metal>▪ Radius:</metal> <warn>") + t.getRadius() + (es ? " bloques</warn>" : " blocks</warn>"),
                            "",
                            es ? "<yellow>▸ Clic para enviar al chat</yellow>" : "<yellow>▸ Click to send to chat</yellow>"
                    )
                    .hideAll()
                    .build(), (p, c) -> {
                Component msg = manager.getLocalizationService().parse(
                        "<rad>▪ " + coords + "</rad> <metal>" + (es ? "(clic para copiar)" : "(click to copy)") + "</metal>"
                ).clickEvent(ClickEvent.suggestCommand(t.getCenterX() + " " + t.getCenterY() + " " + t.getCenterZ()));
                manager.getLocalizationService().sendPrefixed(p, msg);
            });
        }

        setFooterDock(() -> new ClanMainMenu(manager, viewer, clan).open(),
                es ? "<warn><bold>« Volver al Clan</bold></warn>" : "<warn><bold>« Back to Clan</bold></warn>",
                true, true);
    }
}
