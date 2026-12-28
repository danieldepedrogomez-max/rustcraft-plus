package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanWar;
import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 54-slot paginated directory listing all clans on the server.
 * Left-click opens public clan info; right-click sends a join request (when player has no clan).
 */
public class ClanDirectoryMenu extends Menu {
    private static final int[] CONTENT_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private final int page;

    public ClanDirectoryMenu(MenuManager manager, Player viewer, int page) {
        super(manager, viewer);
        this.page = Math.max(0, page);
    }

    @Override
    public int getSize() {
        return MenuLayout.LIST_SIZE;
    }

    @Override
    public Component getTitle() {
        boolean es = manager.isSpanish();
        int total = manager.getClanService().getAllClans().size();
        return manager.getLocalizationService().parse(
                Theme.menuTitle((es ? "Clanes · " : "Clans · ") + total)
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillIndustrialFrame();

        List<Clan> sorted = new ArrayList<>(manager.getClanService().getAllClans());
        sorted.sort(Comparator.comparingInt(Clan::getLevel).reversed()
                .thenComparingInt(Clan::getPoints).reversed()
                .thenComparing(Clan::getName, String.CASE_INSENSITIVE_ORDER));

        int perPage = CONTENT_SLOTS.length;
        int totalPages = Math.max(1, (int) Math.ceil(sorted.size() / (double) perPage));
        int safePage = Math.min(page, totalPages - 1);
        int start = safePage * perPage;

        Clan viewerClan = manager.getClanService().getClanByPlayer(viewer.getUniqueId());
        boolean hasClan = viewerClan != null;

        if (sorted.isEmpty()) {
            setItem(22, ItemBuilder.of(Material.PAPER)
                    .name(es ? "<metal>No hay clanes fundados todavía</metal>" : "<metal>No clans founded yet</metal>")
                    .lore(es ? "<dark_gray>Coloca un barril y usa /clan create.</dark_gray>"
                             : "<dark_gray>Place a barrel and run /clan create.</dark_gray>")
                    .hideAll()
                    .build());
        } else {
            int slotIdx = 0;
            for (int i = start; i < sorted.size() && slotIdx < perPage; i++) {
                Clan clan = sorted.get(i);
                String clanColor = Theme.clanColorHex(clan.getTag());
                String leader = clan.getLeader().map(ClanMember::getName).orElse("—");
                long online = clan.getMembers().values().stream()
                        .filter(m -> {
                            Player p = Bukkit.getPlayer(m.getUniqueId());
                            return p != null && p.isOnline();
                        }).count();
                int maxMembers = manager.getProgressionService() != null
                        ? manager.getProgressionService().getEffectiveMaxMembers(clan)
                        : manager.getConfigService().getMaxMembers();
                ClanWar war = manager.getWarService() != null
                        ? manager.getWarService().getActiveWar(clan.getId())
                        : null;
                boolean isFull = clan.getMemberCount() >= maxMembers;
                boolean pendingReq = !hasClan && manager.getClanService().hasPendingJoinRequest(clan.getId(), viewer.getUniqueId());
                boolean isOwn = viewerClan != null && viewerClan.getId().equals(clan.getId());

                List<String> lore = new ArrayList<>();
                lore.add((es ? "<metal>Líder:</metal> <white>" : "<metal>Leader:</metal> <white>") + leader + "</white>");
                lore.add((es ? "<metal>Nivel:</metal> <warn>" : "<metal>Level:</metal> <warn>") + clan.getLevel()
                        + "</warn> <metal>· ★</metal> <rad>" + clan.getPoints() + "</rad>");
                lore.add((es ? "<metal>Miembros:</metal> <white>" : "<metal>Members:</metal> <white>")
                        + clan.getMemberCount() + "/" + maxMembers + "</white> <metal>(" + online + " online)</metal>");
                lore.add((es ? "<metal>Bajas:</metal> <white>" : "<metal>Kills:</metal> <white>") + clan.getKills()
                        + "</white> <metal>· W/L:</metal> <rad>" + clan.getWarWins() + "</rad><metal>/</metal><blood>" + clan.getWarLosses() + "</blood>");
                if (war != null) {
                    lore.add(es ? "<blood>⚔ EN GUERRA</blood>" : "<blood>⚔ AT WAR</blood>");
                }
                if (clan.isDragonEggProtected()) {
                    lore.add(es ? "<relic>★ Huevo del Dragón</relic>" : "<relic>★ Dragon Egg</relic>");
                }
                lore.add("");
                lore.add(es ? "<rad>▶ Clic izq.: Ver información</rad>" : "<rad>▶ Left-click: View info</rad>");
                if (isOwn) {
                    lore.add(es ? "<warn>★ Tu clan</warn>" : "<warn>★ Your clan</warn>");
                } else if (!hasClan) {
                    if (pendingReq) {
                        lore.add(es ? "<warn>⏳ Solicitud enviada</warn>" : "<warn>⏳ Request pending</warn>");
                    } else if (isFull) {
                        lore.add(es ? "<blood>✖ Clan lleno</blood>" : "<blood>✖ Clan full</blood>");
                    } else {
                        lore.add(es ? "<money>▶ Clic der.: Solicitar unirse</money>" : "<money>▶ Right-click: Request to join</money>");
                    }
                }

                setItem(CONTENT_SLOTS[slotIdx++], ItemBuilder.clanBanner(clan.getTag())
                        .name("<" + clanColor + "><bold>" + clan.getName() + "</bold></" + clanColor + "> <metal>[" + clan.getTag() + "]</metal>")
                        .lore(lore)
                        .glow(war != null || isOwn)
                        .build(), (p, click) -> {
                    if (click.isRightClick() && !hasClan && !isFull && !pendingReq) {
                        if (manager.getClanService().sendJoinRequest(p, clan)) {
                            refresh();
                        }
                    } else {
                        new ClanPublicInfoMenu(manager, p, clan, safePage).open();
                    }
                });
            }
        }

        if (safePage > 0) {
            setItem(MenuLayout.DIR_PREV, ItemBuilder.navPrev(es).build(),
                    (p, c) -> new ClanDirectoryMenu(manager, p, safePage - 1).open());
        }

        if (safePage + 1 < totalPages) {
            setItem(MenuLayout.DIR_NEXT, ItemBuilder.navNext(es).build(),
                    (p, c) -> new ClanDirectoryMenu(manager, p, safePage + 1).open());
        }

        setFooterDock(() -> manager.openClanHome(viewer),
                es ? "<warn><bold>« Volver</bold></warn>" : "<warn><bold>« Back</bold></warn>",
                true, true);
    }
}
