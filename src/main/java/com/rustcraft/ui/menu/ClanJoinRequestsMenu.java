package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanPermission;
import com.rustcraft.service.ClanService;
import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * 54-slot menu showing pending join requests for a clan so leaders/officers
 * can accept (left-click) or deny (right-click) applicants.
 */
public class ClanJoinRequestsMenu extends Menu {
    private static final int[] CONTENT_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private final Clan clan;

    public ClanJoinRequestsMenu(MenuManager manager, Player viewer, Clan clan) {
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
                Theme.clanTitle(clan.getTag(), es ? "Solicitudes" : "Join Requests")
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillIndustrialFrame();

        if (!clan.hasPermission(viewer.getUniqueId(), ClanPermission.INVITE)) {
            setItem(22, ItemBuilder.of(Material.BARRIER)
                    .name(es ? "<blood>Sin permiso</blood>" : "<blood>No permission</blood>")
                    .hideAll()
                    .build());
        } else {
            List<ClanService.JoinRequest> requests = manager.getClanService().getPendingJoinRequests(clan.getId());
            if (requests.isEmpty()) {
                setItem(22, ItemBuilder.of(Material.PAPER)
                        .name(es ? "<metal>Sin solicitudes pendientes</metal>" : "<metal>No pending requests</metal>")
                        .lore(es ? "<dark_gray>Las solicitudes enviadas desde la lista de clanes aparecerán aquí.</dark_gray>"
                                 : "<dark_gray>Requests sent from the clan directory will appear here.</dark_gray>")
                        .hideAll()
                        .build());
            } else {
                long now = System.currentTimeMillis();
                int idx = 0;
                for (ClanService.JoinRequest req : requests) {
                    if (idx >= CONTENT_SLOTS.length) break;
                    String remStr = formatRemaining(Math.max(1, (req.expiresAt() - now) / 1000L));
                    setItem(CONTENT_SLOTS[idx++], ItemBuilder.playerHead(req.applicantUuid(), req.applicantName())
                            .name("<warn><bold>" + req.applicantName() + "</bold></warn>")
                            .lore(
                                    (es ? "<metal>Expira en:</metal> <white>" : "<metal>Expires in:</metal> <white>") + remStr + "</white>",
                                    "",
                                    es ? "<rad>▶ Clic izq.: Aceptar</rad>" : "<rad>▶ Left-click: Accept</rad>",
                                    es ? "<blood>▶ Clic der.: Rechazar</blood>" : "<blood>▶ Right-click: Deny</blood>"
                            )
                            .hideAll()
                            .build(), (p, click) -> {
                        if (click.isRightClick()) {
                            manager.getClanService().denyJoinRequest(p, clan, req.applicantUuid());
                        } else {
                            if (manager.getClanService().acceptJoinRequest(p, clan, req.applicantUuid())) {
                                manager.playConfirmSound(p);
                            }
                        }
                        refresh();
                    });
                }
            }
        }

        setFooterDock(() -> new ClanMembersMenu(manager, viewer, clan).open(),
                es ? "<warn><bold>« Volver a Miembros</bold></warn>" : "<warn><bold>« Back to Members</bold></warn>",
                true, true);
    }

    private static String formatRemaining(long totalSeconds) {
        long days = totalSeconds / 86400;
        long hours = (totalSeconds % 86400) / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        if (days > 0) return days + "d " + hours + "h";
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m";
        return totalSeconds + "s";
    }
}
