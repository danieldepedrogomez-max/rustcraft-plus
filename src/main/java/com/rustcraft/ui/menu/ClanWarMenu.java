package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanPermission;
import com.rustcraft.domain.model.ClanWar;
import com.rustcraft.service.ResupplyService;
import com.rustcraft.ui.Bars;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * 54-slot Clan War panel.
 * - Idle: lists all rival clans (green if eligible to attack, gray with reason if blocked).
 * - Active War: live scoreboard, countdown bar, and rival details.
 */
public class ClanWarMenu extends Menu {
    private final Clan clan;

    public ClanWarMenu(MenuManager manager, Player viewer, Clan clan) {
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
        ClanWar war = manager.getWarService().getActiveWar(clan.getId());
        if (war != null) {
            return manager.getLocalizationService().parse(
                    es ? "<blood><bold>⚔ Guerra Activa</bold></blood>" : "<blood><bold>⚔ Active War</bold></blood>"
            );
        }
        return manager.getLocalizationService().parse(
                es ? "<blood><bold>⚔ Declarar Guerra</bold></blood>" : "<blood><bold>⚔ Declare War</bold></blood>"
        );
    }

    @Override
    public boolean supportsLiveRefresh() {
        return manager.getWarService().getActiveWar(clan.getId()) != null;
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        ClanWar activeWar = manager.getWarService().getActiveWar(clan.getId());

        if (activeWar != null) {
            renderActiveWar(activeWar, es);
        } else {
            renderRivalList(es);
        }

        setItem(MenuLayout.LIST_BACK, ItemBuilder.of(Material.ARROW)
                .name(es ? "<warn>« Volver</warn>" : "<warn>« Back</warn>")
                .hideAll()
                .build(), (p, c) -> new ClanMainMenu(manager, p, clan).open());
    }

    private void renderActiveWar(ClanWar war, boolean es) {
        fillBorder(Material.RED_STAINED_GLASS_PANE);

        Clan attacker = manager.getClanService().getClanById(war.getAttackerClanId());
        Clan defender = manager.getClanService().getClanById(war.getDefenderClanId());
        String atkName = attacker != null ? attacker.getName() : "???";
        String defName = defender != null ? defender.getName() : "???";

        long now = System.currentTimeMillis();
        long rem = war.getRemainingMillis(now);
        double ratio = war.getDurationMillis() > 0 ? (double) rem / war.getDurationMillis() : 0.0;

        // Attacker banner (slot 20)
        setItem(20, ItemBuilder.clanBanner(attacker != null ? attacker.getTag() : "ATK")
                .name("<blood><bold>⚔ " + atkName + "</bold></blood>")
                .lore(
                        (es ? "<metal>Bajas en guerra:</metal> <warn>" : "<metal>War kills:</metal> <warn>") + war.getAttackerKills() + "</warn>",
                        (es ? "<metal>Nivel:</metal> <white>" : "<metal>Level:</metal> <white>") + (attacker != null ? attacker.getLevel() : 1) + "</white>"
                )
                .glow(war.getAttackerKills() > war.getDefenderKills())
                .build());

        // Center War Clock & Score (slot 22)
        setItem(22, ItemBuilder.of(Material.CLOCK)
                .name("<blood><bold>⚔ " + war.getAttackerKills() + " vs " + war.getDefenderKills() + "</bold></blood>")
                .lore(
                        (es ? "<metal>Tiempo restante:</metal> <warn>" : "<metal>Time remaining:</metal> <warn>")
                                + ResupplyService.formatRemainingTime(rem) + "</warn>",
                        Bars.miniBar(ratio, 10),
                        es ? "<metal>El ganador sube de nivel y saquea tesorería.</metal>"
                           : "<metal>Winner levels up and plunders treasury.</metal>"
                )
                .glow(true)
                .hideAll()
                .build());

        // Defender banner (slot 24)
        setItem(24, ItemBuilder.clanBanner(defender != null ? defender.getTag() : "DEF")
                .name("<warn><bold>🛡 " + defName + "</bold></warn>")
                .lore(
                        (es ? "<metal>Bajas en guerra:</metal> <warn>" : "<metal>War kills:</metal> <warn>") + war.getDefenderKills() + "</warn>",
                        (es ? "<metal>Nivel:</metal> <white>" : "<metal>Level:</metal> <white>") + (defender != null ? defender.getLevel() : 1) + "</white>"
                )
                .glow(war.getDefenderKills() > war.getAttackerKills())
                .build());
    }

    private void renderRivalList(boolean es) {
        fillBorder(Material.GRAY_STAINED_GLASS_PANE);

        boolean canDeclareWar = clan.hasPermission(viewer.getUniqueId(), ClanPermission.DECLARE_WAR);
        int maxDiff = manager.getConfigService().getWarMinMembersDifference();

        int[] contentSlots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34,
                37, 38, 39, 40, 41, 42, 43
        };

        int idx = 0;
        for (Clan rival : manager.getClanService().getAllClans()) {
            if (rival.getId().equals(clan.getId())) continue;
            if (idx >= contentSlots.length) break;

            boolean rivalInWar = manager.getWarService().getActiveWar(rival.getId()) != null;
            int diff = Math.abs(clan.getMemberCount() - rival.getMemberCount());
            boolean diffOk = diff <= maxDiff;
            boolean eligible = canDeclareWar && !rivalInWar && diffOk;

            List<String> lore = new ArrayList<>();
            lore.add((es ? "<metal>Nivel:</metal> <warn>" : "<metal>Level:</metal> <warn>") + rival.getLevel()
                    + "</warn> <metal>· " + (es ? "Miembros" : "Members") + ":</metal> <white>" + rival.getMemberCount() + "</white>");
            lore.add((es ? "<metal>Tesorería:</metal> <money>" : "<metal>Treasury:</metal> <money>")
                    + manager.getLocalizationService().formatMoney(rival.getBalance()) + "</money>");
            lore.add("");

            if (rivalInWar) {
                lore.add(es ? "<blood>✖ Ya está en guerra activa</blood>" : "<blood>✖ Already in an active war</blood>");
            } else if (!diffOk) {
                lore.add((es ? "<blood>✖ Diferencia de miembros (" + diff + ") > máx (" + maxDiff + ")</blood>"
                             : "<blood>✖ Member difference (" + diff + ") > max (" + maxDiff + ")</blood>"));
            } else if (!canDeclareWar) {
                lore.add(es ? "<metal>✖ Tu rol no tiene permiso para declarar guerras</metal>" : "<metal>✖ Your role lacks DECLARE_WAR permission</metal>");
            } else {
                lore.add(es ? "<rad>▶ Clic para declarar guerra</rad>" : "<rad>▶ Click to declare war</rad>");
            }

            Material mat = eligible ? Material.DIAMOND_SWORD : Material.GRAY_STAINED_GLASS_PANE;
            setItem(contentSlots[idx++], ItemBuilder.of(mat)
                    .name((eligible ? "<rad><bold>⚔ " : "<metal>") + rival.getName() + " [" + rival.getTag() + "]" + (eligible ? "</bold></rad>" : "</metal>"))
                    .lore(lore)
                    .glow(eligible)
                    .hideAll()
                    .build(), eligible ? (p, c) -> manager.openConfirm(
                    p,
                    es ? "<blood><bold>¿Guerra contra " + rival.getName() + "?</bold></blood>"
                       : "<blood><bold>Declare war on " + rival.getName() + "?</bold></blood>",
                    Material.NETHERITE_SWORD,
                    "<blood>⚔ " + clan.getName() + " vs " + rival.getName() + "</blood>",
                    List.of(
                            (es ? "<metal>Duración:</metal> <warn>" : "<metal>Duration:</metal> <warn>")
                                    + (manager.getConfigService().getWarDurationSeconds() / 60) + " min</warn>",
                            es ? "<metal>El perdedor baja de nivel y pierde tesorería.</metal>"
                               : "<metal>Loser levels down and loses treasury.</metal>"
                    ),
                    () -> manager.getWarService().declareWar(p, rival.getName()),
                    () -> new ClanWarMenu(manager, p, clan).open()
            ) : (p, c) -> manager.playErrorSound(p));
        }

        if (idx == 0) {
            setItem(22, ItemBuilder.of(Material.PAPER)
                    .name(es ? "<metal>No hay otros clanes en el servidor</metal>" : "<metal>No rival clans on the server</metal>")
                    .hideAll()
                    .build());
        }
    }
}
