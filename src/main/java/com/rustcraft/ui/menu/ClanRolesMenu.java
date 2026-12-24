package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanPermission;
import com.rustcraft.domain.model.CustomClanRole;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 54-slot Custom Clan Roles GUI:
 * Lists custom roles, allows creating new roles via chat prompt, and opens RoleEditMenu
 * to toggle all 14 granular permissions with one click.
 */
public class ClanRolesMenu extends Menu {
    private final Clan clan;

    public ClanRolesMenu(MenuManager manager, Player viewer, Clan clan) {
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
                es ? "<relic><bold>🏷 Roles del Clan · " + clan.getTag() + "</bold></relic>"
                   : "<relic><bold>🏷 Clan Roles · " + clan.getTag() + "</bold></relic>"
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillBorder(Material.GRAY_STAINED_GLASS_PANE);

        boolean canManage = clan.hasPermission(viewer.getUniqueId(), ClanPermission.MANAGE_ROLES);

        if (canManage) {
            setItem(4, ItemBuilder.of(Material.ANVIL)
                    .name(es ? "<rad><bold>+ Crear Nuevo Rol</bold></rad>" : "<rad><bold>+ Create New Role</bold></rad>")
                    .lore(es ? "<metal>Escribe el nombre del rol en el chat (ej. Constructor)</metal>"
                             : "<metal>Type the role name in chat (e.g. Builder)</metal>")
                    .glow(true)
                    .hideAll()
                    .build(), (p, c) -> {
                p.closeInventory();
                manager.getLocalizationService().sendMessage(p, "role-prompt-name");
                manager.getChatPromptManager().prompt(p, 25, input -> {
                    CustomClanRole created = manager.getManagementService().createRole(p, clan, input, "#F2B233");
                    if (created != null) {
                        new RoleEditMenu(manager, p, clan, created).open();
                    }
                });
            });
        }

        List<CustomClanRole> roles = new ArrayList<>(clan.getCustomRoles().values());
        roles.sort(Comparator.comparingInt(CustomClanRole::getPriority).reversed()
                .thenComparing(CustomClanRole::getName, String.CASE_INSENSITIVE_ORDER));

        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23};
        if (roles.isEmpty()) {
            setItem(22, ItemBuilder.of(Material.PAPER)
                    .name(es ? "<metal>Aún no hay roles personalizados</metal>" : "<metal>No custom roles yet</metal>")
                    .lore(es ? "<dark_gray>Crea roles arriba y asígnalos en Miembros.</dark_gray>"
                             : "<dark_gray>Create roles above and assign them in Members.</dark_gray>")
                    .hideAll()
                    .build());
        } else {
            for (int i = 0; i < roles.size() && i < slots.length; i++) {
                CustomClanRole role = roles.get(i);
                List<String> lore = new ArrayList<>();
                lore.add((es ? "<metal>Permisos activos:</metal> <warn>" : "<metal>Enabled perms:</metal> <warn>")
                        + role.getPermissions().size() + "/" + ClanPermission.values().length + "</warn>");
                for (ClanPermission perm : role.getPermissions()) {
                    lore.add("<rad>  ✔ " + perm.getLabel(es) + "</rad>");
                }
                if (canManage) {
                    lore.add("");
                    lore.add(es ? "<warn>▶ Clic para editar permisos</warn>" : "<warn>▶ Click to edit permissions</warn>");
                }
                String safeName = net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().escapeTags(role.getName());
                setItem(slots[i], ItemBuilder.of(Material.NAME_TAG)
                        .name("<" + role.getColorHex() + "><bold>🏷 " + safeName + "</bold></" + role.getColorHex() + ">")
                        .lore(lore)
                        .hideAll()
                        .build(), canManage ? (p, c) -> new RoleEditMenu(manager, p, clan, role).open() : null);
            }
        }

        setItem(MenuLayout.LIST_BACK, ItemBuilder.of(Material.ARROW)
                .name(es ? "<warn>« Volver</warn>" : "<warn>« Back</warn>")
                .hideAll()
                .build(), (p, c) -> new ClanMainMenu(manager, p, clan).open());
    }

    /**
     * Sub-menu to toggle all 14 granular permissions of a CustomClanRole or delete it.
     */
    public static class RoleEditMenu extends Menu {
        private final Clan clan;
        private final CustomClanRole role;

        public RoleEditMenu(MenuManager manager, Player viewer, Clan clan, CustomClanRole role) {
            super(manager, viewer);
            this.clan = clan;
            this.role = role;
        }

        @Override
        public int getSize() {
            return MenuLayout.LIST_SIZE;
        }

        @Override
        public Component getTitle() {
            String safeRole = net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().escapeTags(role.getName());
            return manager.getLocalizationService().parse(
                    "<" + role.getColorHex() + "><bold>🏷 " + safeRole + "</bold></" + role.getColorHex() + ">"
            );
        }

        @Override
        public void render() {
            boolean es = manager.isSpanish();
            fillBorder(Material.GRAY_STAINED_GLASS_PANE);

            int[] permSlots = {
                    10, 11, 12, 13, 14, 15, 16,
                    19, 20, 21, 22, 23, 24, 25
            };
            ClanPermission[] all = ClanPermission.values();
            for (int i = 0; i < all.length && i < permSlots.length; i++) {
                ClanPermission perm = all[i];
                boolean enabled = role.hasPermission(perm);
                setItem(permSlots[i], ItemBuilder.of(enabled ? Material.LIME_DYE : Material.GRAY_DYE)
                        .name((enabled ? "<rad><bold>✔ " : "<metal>✖ ") + perm.getLabel(es) + (enabled ? "</bold></rad>" : "</metal>"))
                        .lore(enabled
                                ? (es ? "<metal>Clic para desactivar</metal>" : "<metal>Click to disable</metal>")
                                : (es ? "<rad>Clic para activar</rad>" : "<rad>Click to enable</rad>"))
                        .glow(enabled)
                        .hideAll()
                        .build(), (p, c) -> {
                    if (manager.getManagementService().toggleRolePermission(p, clan, role, perm)) {
                        refresh();
                    }
                });
            }

            setItem(48, ItemBuilder.of(Material.ORANGE_DYE)
                    .name("<" + role.getColorHex() + "><bold>🎨 " + (es ? "Cambiar Color" : "Cycle Color") + "</bold></" + role.getColorHex() + ">")
                    .lore(
                            (es ? "<metal>Color actual:</metal> <" : "<metal>Current color:</metal> <")
                                    + role.getColorHex() + ">" + role.getColorHex() + "</" + role.getColorHex() + ">",
                            es ? "<rad>▶ Clic para cambiar al siguiente color</rad>" : "<rad>▶ Click to cycle color</rad>"
                    )
                    .hideAll()
                    .build(), (p, c) -> {
                if (manager.getManagementService().cycleRoleColor(p, clan, role)) {
                    manager.playConfirmSound(p);
                    new RoleEditMenu(manager, p, clan, role).open();
                }
            });

            String safeRole = net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().escapeTags(role.getName());
            setItem(52, ItemBuilder.of(Material.TNT)
                    .name(es ? "<blood><bold>✖ Eliminar Rol</bold></blood>" : "<blood><bold>✖ Delete Role</bold></blood>")
                    .hideAll()
                    .build(), (p, c) -> manager.openConfirm(
                    p,
                    es ? "<blood>¿Borrar rol " + safeRole + "?</blood>" : "<blood>Delete role " + safeRole + "?</blood>",
                    Material.TNT,
                    "<blood>" + safeRole + "</blood>",
                    List.of(es ? "<metal>Los miembros con este rol volverán a Miembro base.</metal>"
                               : "<metal>Members with this role revert to base Member.</metal>"),
                    () -> {
                        manager.getManagementService().deleteRole(p, clan, role.getId());
                        new ClanRolesMenu(manager, p, clan).open();
                    },
                    () -> new RoleEditMenu(manager, p, clan, role).open()
            ));

            setItem(MenuLayout.LIST_BACK, ItemBuilder.of(Material.ARROW)
                    .name(es ? "<warn>« Volver a Roles</warn>" : "<warn>« Back to Roles</warn>")
                    .hideAll()
                    .build(), (p, c) -> new ClanRolesMenu(manager, p, clan).open());
        }
    }
}
