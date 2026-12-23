package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanTask;
import com.rustcraft.domain.model.ClanWar;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.domain.service.ClanLevelCurve;
import com.rustcraft.service.ResupplyService;
import com.rustcraft.ui.Bars;
import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 54-slot Main Clan Dashboard (v0.9.0):
 * Info, Members, Custom Roles, Dynamic Maintenance, Treasury, Shop, Skill Tree Upgrades,
 * War, Tasks Board, Announcements & Rules Board, Settings, Dragon Egg, TP, Help.
 */
public class ClanMainMenu extends Menu {
    private final Clan clan;

    public ClanMainMenu(MenuManager manager, Player viewer, Clan clan) {
        super(manager, viewer);
        this.clan = clan;
    }

    @Override
    public int getSize() {
        return MenuLayout.MAIN_SIZE;
    }

    @Override
    public Component getTitle() {
        String clanColor = Theme.clanColorHex(clan.getTag());
        return manager.getLocalizationService().parse(
                "<" + clanColor + "><bold>[" + clan.getTag() + "]</bold></" + clanColor + "> <white>" + clan.getName() + "</white>"
        );
    }

    @Override
    public boolean supportsLiveRefresh() {
        return true;
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        ClanWar activeWar = manager.getWarService().getActiveWar(clan.getId());
        boolean inWar = activeWar != null;

        fillBorder(inWar ? Material.RED_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE);
        Material accent = inWar ? Material.RED_STAINED_GLASS_PANE : Material.ORANGE_STAINED_GLASS_PANE;
        for (int corner : new int[]{0, 8, 45, 53}) {
            setItem(corner, ItemBuilder.pane(accent).build());
        }

        // Top Banner (slot 4) with progressive XP bar & Clan Points
        String clanColor = Theme.clanColorHex(clan.getTag());
        String leaderName = clan.getLeader().map(ClanMember::getName).orElse("—");
        long onlineCount = clan.getMembers().values().stream()
                .filter(m -> {
                    Player p = Bukkit.getPlayer(m.getUniqueId());
                    return p != null && p.isOnline();
                }).count();
        double xpRatio = ClanLevelCurve.progressToNextLevel(clan.getXp());
        long nextXp = ClanLevelCurve.xpRequiredForLevel(Math.min(ClanLevelCurve.MAX_LEVEL, clan.getLevel() + 1));

        setItem(MenuLayout.MAIN_BANNER, ItemBuilder.clanBanner(clan.getTag())
                .name("<" + clanColor + "><bold>⚑ " + clan.getName() + "</bold></" + clanColor + "> <metal>[" + clan.getTag() + "]</metal>")
                .lore(
                        (es ? "<metal>Nivel:</metal> <warn>" : "<metal>Level:</metal> <warn>") + clan.getLevel() + "</warn> <metal>· XP:</metal> <white>" + clan.getXp() + "/" + nextXp + "</white>",
                        Bars.miniBar(xpRatio, 10),
                        (es ? "<metal>Puntos de Clan:</metal> <rad>" : "<metal>Clan Points:</metal> <rad>") + clan.getPoints() + " ★</rad>",
                        (es ? "<metal>Líder:</metal> <white>" : "<metal>Leader:</metal> <white>") + leaderName
                                + "</white> <metal>· Online:</metal> <rad>" + onlineCount + "/" + clan.getMemberCount() + "</rad>"
                )
                .glow(inWar)
                .build());

        // Row 2: Info (10), Members (12), Roles (14), Maintenance (16)
        Territory t = clan.getTerritory();
        int radius = t != null ? t.getRadius() : manager.getProgressionService().getEffectiveRadius(clan);
        setItem(MenuLayout.MAIN_INFO, ItemBuilder.of(Material.WRITABLE_BOOK)
                .name(es ? "<rust><bold>📜 Información</bold></rust>" : "<rust><bold>📜 Clan Info</bold></rust>")
                .lore(
                        (es ? "<metal>Nivel:</metal> <warn>" : "<metal>Level:</metal> <warn>") + clan.getLevel()
                                + "</warn> <metal>· " + (es ? "Radio" : "Radius") + ":</metal> <white>" + radius + "</white>",
                        (es ? "<metal>Bajas:</metal> <white>" : "<metal>Kills:</metal> <white>") + clan.getKills()
                                + "</white> <metal>· W/L:</metal> <rad>" + clan.getWarWins() + "</rad><metal>/</metal><blood>" + clan.getWarLosses() + "</blood>",
                        "", es ? "<rad>▶ Clic para abrir</rad>" : "<rad>▶ Click to open</rad>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanInfoMenu(manager, p, clan).open());

        UUID leaderUuid = clan.getLeader().map(ClanMember::getUniqueId).orElse(viewer.getUniqueId());
        int maxMembers = manager.getProgressionService().getEffectiveMaxMembers(clan);
        setItem(MenuLayout.MAIN_MEMBERS, ItemBuilder.playerHead(leaderUuid, leaderName)
                .name(es ? "<warn><bold>👥 Miembros</bold></warn>" : "<warn><bold>👥 Members</bold></warn>")
                .lore(
                        (es ? "<metal>Integrantes:</metal> <white>" : "<metal>Members:</metal> <white>") + clan.getMemberCount() + "/" + maxMembers + "</white>",
                        (es ? "<metal>Online:</metal> <rad>" : "<metal>Online:</metal> <rad>") + onlineCount + "</rad>",
                        "", es ? "<rad>▶ Clic para gestionar</rad>" : "<rad>▶ Click to manage</rad>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanMembersMenu(manager, p, clan).open());

        setItem(MenuLayout.MAIN_ROLES, ItemBuilder.of(Material.NAME_TAG)
                .name(es ? "<relic><bold>🏷 Roles y Permisos</bold></relic>" : "<relic><bold>🏷 Roles & Permissions</bold></relic>")
                .lore(
                        (es ? "<metal>Roles creados:</metal> <white>" : "<metal>Custom roles:</metal> <white>") + clan.getCustomRoles().size() + "</white>",
                        es ? "<metal>Crea roles internos y configura sus permisos</metal>" : "<metal>Create internal roles & toggle permissions</metal>",
                        "", es ? "<rad>▶ Clic para configurar</rad>" : "<rad>▶ Click to manage</rad>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanRolesMenu(manager, p, clan).open());

        ResupplyService.ResupplyNeedsReport upkeepRep = manager.getResupplyService().getNeedsReport(clan);
        String maintStatus;
        if (upkeepRep.isDragonEggProtected()) {
            maintStatus = es ? "<relic>★ Huevo del Dragón activo</relic>" : "<relic>★ Dragon Egg active</relic>";
        } else if (upkeepRep.isProtected()) {
            maintStatus = (es ? "<rad>🛡 Protegido: <warn>" : "<rad>🛡 Protected: <warn>")
                    + upkeepRep.remainingTimeString() + "</warn> <metal>(" + upkeepRep.fullCyclesCovered() + "c)</metal></rad>";
        } else {
            maintStatus = es ? "<blood>⚠ VENCIDO (Vulnerable)</blood>" : "<blood>⚠ EXPIRED (Vulnerable)</blood>";
        }
        setItem(MenuLayout.MAIN_MAINTENANCE, ItemBuilder.of(upkeepRep.isProtected() ? Material.BARREL : Material.CRACKED_STONE_BRICKS)
                .name(es ? "<rust><bold>🧱 Mantenimiento</bold></rust>" : "<rust><bold>🧱 Maintenance</bold></rust>")
                .lore(
                        maintStatus,
                        (es ? "<metal>Base:</metal> <white>" : "<metal>Base:</metal> <white>")
                                + upkeepRep.footprint().totalBuildingBlocks() + " blk · " + upkeepRep.footprint().containers() + " cont.</white>",
                        "", es ? "<rad>▶ Clic para revisar</rad>" : "<rad>▶ Click to inspect</rad>"
                )
                .glow(!upkeepRep.isProtected())
                .hideAll()
                .build(), (p, c) -> new ClanMaintenanceMenu(manager, p, clan).open());

        // Row 3: Treasury (19), Shop (21), Upgrades Skill Tree (23), War (25)
        setItem(MenuLayout.MAIN_TREASURY, ItemBuilder.of(Material.GOLD_INGOT)
                .name(es ? "<money><bold>💰 Tesorería</bold></money>" : "<money><bold>💰 Treasury</bold></money>")
                .lore(
                        (es ? "<metal>Saldo:</metal> <money>" : "<metal>Balance:</metal> <money>")
                                + manager.getLocalizationService().formatMoney(clan.getBalance()) + "</money>",
                        (es ? "<metal>Valor:</metal> <warn>" : "<metal>Value:</metal> <warn>")
                                + manager.getLocalizationService().formatMoney(clan.getCachedTerritoryValue()) + "</warn>",
                        "", es ? "<rad>▶ Clic para gestionar</rad>" : "<rad>▶ Click to manage</rad>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanTreasuryMenu(manager, p, clan).open());

        setItem(MenuLayout.MAIN_SHOP, ItemBuilder.of(Material.EMERALD)
                .name(es ? "<rad><bold>🛒 Mercado</bold></rad>" : "<rad><bold>🛒 Market</bold></rad>")
                .lore(
                        es ? "<metal>Mercado dinámico ▲▼ de recursos</metal>" : "<metal>Dynamic ▲▼ resource market</metal>",
                        es ? "<metal>y arsenal táctico (candados, C4, radar...)</metal>" : "<metal>& tactical gear (locks, C4, radar...)</metal>",
                        "", es ? "<rad>▶ Clic para comprar/vender</rad>" : "<rad>▶ Click to trade</rad>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanShopMenu(manager, p, clan).open());

        setItem(MenuLayout.MAIN_UPGRADES, ItemBuilder.of(Material.NETHER_STAR)
                .name(es ? "<warn><bold>🌳 Árbol de Mejoras</bold></warn>" : "<warn><bold>🌳 Upgrade Skill Tree</bold></warn>")
                .lore(
                        (es ? "<metal>Puntos disponibles:</metal> <rad>" : "<metal>Available points:</metal> <rad>") + clan.getPoints() + " ★</rad>",
                        es ? "<metal>Desbloquea radio, ahorro, muros, TP y más</metal>" : "<metal>Unlock radius, upkeep discount, walls, TP...</metal>",
                        "", es ? "<rad>▶ Clic para mejorar</rad>" : "<rad>▶ Click to upgrade</rad>"
                )
                .glow(clan.getPoints() > 0)
                .hideAll()
                .build(), (p, c) -> new ClanUpgradesMenu(manager, p, clan).open());

        long now = System.currentTimeMillis();
        List<String> warLore = new ArrayList<>();
        if (inWar) {
            UUID enemyId = activeWar.getAttackerClanId().equals(clan.getId()) ? activeWar.getDefenderClanId() : activeWar.getAttackerClanId();
            Clan enemy = manager.getClanService().getClanById(enemyId);
            warLore.add((es ? "<blood>⚔ EN GUERRA vs <white>" : "<blood>⚔ AT WAR vs <white>") + (enemy != null ? enemy.getName() : "???") + "</white></blood>");
            warLore.add("<metal>Score:</metal> <warn>" + activeWar.getAttackerKills() + " - " + activeWar.getDefenderKills() + "</warn>");
            warLore.add("<metal>Time:</metal> <white>" + ResupplyService.formatRemainingTime(activeWar.getRemainingMillis(now)) + "</white>");
        } else {
            warLore.add(es ? "<rad>Estado: En Paz</rad>" : "<rad>Status: At Peace</rad>");
            warLore.add(es ? "<metal>Declara guerras para ganar XP y Puntos</metal>" : "<metal>Fight wars to earn Clan XP & Points</metal>");
        }
        warLore.add("");
        warLore.add(es ? "<rad>▶ Clic para abrir</rad>" : "<rad>▶ Click to open</rad>");
        setItem(MenuLayout.MAIN_WAR, ItemBuilder.of(Material.NETHERITE_SWORD)
                .name(es ? "<blood><bold>⚔ Guerra</bold></blood>" : "<blood><bold>⚔ War</bold></blood>")
                .lore(warLore)
                .glow(inWar)
                .hideAll()
                .build(), (p, c) -> new ClanWarMenu(manager, p, clan).open());

        // Row 4: Tasks (29), Board (Announcements & Rules) (31), Settings (33), Dragon Egg (35)
        long openTasks = clan.getTasks().values().stream().filter(tk -> tk.getStatus() != ClanTask.Status.COMPLETED).count();
        long pendingReview = clan.getTasks().values().stream().filter(tk -> tk.getStatus() == ClanTask.Status.PENDING_REVIEW).count();
        setItem(MenuLayout.MAIN_TASKS, ItemBuilder.of(Material.BOOK)
                .name(es ? "<warn><bold>📋 Tareas y Encargos</bold></warn>" : "<warn><bold>📋 Clan Tasks</bold></warn>")
                .lore(
                        (es ? "<metal>Activas:</metal> <white>" : "<metal>Active:</metal> <white>") + openTasks + "</white>",
                        pendingReview > 0
                                ? (es ? "<rust>⏳ Pendientes de revisión: " + pendingReview + "</rust>" : "<rust>⏳ Pending review: " + pendingReview + "</rust>")
                                : (es ? "<metal>Reclama encargos y gana recompensas + XP</metal>" : "<metal>Claim tasks for rewards + Clan XP</metal>"),
                        "", es ? "<rad>▶ Clic para abrir</rad>" : "<rad>▶ Click to open</rad>"
                )
                .glow(pendingReview > 0)
                .hideAll()
                .build(), (p, c) -> new ClanTasksMenu(manager, p, clan).open());

        setItem(MenuLayout.MAIN_BOARD, ItemBuilder.of(Material.OAK_SIGN)
                .name(es ? "<rust><bold>📢 Anuncios y Reglas</bold></rust>" : "<rust><bold>📢 Announcements & Rules</bold></rust>")
                .lore(
                        (es ? "<metal>Anuncios:</metal> <white>" : "<metal>Announcements:</metal> <white>") + clan.getAnnouncements().size() + "</white>",
                        (es ? "<metal>Reglas internas:</metal> <white>" : "<metal>Internal rules:</metal> <white>") + clan.getRules().size() + "</white>",
                        "", es ? "<rad>▶ Clic para abrir tablón</rad>" : "<rad>▶ Click to open board</rad>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanBoardMenu(manager, p, clan).open());

        boolean chatClan = manager.getClanService().isClanChatActive(viewer.getUniqueId());
        setItem(MenuLayout.MAIN_SETTINGS, ItemBuilder.of(Material.COMPARATOR)
                .name(es ? "<metal><bold>⚙ Ajustes</bold></metal>" : "<metal><bold>⚙ Settings</bold></metal>")
                .lore(
                        (es ? "<metal>Chat:</metal> " : "<metal>Chat:</metal> ") + (chatClan ? "<rad>Clan</rad>" : "<warn>Global</warn>"),
                        es ? "<metal>HUD, frontera y disolución</metal>" : "<metal>HUD, border & disband</metal>",
                        "", es ? "<rad>▶ Clic para configurar</rad>" : "<rad>▶ Click to configure</rad>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanSettingsMenu(manager, p, clan).open());

        if (clan.isDragonEggProtected()) {
            setItem(MenuLayout.MAIN_DRAGON_EGG, ItemBuilder.of(Material.DRAGON_EGG)
                    .name(es ? "<relic><bold>🥚 Huevo del Dragón</bold></relic>" : "<relic><bold>🥚 Dragon Egg</bold></relic>")
                    .lore(es ? "<rad>★ Protección indefinida activa</rad>" : "<rad>★ Indefinite protection active</rad>")
                    .glow(true)
                    .hideAll()
                    .build());
        }

        // Footer: TP (48), Close (49), Help (50)
        int effTp = manager.getProgressionService().getEffectiveTpWarmupSeconds(clan);
        setItem(MenuLayout.MAIN_TP, ItemBuilder.of(Material.COMPASS)
                .name(es ? "<rad><bold>🧭 Teletransporte al Barril</bold></rad>" : "<rad><bold>🧭 Teleport to Clan Barrel</bold></rad>")
                .lore((es ? "<metal>Espera inmóvil:</metal> <warn>" : "<metal>Warmup:</metal> <warn>") + effTp + "s</warn>")
                .hideAll()
                .build(), (p, c) -> {
            p.closeInventory();
            manager.getClanService().teleportToClanChest(p);
        });

        setItem(MenuLayout.MAIN_CLOSE, ItemBuilder.of(Material.BARRIER)
                .name(es ? "<blood><bold>✖ Cerrar</bold></blood>" : "<blood><bold>✖ Close</bold></blood>")
                .hideAll()
                .build(), (p, c) -> p.closeInventory());

        setItem(MenuLayout.MAIN_HELP, ItemBuilder.of(Material.KNOWLEDGE_BOOK)
                .name(es ? "<warn><bold>❓ Ayuda</bold></warn>" : "<warn><bold>❓ Help</bold></warn>")
                .lore(es ? "<metal>Muestra comandos paginados en chat</metal>" : "<metal>Prints paginated commands in chat</metal>")
                .hideAll()
                .build(), (p, c) -> {
            p.closeInventory();
            p.performCommand("clan help 1");
        });
    }
}
