package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanPermission;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.domain.model.CustomClanRole;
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
 * 54-slot Clan Members panel displaying player heads sorted by role (Leader -> Officer -> Member).
 * Clicking a manageable member opens MemberActionMenu with Kick / Transfer Leadership options.
 */
public class ClanMembersMenu extends Menu {
    private final Clan clan;

    public ClanMembersMenu(MenuManager manager, Player viewer, Clan clan) {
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
        int maxMembers = manager.getProgressionService() != null
                ? manager.getProgressionService().getEffectiveMaxMembers(clan)
                : manager.getConfigService().getMaxMembers();
        return manager.getLocalizationService().parse(
                Theme.clanTitle(clan.getTag(), (es ? "Miembros " : "Members ") + clan.getMemberCount() + "/" + maxMembers)
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillIndustrialFrame();

        ClanMember viewerMember = clan.getMember(viewer.getUniqueId());
        List<ClanMember> sorted = new ArrayList<>(clan.getMembers().values());
        sorted.sort(Comparator.comparingInt((ClanMember m) -> roleRank(m.getRole()))
                .thenComparing(ClanMember::getName, String.CASE_INSENSITIVE_ORDER));

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm");

        int[] contentSlots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34,
                37, 38, 39, 40, 41, 42, 43
        };

        int idx = 0;
        for (ClanMember m : sorted) {
            if (idx >= contentSlots.length) break;
            Player online = Bukkit.getPlayer(m.getUniqueId());
            boolean isOnline = online != null && online.isOnline();

            String roleBadge;
            if (m.getRole() == ClanRole.LEADER) {
                roleBadge = es ? "<blood>👑 Líder</blood>" : "<blood>👑 Leader</blood>";
            } else if (m.getCustomRoleId() != null && clan.getCustomRole(m.getCustomRoleId()) != null) {
                CustomClanRole cr = clan.getCustomRole(m.getCustomRoleId());
                String safeRole = net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().escapeTags(cr.getName());
                roleBadge = "<" + cr.getColorHex() + ">🏷 " + safeRole + "</" + cr.getColorHex() + ">";
            } else if (m.getRole() == ClanRole.OFFICER) {
                roleBadge = es ? "<warn>⭐ Oficial</warn>" : "<warn>⭐ Officer</warn>";
            } else {
                roleBadge = es ? "<metal>● Miembro</metal>" : "<metal>● Member</metal>";
            }

            boolean canManage = viewerMember != null
                    && !m.getUniqueId().equals(viewer.getUniqueId())
                    && (viewerMember.getRole().canManage(m.getRole())
                        || clan.hasPermission(viewer.getUniqueId(), ClanPermission.MANAGE_ROLES));

            List<String> lore = new ArrayList<>();
            lore.add((es ? "<metal>Rango:</metal> " : "<metal>Role:</metal> ") + roleBadge);
            lore.add((es ? "<metal>Estado:</metal> " : "<metal>Status:</metal> ")
                    + (isOnline ? "<rad>● Online</rad>" : "<metal>○ Offline</metal>"));
            lore.add((es ? "<metal>Última vez:</metal> <white>" : "<metal>Last seen:</metal> <white>")
                    + sdf.format(new Date(m.getLastSeen())) + "</white>");
            if (canManage) {
                lore.add("");
                lore.add(es ? "<rad>▶ Clic para gestionar</rad>" : "<rad>▶ Click to manage</rad>");
            }

            setItem(contentSlots[idx++], ItemBuilder.playerHead(m.getUniqueId(), m.getName())
                    .name((isOnline ? "<white><bold>" : "<metal>") + m.getName() + (isOnline ? "</bold></white>" : "</metal>"))
                    .lore(lore)
                    .hideAll()
                    .build(), canManage ? (p, click) -> new MemberActionMenu(manager, p, clan, m).open() : null);
        }

        if (clan.hasPermission(viewer.getUniqueId(), ClanPermission.INVITE)) {
            int reqCount = manager.getClanService().getPendingJoinRequests(clan.getId()).size();
            setItem(MenuLayout.MEMBERS_REQUESTS, ItemBuilder.of(Material.WRITABLE_BOOK)
                    .name(es ? "<warn><bold>SOLICITUDES (" + reqCount + ")</bold></warn>"
                             : "<warn><bold>JOIN REQUESTS (" + reqCount + ")</bold></warn>")
                    .lore(
                            es ? "<metal>Acepta o rechaza solicitudes de ingreso.</metal>"
                               : "<metal>Accept or deny incoming join requests.</metal>",
                            "",
                            es ? "<yellow>▸ Clic para revisar</yellow>" : "<yellow>▸ Click to review</yellow>"
                    )
                    .glow(reqCount > 0)
                    .hideAll()
                    .build(), (p, c) -> new ClanJoinRequestsMenu(manager, p, clan).open());
        }

        setFooterDock(() -> new ClanMainMenu(manager, viewer, clan).open(),
                es ? "<warn><bold>« Volver al Clan</bold></warn>" : "<warn><bold>« Back to Clan</bold></warn>",
                true, true);
    }

    private static int roleRank(ClanRole role) {
        return switch (role) {
            case LEADER -> 0;
            case OFFICER -> 1;
            case MEMBER -> 2;
        };
    }

    /**
     * Sub-menu for managing a specific clan member (Kick or Transfer Leadership) with Confirmation.
     */
    public static class MemberActionMenu extends Menu {
        private final Clan clan;
        private final ClanMember target;

        public MemberActionMenu(MenuManager manager, Player viewer, Clan clan, ClanMember target) {
            super(manager, viewer);
            this.clan = clan;
            this.target = target;
        }

        @Override
        public int getSize() {
            return MenuLayout.MEMBER_ACTION_SIZE;
        }

        @Override
        public Component getTitle() {
            boolean es = manager.isSpanish();
            return manager.getLocalizationService().parse(
                    Theme.menuTitle((es ? "Gestionar · " : "Manage · ") + target.getName())
            );
        }

        @Override
        public void render() {
            boolean es = manager.isSpanish();
            fillIndustrialFrame();

            ClanMember actor = clan.getMember(viewer.getUniqueId());

            setItem(MenuLayout.MEMBER_ACTION_HEAD, ItemBuilder.playerHead(target.getUniqueId(), target.getName())
                    .name("<white><bold>" + target.getName() + "</bold></white>")
                    .lore("<metal>" + target.getRole().getDisplayName() + "</metal>")
                    .hideAll()
                    .build());

            if (actor != null && actor.getRole().canManage(target.getRole())) {
                setItem(MenuLayout.MEMBER_ACTION_KICK, ItemBuilder.of(Material.REDSTONE_BLOCK)
                        .name(es ? "<blood><bold>✖ Expulsar del Clan</bold></blood>" : "<blood><bold>✖ Kick from Clan</bold></blood>")
                        .lore(es ? "<metal>Elimina a este jugador del clan</metal>" : "<metal>Removes this player from the clan</metal>")
                        .hideAll()
                        .build(), (p, c) -> manager.openConfirm(
                        p,
                        es ? "<blood><bold>¿Expulsar a " + target.getName() + "?</bold></blood>" : "<blood><bold>Kick " + target.getName() + "?</bold></blood>",
                        Material.REDSTONE_BLOCK,
                        "<blood>" + target.getName() + "</blood>",
                        List.of(es ? "<metal>Perderá acceso al territorio y cofre.</metal>" : "<metal>Will lose territory and chest access.</metal>"),
                        () -> manager.getClanService().kickMember(p, target.getName()),
                        () -> new ClanMembersMenu(manager, p, clan).open()
                ));
            }

            if (clan.hasPermission(viewer.getUniqueId(), ClanPermission.MANAGE_ROLES) && target.getRole() != ClanRole.LEADER) {
                List<CustomClanRole> roles = new ArrayList<>(clan.getCustomRoles().values());
                setItem(13, ItemBuilder.of(Material.NAME_TAG)
                        .name(es ? "<relic><bold>🏷 Cambiar Rol Personalizado</bold></relic>" : "<relic><bold>🏷 Cycle Custom Role</bold></relic>")
                        .lore(
                                (es ? "<metal>Actual:</metal> <white>" : "<metal>Current:</metal> <white>")
                                        + clan.getMemberRoleDisplayName(target) + "</white>",
                                roles.isEmpty()
                                        ? (es ? "<dark_gray>Crea roles en el menú Roles primero</dark_gray>" : "<dark_gray>Create roles in Roles menu first</dark_gray>")
                                        : (es ? "<rad>▶ Clic para rotar al siguiente rol</rad>" : "<rad>▶ Click to cycle custom role</rad>")
                        )
                        .hideAll()
                        .build(), (p, c) -> {
                    if (roles.isEmpty()) return;
                    int curIdx = -1;
                    for (int i = 0; i < roles.size(); i++) {
                        if (roles.get(i).getId().equals(target.getCustomRoleId())) {
                            curIdx = i;
                            break;
                        }
                    }
                    java.util.UUID nextId = (curIdx + 1 < roles.size()) ? roles.get(curIdx + 1).getId() : null;
                    manager.getManagementService().assignRole(p, clan, target, nextId);
                    refresh();
                });
            }

            if (actor != null && actor.getRole() == ClanRole.LEADER) {
                setItem(MenuLayout.MEMBER_ACTION_LEAD, ItemBuilder.of(Material.GOLDEN_HELMET)
                        .name(es ? "<warn><bold>👑 Transferir Liderazgo</bold></warn>" : "<warn><bold>👑 Transfer Leadership</bold></warn>")
                        .lore(es ? "<metal>Pasarás a ser Oficial del clan</metal>" : "<metal>You will become an Officer</metal>")
                        .hideAll()
                        .build(), (p, c) -> manager.openConfirm(
                        p,
                        es ? "<warn><bold>¿Ceder liderazgo a " + target.getName() + "?</bold></warn>" : "<warn><bold>Transfer leadership to " + target.getName() + "?</bold></warn>",
                        Material.GOLDEN_HELMET,
                        "<warn>👑 " + target.getName() + "</warn>",
                        List.of(es ? "<metal>Esta acción convierte a " + target.getName() + " en Líder.</metal>"
                                   : "<metal>This makes " + target.getName() + " the new Leader.</metal>"),
                        () -> manager.getClanService().transferLeadership(p, target.getName()),
                        () -> new ClanMembersMenu(manager, p, clan).open()
                ));
            }

            setFooterDock(() -> new ClanMembersMenu(manager, viewer, clan).open(),
                    es ? "<warn><bold>« Volver a Miembros</bold></warn>" : "<warn><bold>« Back to Members</bold></warn>",
                    true, true);
        }
    }
}
