package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanTask;
import com.rustcraft.domain.model.ClanWar;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.domain.service.ClanLevelCurve;
import com.rustcraft.service.ResupplyService;
import com.rustcraft.ui.Bars;
import com.rustcraft.ui.CustomModelIds;
import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 54-slot Main Clan Dashboard aligned with the unified PipirodMC Industrial UI:
 * Info, Members, Custom Roles, Dynamic Maintenance, Treasury, Shop, Skill Tree Upgrades,
 * War, Tasks Board, Announcements & Rules Board, Settings, Dragon Egg, Directory, TP,
 * Main Menu Hub (/menu), Close, and Help (/ayuda).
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
        boolean es = manager.isSpanish();
        return manager.getLocalizationService().parse(
                Theme.clanTitle(clan.getTag(), es ? "Clan " + clan.getName() : "Clan " + clan.getName())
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

        fillIndustrialFrame(inWar);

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
                .name("<" + clanColor + "><bold>" + clan.getName() + "</bold></" + clanColor + "> <dark_gray>[</dark_gray><metal>" + clan.getTag() + "</metal><dark_gray>]</dark_gray>")
                .lore(
                        es ? "<dark_gray>▪ Panel de Clan · RustCraft+</dark_gray>" : "<dark_gray>▪ Clan Dashboard · RustCraft+</dark_gray>",
                        "",
                        (es ? "<metal>▪ Nivel:</metal> <warn>" : "<metal>▪ Level:</metal> <warn>") + clan.getLevel() + "</warn> <dark_gray>·</dark_gray> <metal>XP:</metal> <white>" + clan.getXp() + "/" + nextXp + "</white>",
                        Bars.miniBar(xpRatio, 10),
                        (es ? "<metal>▪ Puntos de Clan:</metal> <rad>" : "<metal>▪ Clan Points:</metal> <rad>") + clan.getPoints() + " ★</rad>",
                        (es ? "<metal>▪ Líder:</metal> <white>" : "<metal>▪ Leader:</metal> <white>") + leaderName
                                + "</white> <dark_gray>·</dark_gray> <metal>Online:</metal> <rad>" + onlineCount + "/" + clan.getMemberCount() + "</rad>"
                )
                .glow(inWar)
                .build());

        // Row 2: Info (10), Members (12), Roles (14), Maintenance (16)
        Territory t = clan.getTerritory();
        int radius = t != null ? t.getRadius() : manager.getProgressionService().getEffectiveRadius(clan);
        setItem(MenuLayout.MAIN_INFO, ItemBuilder.of(Material.WRITABLE_BOOK)
                .customModelData(CustomModelIds.UI_CLAN_INFO)
                .name(es ? "<rust><bold>INFORMACIÓN</bold></rust>" : "<rust><bold>CLAN INFO</bold></rust>")
                .lore(
                        es ? "<dark_gray>▪ Resumen y Estadísticas</dark_gray>" : "<dark_gray>▪ Overview & Stats</dark_gray>",
                        "",
                        (es ? "<metal>▪ Nivel:</metal> <warn>" : "<metal>▪ Level:</metal> <warn>") + clan.getLevel()
                                + "</warn> <dark_gray>·</dark_gray> <metal>" + (es ? "Radio" : "Radius") + ":</metal> <white>" + radius + "</white>",
                        (es ? "<metal>▪ Bajas:</metal> <white>" : "<metal>▪ Kills:</metal> <white>") + clan.getKills()
                                + "</white> <dark_gray>·</dark_gray> <metal>W/L:</metal> <rad>" + clan.getWarWins() + "</rad><dark_gray>/</dark_gray><blood>" + clan.getWarLosses() + "</blood>",
                        "", es ? "<yellow>▸ Clic para abrir</yellow>" : "<yellow>▸ Click to open</yellow>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanInfoMenu(manager, p, clan).open());

        UUID leaderUuid = clan.getLeader().map(ClanMember::getUniqueId).orElse(viewer.getUniqueId());
        int maxMembers = manager.getProgressionService().getEffectiveMaxMembers(clan);
        setItem(MenuLayout.MAIN_MEMBERS, ItemBuilder.playerHead(leaderUuid, leaderName)
                .name(es ? "<warn><bold>MIEMBROS</bold></warn>" : "<warn><bold>MEMBERS</bold></warn>")
                .lore(
                        es ? "<dark_gray>▪ Plantilla y Solicitudes</dark_gray>" : "<dark_gray>▪ Roster & Requests</dark_gray>",
                        "",
                        (es ? "<metal>▪ Integrantes:</metal> <white>" : "<metal>▪ Members:</metal> <white>") + clan.getMemberCount() + "/" + maxMembers + "</white>",
                        (es ? "<metal>▪ Conectados:</metal> <rad>" : "<metal>▪ Online:</metal> <rad>") + onlineCount + "</rad>",
                        "", es ? "<yellow>▸ Clic para gestionar</yellow>" : "<yellow>▸ Click to manage</yellow>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanMembersMenu(manager, p, clan).open());

        setItem(MenuLayout.MAIN_ROLES, ItemBuilder.of(Material.NAME_TAG)
                .customModelData(CustomModelIds.UI_CLAN_ROLES)
                .name(es ? "<relic><bold>ROLES Y PERMISOS</bold></relic>" : "<relic><bold>ROLES & PERMS</bold></relic>")
                .lore(
                        es ? "<dark_gray>▪ Jerarquía Interna</dark_gray>" : "<dark_gray>▪ Internal Hierarchy</dark_gray>",
                        "",
                        (es ? "<metal>▪ Roles creados:</metal> <white>" : "<metal>▪ Custom roles:</metal> <white>") + clan.getCustomRoles().size() + "</white>",
                        es ? "<metal>Configura permisos granulares por rol.</metal>" : "<metal>Configure granular role permissions.</metal>",
                        "", es ? "<yellow>▸ Clic para configurar</yellow>" : "<yellow>▸ Click to configure</yellow>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanRolesMenu(manager, p, clan).open());

        ResupplyService.ResupplyNeedsReport upkeepRep = manager.getResupplyService().getNeedsReport(clan);
        String maintStatus;
        if (upkeepRep.isDragonEggProtected()) {
            maintStatus = es ? "<relic>★ Huevo del Dragón activo</relic>" : "<relic>★ Dragon Egg active</relic>";
        } else if (upkeepRep.isProtected()) {
            maintStatus = (es ? "<rad>● Protegido: <warn>" : "<rad>● Protected: <warn>")
                    + upkeepRep.remainingTimeString() + "</warn> <metal>(" + upkeepRep.fullCyclesCovered() + "c)</metal></rad>";
        } else {
            maintStatus = es ? "<blood>✖ VENCIDO (Vulnerable)</blood>" : "<blood>✖ EXPIRED (Vulnerable)</blood>";
        }
        setItem(MenuLayout.MAIN_MAINTENANCE, ItemBuilder.of(upkeepRep.isProtected() ? Material.BARREL : Material.CRACKED_STONE_BRICKS)
                .customModelData(upkeepRep.isProtected() ? CustomModelIds.UI_CLAN_UPKEEP : null)
                .name(es ? "<rust><bold>MANTENIMIENTO</bold></rust>" : "<rust><bold>MAINTENANCE</bold></rust>")
                .lore(
                        es ? "<dark_gray>▪ Protección de Base</dark_gray>" : "<dark_gray>▪ Base Upkeep</dark_gray>",
                        "",
                        maintStatus,
                        (es ? "<metal>▪ Base:</metal> <white>" : "<metal>▪ Base:</metal> <white>")
                                + upkeepRep.footprint().totalBuildingBlocks() + " blk · " + upkeepRep.footprint().containers() + " cont.</white>",
                        "", es ? "<yellow>▸ Clic para revisar</yellow>" : "<yellow>▸ Click to inspect</yellow>"
                )
                .glow(!upkeepRep.isProtected())
                .hideAll()
                .build(), (p, c) -> new ClanMaintenanceMenu(manager, p, clan).open());

        // Row 3: Treasury (19), Shop (21), Upgrades Skill Tree (23), War (25)
        setItem(MenuLayout.MAIN_TREASURY, ItemBuilder.of(Material.GOLD_INGOT)
                .customModelData(CustomModelIds.UI_CLAN_TREASURY)
                .name(es ? "<money><bold>TESORERÍA</bold></money>" : "<money><bold>TREASURY</bold></money>")
                .lore(
                        es ? "<dark_gray>▪ Fondos del Clan</dark_gray>" : "<dark_gray>▪ Clan Funds</dark_gray>",
                        "",
                        (es ? "<metal>▪ Saldo:</metal> <money>" : "<metal>▪ Balance:</metal> <money>")
                                + manager.getLocalizationService().formatMoney(clan.getBalance()) + "</money>",
                        (es ? "<metal>▪ Valor:</metal> <warn>" : "<metal>▪ Value:</metal> <warn>")
                                + manager.getLocalizationService().formatMoney(clan.getCachedTerritoryValue()) + "</warn>",
                        "", es ? "<yellow>▸ Clic para gestionar</yellow>" : "<yellow>▸ Click to manage</yellow>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanTreasuryMenu(manager, p, clan).open());

        setItem(MenuLayout.MAIN_SHOP, ItemBuilder.of(Material.EMERALD)
                .customModelData(CustomModelIds.UI_CLAN_MARKET)
                .name(es ? "<rad><bold>MERCADO Y ARSENAL</bold></rad>" : "<rad><bold>MARKET & ARMORY</bold></rad>")
                .lore(
                        es ? "<dark_gray>▪ Recursos y Equipo Táctico</dark_gray>" : "<dark_gray>▪ Resources & Tactical Gear</dark_gray>",
                        "",
                        es ? "<metal>Mercado dinámico ▲▼ de materiales</metal>" : "<metal>Dynamic ▲▼ resource market</metal>",
                        es ? "<metal>y arsenal (candados, C4, radar...).</metal>" : "<metal>& gear (locks, C4, radar...).</metal>",
                        "", es ? "<yellow>▸ Clic para abrir</yellow>" : "<yellow>▸ Click to trade</yellow>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanShopMenu(manager, p, clan).open());

        setItem(MenuLayout.MAIN_UPGRADES, ItemBuilder.of(Material.NETHER_STAR)
                .customModelData(CustomModelIds.UI_CLAN_UPGRADES)
                .name(es ? "<warn><bold>ÁRBOL DE MEJORAS</bold></warn>" : "<warn><bold>UPGRADE TREE</bold></warn>")
                .lore(
                        es ? "<dark_gray>▪ Progresión de Clan</dark_gray>" : "<dark_gray>▪ Clan Progression</dark_gray>",
                        "",
                        (es ? "<metal>▪ Puntos disponibles:</metal> <rad>" : "<metal>▪ Available points:</metal> <rad>") + clan.getPoints() + " ★</rad>",
                        es ? "<metal>Desbloquea radio, ahorro, muros y TP.</metal>" : "<metal>Unlock radius, upkeep discount, walls & TP.</metal>",
                        "", es ? "<yellow>▸ Clic para mejorar</yellow>" : "<yellow>▸ Click to upgrade</yellow>"
                )
                .glow(clan.getPoints() > 0)
                .hideAll()
                .build(), (p, c) -> new ClanUpgradesMenu(manager, p, clan).open());

        long now = System.currentTimeMillis();
        List<String> warLore = new ArrayList<>();
        warLore.add(es ? "<dark_gray>▪ Asedios y Combate</dark_gray>" : "<dark_gray>▪ Sieges & Combat</dark_gray>");
        warLore.add("");
        if (inWar) {
            UUID enemyId = activeWar.getAttackerClanId().equals(clan.getId()) ? activeWar.getDefenderClanId() : activeWar.getAttackerClanId();
            Clan enemy = manager.getClanService().getClanById(enemyId);
            warLore.add((es ? "<blood>● EN GUERRA vs <white>" : "<blood>● AT WAR vs <white>") + (enemy != null ? enemy.getName() : "???") + "</white></blood>");
            warLore.add("<metal>▪ Marcador:</metal> <warn>" + activeWar.getAttackerKills() + " - " + activeWar.getDefenderKills() + "</warn>");
            warLore.add("<metal>▪ Restante:</metal> <white>" + ResupplyService.formatRemainingTime(activeWar.getRemainingMillis(now)) + "</white>");
        } else {
            warLore.add(es ? "<rad>● Estado: En Paz</rad>" : "<rad>● Status: At Peace</rad>");
            warLore.add(es ? "<metal>Declara guerras para ganar XP y Puntos.</metal>" : "<metal>Fight wars to earn Clan XP & Points.</metal>");
        }
        warLore.add("");
        warLore.add(es ? "<yellow>▸ Clic para abrir</yellow>" : "<yellow>▸ Click to open</yellow>");
        setItem(MenuLayout.MAIN_WAR, ItemBuilder.of(Material.NETHERITE_SWORD)
                .customModelData(CustomModelIds.UI_CLAN_WAR)
                .name(es ? "<blood><bold>GUERRA</bold></blood>" : "<blood><bold>WAR</bold></blood>")
                .lore(warLore)
                .glow(inWar)
                .hideAll()
                .build(), (p, c) -> new ClanWarMenu(manager, p, clan).open());

        // Row 4: Tasks (29), Board (31), Settings (33), Dragon Egg (34)
        long openTasks = clan.getTasks().values().stream().filter(tk -> tk.getStatus() != ClanTask.Status.COMPLETED).count();
        long pendingReview = clan.getTasks().values().stream().filter(tk -> tk.getStatus() == ClanTask.Status.PENDING_REVIEW).count();
        setItem(MenuLayout.MAIN_TASKS, ItemBuilder.of(Material.BOOK)
                .customModelData(CustomModelIds.UI_CLAN_TASKS)
                .name(es ? "<warn><bold>TAREAS Y ENCARGOS</bold></warn>" : "<warn><bold>CLAN TASKS</bold></warn>")
                .lore(
                        es ? "<dark_gray>▪ Misiones Internas</dark_gray>" : "<dark_gray>▪ Internal Bounties</dark_gray>",
                        "",
                        (es ? "<metal>▪ Activas:</metal> <white>" : "<metal>▪ Active:</metal> <white>") + openTasks + "</white>",
                        pendingReview > 0
                                ? (es ? "<rust>● Pendientes de revisión: " + pendingReview + "</rust>" : "<rust>● Pending review: " + pendingReview + "</rust>")
                                : (es ? "<metal>Reclama encargos y gana Chatarra + XP.</metal>" : "<metal>Claim tasks for rewards + Clan XP.</metal>"),
                        "", es ? "<yellow>▸ Clic para abrir</yellow>" : "<yellow>▸ Click to open</yellow>"
                )
                .glow(pendingReview > 0)
                .hideAll()
                .build(), (p, c) -> new ClanTasksMenu(manager, p, clan).open());

        setItem(MenuLayout.MAIN_BOARD, ItemBuilder.of(Material.OAK_SIGN)
                .customModelData(CustomModelIds.UI_CLAN_BOARD)
                .name(es ? "<rust><bold>ANUNCIOS Y REGLAS</bold></rust>" : "<rust><bold>BOARD & RULES</bold></rust>")
                .lore(
                        es ? "<dark_gray>▪ Tablón de Clan</dark_gray>" : "<dark_gray>▪ Clan Noticeboard</dark_gray>",
                        "",
                        (es ? "<metal>▪ Anuncios:</metal> <white>" : "<metal>▪ Announcements:</metal> <white>") + clan.getAnnouncements().size() + "</white>",
                        (es ? "<metal>▪ Reglas internas:</metal> <white>" : "<metal>▪ Internal rules:</metal> <white>") + clan.getRules().size() + "</white>",
                        "", es ? "<yellow>▸ Clic para abrir</yellow>" : "<yellow>▸ Click to open</yellow>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanBoardMenu(manager, p, clan).open());

        boolean chatClan = manager.getClanService().isClanChatActive(viewer.getUniqueId());
        setItem(MenuLayout.MAIN_SETTINGS, ItemBuilder.of(Material.COMPARATOR)
                .customModelData(CustomModelIds.UI_CLAN_SETTINGS)
                .name(es ? "<metal><bold>AJUSTES</bold></metal>" : "<metal><bold>SETTINGS</bold></metal>")
                .lore(
                        es ? "<dark_gray>▪ Preferencias de Clan</dark_gray>" : "<dark_gray>▪ Clan Preferences</dark_gray>",
                        "",
                        (es ? "<metal>▪ Chat:</metal> " : "<metal>▪ Chat:</metal> ") + (chatClan ? "<rad>Clan</rad>" : "<warn>Global</warn>"),
                        es ? "<metal>HUD, frontera y disolución.</metal>" : "<metal>HUD, border & disband.</metal>",
                        "", es ? "<yellow>▸ Clic para configurar</yellow>" : "<yellow>▸ Click to configure</yellow>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanSettingsMenu(manager, p, clan).open());

        if (clan.isDragonEggProtected()) {
            setItem(MenuLayout.MAIN_DRAGON_EGG, ItemBuilder.of(Material.DRAGON_EGG)
                    .name(es ? "<relic><bold>HUEVO DEL DRAGÓN</bold></relic>" : "<relic><bold>DRAGON EGG</bold></relic>")
                    .lore(
                            es ? "<dark_gray>▪ Reliquia Suprema</dark_gray>" : "<dark_gray>▪ Supreme Relic</dark_gray>",
                            "",
                            es ? "<rad>★ Protección indefinida activa</rad>" : "<rad>★ Indefinite protection active</rad>"
                    )
                    .glow(true)
                    .hideAll()
                    .build());
        }

        // Footer Dock: Browse (46), TP (47), Main Menu Hub (49), Close (50), Help (52)
        setItem(MenuLayout.MAIN_BROWSE, ItemBuilder.of(Material.FILLED_MAP)
                .name(es ? "<warn><bold>LISTA DE CLANES</bold></warn>" : "<warn><bold>CLAN DIRECTORY</bold></warn>")
                .lore(
                        es ? "<dark_gray>▪ Directorio Global</dark_gray>" : "<dark_gray>▪ Global Directory</dark_gray>",
                        es ? "<yellow>▸ Clic para explorar clanes</yellow>" : "<yellow>▸ Click to browse clans</yellow>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanDirectoryMenu(manager, p, 0).open());

        int effTp = manager.getProgressionService().getEffectiveTpWarmupSeconds(clan);
        setItem(MenuLayout.MAIN_TP, ItemBuilder.of(Material.COMPASS)
                .name(es ? "<rad><bold>TP AL BARRIL</bold></rad>" : "<rad><bold>CLAN TELEPORT</bold></rad>")
                .lore(
                        (es ? "<metal>▪ Espera inmóvil:</metal> <warn>" : "<metal>▪ Warmup:</metal> <warn>") + effTp + "s</warn>",
                        es ? "<yellow>▸ Clic para teletransportarte</yellow>" : "<yellow>▸ Click to teleport</yellow>"
                )
                .hideAll()
                .build(), (p, c) -> {
            p.closeInventory();
            manager.getClanService().teleportToClanChest(p);
        });

        setItem(MenuLayout.MAIN_HUB, ItemBuilder.navHome(es).build(), (p, c) -> openServerHub(p));

        setItem(MenuLayout.MAIN_CLOSE, ItemBuilder.navClose(es).build(), (p, c) -> p.closeInventory());

        setItem(MenuLayout.MAIN_HELP, ItemBuilder.of(Material.KNOWLEDGE_BOOK)
                .name(es ? "<warn><bold>COMANDOS</bold></warn>" : "<warn><bold>COMMANDS</bold></warn>")
                .lore(
                        es ? "<dark_gray>▪ Guía de Clanes</dark_gray>" : "<dark_gray>▪ Clan Guide</dark_gray>",
                        es ? "<yellow>▸ Izq.: Enviar lista al chat</yellow>" : "<yellow>▸ Left: Send list to chat</yellow>",
                        es ? "<aqua>▸ Der.: Abrir /ayuda</aqua>" : "<aqua>▸ Right: Open /ayuda</aqua>"
                )
                .hideAll()
                .build(), (p, click) -> {
            if (click.isRightClick()) {
                p.performCommand("ayuda");
            } else {
                p.performCommand("clan help 1");
            }
        });
    }
}
