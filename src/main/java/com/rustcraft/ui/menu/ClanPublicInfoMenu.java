package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.domain.model.ClanWar;
import com.rustcraft.domain.service.ClanLevelCurve;
import com.rustcraft.ui.Bars;
import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

/**
 * 27-slot public Clan Info view opened from ClanDirectoryMenu.
 * Allows players without a clan to send a join request directly.
 */
public class ClanPublicInfoMenu extends Menu {
    private final Clan clan;
    private final int returnPage;

    public ClanPublicInfoMenu(MenuManager manager, Player viewer, Clan clan, int returnPage) {
        super(manager, viewer);
        this.clan = clan;
        this.returnPage = returnPage;
    }

    @Override
    public int getSize() {
        return MenuLayout.INFO_SIZE;
    }

    @Override
    public Component getTitle() {
        boolean es = manager.isSpanish();
        return manager.getLocalizationService().parse(
                Theme.clanTitle(clan.getTag(), es ? "Perfil · " + clan.getName() : "Profile · " + clan.getName())
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillIndustrialFrame();

        int level = clan.getLevel();
        int maxLevel = ClanLevelCurve.MAX_LEVEL;
        double xpRatio = ClanLevelCurve.progressToNextLevel(clan.getXp());
        long nextXp = ClanLevelCurve.xpRequiredForLevel(Math.min(maxLevel, level + 1));
        String dateStr = new SimpleDateFormat("yyyy-MM-dd").format(new Date(clan.getCreatedAt()));

        setItem(10, ItemBuilder.of(Material.EXPERIENCE_BOTTLE)
                .name(es ? "<warn><bold>★ Nivel y Progreso</bold></warn>" : "<warn><bold>★ Level & Progress</bold></warn>")
                .lore(
                        (es ? "<metal>Nivel:</metal> <warn>" : "<metal>Level:</metal> <warn>") + level + "/" + maxLevel + "</warn>",
                        (es ? "<metal>XP:</metal> <white>" : "<metal>XP:</metal> <white>") + clan.getXp() + "/" + nextXp + "</white> <metal>· ★ " + clan.getPoints() + "</metal>",
                        Bars.miniBar(xpRatio, 10),
                        (es ? "<metal>Fundado:</metal> <white>" : "<metal>Founded:</metal> <white>") + dateStr + "</white>"
                )
                .hideAll()
                .build());

        String leader = clan.getLeader().map(ClanMember::getName).orElse("—");
        ClanWar war = manager.getWarService() != null ? manager.getWarService().getActiveWar(clan.getId()) : null;
        setItem(12, ItemBuilder.of(Material.IRON_SWORD)
                .name(es ? "<blood><bold>⚔ Combate</bold></blood>" : "<blood><bold>⚔ Combat</bold></blood>")
                .lore(
                        (es ? "<metal>Líder:</metal> <white>" : "<metal>Leader:</metal> <white>") + leader + "</white>",
                        (es ? "<metal>Bajas:</metal> <white>" : "<metal>Kills:</metal> <white>") + clan.getKills() + "</white>",
                        (es ? "<metal>Guerras:</metal> <rad>" : "<metal>Wars:</metal> <rad>") + clan.getWarWins() + "W</rad> <metal>/</metal> <blood>" + clan.getWarLosses() + "L</blood>",
                        war != null
                                ? (es ? "<blood>Estado: En Guerra</blood>" : "<blood>Status: At War</blood>")
                                : (es ? "<rad>Estado: En Paz</rad>" : "<rad>Status: At Peace</rad>")
                )
                .hideAll()
                .build());

        int maxMembers = manager.getProgressionService() != null
                ? manager.getProgressionService().getEffectiveMaxMembers(clan)
                : manager.getConfigService().getMaxMembers();
        List<ClanMember> sorted = new ArrayList<>(clan.getMembers().values());
        sorted.sort(Comparator.comparingInt((ClanMember m) -> m.getRole() == ClanRole.LEADER ? 0 : (m.getRole() == ClanRole.OFFICER ? 1 : 2))
                .thenComparing(ClanMember::getName, String.CASE_INSENSITIVE_ORDER));
        long onlineCount = sorted.stream().filter(m -> {
            Player p = Bukkit.getPlayer(m.getUniqueId());
            return p != null && p.isOnline();
        }).count();

        List<String> memberLore = new ArrayList<>();
        memberLore.add((es ? "<metal>Total:</metal> <white>" : "<metal>Total:</metal> <white>")
                + clan.getMemberCount() + "/" + maxMembers + "</white> <metal>(" + onlineCount + " online)</metal>");
        memberLore.add("");
        int shown = 0;
        for (ClanMember m : sorted) {
            if (shown >= 8) {
                memberLore.add("<dark_gray>+" + (sorted.size() - shown) + " más...</dark_gray>");
                break;
            }
            boolean isOn = Bukkit.getPlayer(m.getUniqueId()) != null;
            String prefix = m.getRole() == ClanRole.LEADER ? "👑 " : (m.getRole() == ClanRole.OFFICER ? "⭐ " : "• ");
            memberLore.add((isOn ? "<rad>" : "<metal>") + prefix + m.getName() + (isOn ? "</rad>" : "</metal>"));
            shown++;
        }
        setItem(14, ItemBuilder.of(Material.PLAYER_HEAD)
                .name(es ? "<warn><bold>👥 Miembros</bold></warn>" : "<warn><bold>👥 Members</bold></warn>")
                .lore(memberLore)
                .hideAll()
                .build());

        // Join Request action button (slot 16)
        Clan viewerClan = manager.getClanService().getClanByPlayer(viewer.getUniqueId());
        if (viewerClan != null) {
            boolean isOwn = viewerClan.getId().equals(clan.getId());
            setItem(16, ItemBuilder.of(isOwn ? Material.NETHER_STAR : Material.GRAY_DYE)
                    .name(isOwn
                            ? (es ? "<warn><bold>★ Tu Clan</bold></warn>" : "<warn><bold>★ Your Clan</bold></warn>")
                            : (es ? "<metal>Ya perteneces a un clan</metal>" : "<metal>Already in a clan</metal>"))
                    .lore(isOwn
                            ? (es ? "<metal>Gestiona tu clan desde /clan.</metal>" : "<metal>Manage your clan via /clan.</metal>")
                            : (es ? "<dark_gray>Sal de tu clan para solicitar ingreso.</dark_gray>" : "<dark_gray>Leave your clan to request to join.</dark_gray>"))
                    .hideAll()
                    .build());
        } else if (manager.getClanService().hasPendingJoinRequest(clan.getId(), viewer.getUniqueId())) {
            setItem(16, ItemBuilder.of(Material.CLOCK)
                    .name(es ? "<warn><bold>⏳ Solicitud enviada</bold></warn>" : "<warn><bold>⏳ Request Pending</bold></warn>")
                    .lore(es ? "<metal>Espera a que el líder u oficiales respondan.</metal>"
                             : "<metal>Wait for the leader or officers to respond.</metal>")
                    .glow(true)
                    .hideAll()
                    .build());
        } else if (clan.getMemberCount() >= maxMembers) {
            setItem(16, ItemBuilder.of(Material.BARRIER)
                    .name(es ? "<blood><bold>✖ Clan lleno</bold></blood>" : "<blood><bold>✖ Clan Full</bold></blood>")
                    .lore((es ? "<metal>Límite alcanzado: " : "<metal>Limit reached: ") + clan.getMemberCount() + "/" + maxMembers + "</metal>")
                    .hideAll()
                    .build());
        } else {
            setItem(16, ItemBuilder.of(Material.LIME_DYE)
                    .name(es ? "<rad><bold>✉ Enviar Solicitud</bold></rad>" : "<rad><bold>✉ Request to Join</bold></rad>")
                    .lore(
                            es ? "<metal>Envía una solicitud al líder y oficiales</metal>" : "<metal>Sends a request to the leader and officers</metal>",
                            es ? "<metal>para unirte a <white>" + clan.getName() + "</white>.</metal>" : "<metal>to join <white>" + clan.getName() + "</white>.</metal>",
                            "",
                            es ? "<rad>▶ Clic para enviar solicitud</rad>" : "<rad>▶ Click to send request</rad>"
                    )
                    .glow(true)
                    .hideAll()
                    .build(), (p, c) -> {
                if (manager.getClanService().sendJoinRequest(p, clan)) {
                    refresh();
                }
            });
        }

        setFooterDock(() -> new ClanDirectoryMenu(manager, viewer, returnPage).open(),
                es ? "<warn><bold>« Volver a Clanes</bold></warn>" : "<warn><bold>« Back to Clans</bold></warn>",
                true, true);
    }
}
