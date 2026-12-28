package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanInvitation;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.ui.CustomModelIds;
import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * 27-slot menu shown to players who do not currently belong to a clan.
 * Aligned with PipirodMC Industrial UI: zero forced closes and direct return to /menu.
 */
public class NoClanMenu extends Menu {
    public NoClanMenu(MenuManager manager, Player viewer) {
        super(manager, viewer);
    }

    @Override
    public int getSize() {
        return MenuLayout.NOCLAN_SIZE;
    }

    @Override
    public Component getTitle() {
        boolean es = manager.isSpanish();
        return manager.getLocalizationService().parse(
                Theme.menuTitle(es ? "Clanes · Sin Clan" : "Clans · No Clan")
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillIndustrialFrame();

        // Create clan hint (keeps menu open while printing hint in chat!)
        setItem(MenuLayout.NOCLAN_CREATE_HINT, ItemBuilder.of(Material.BARREL)
                .customModelData(CustomModelIds.UI_CLAN_UPKEEP)
                .name(es ? "<rust><bold>FUNDAR UN CLAN</bold></rust>" : "<rust><bold>FOUND A CLAN</bold></rust>")
                .lore(
                        es ? "<dark_gray>▪ Crea tu Territorio</dark_gray>" : "<dark_gray>▪ Claim Your Base</dark_gray>",
                        "",
                        es ? "<metal>1. Coloca un barril en tu base.</metal>" : "<metal>1. Place a barrel at your base.</metal>",
                        es ? "<metal>2. Míralo de cerca (≤5 bloques).</metal>" : "<metal>2. Look directly at it (≤5 blocks).</metal>",
                        es ? "<metal>3. Ejecuta:</metal> <warn>/clan create <nombre> [tag]</warn>" : "<metal>3. Run:</metal> <warn>/clan create <name> [tag]</warn>",
                        "",
                        es ? "<yellow>▸ Clic para recibir la pista en chat</yellow>" : "<yellow>▸ Click for chat hint</yellow>"
                )
                .glow(true)
                .hideAll()
                .build(), (p, click) -> manager.getLocalizationService().sendMessage(p, "gui-create-hint"));

        // Pending invitations
        List<ClanInvitation> pending = manager.getClanService().getPendingInvitations(viewer.getUniqueId());
        if (pending.isEmpty()) {
            setItem(MenuLayout.NOCLAN_INVITES_START, ItemBuilder.of(Material.BOOK)
                    .name(es ? "<metal><bold>SIN INVITACIONES</bold></metal>" : "<metal><bold>NO INVITATIONS</bold></metal>")
                    .lore(
                            es ? "<dark_gray>▪ Buzón de Clanes</dark_gray>" : "<dark_gray>▪ Clan Inbox</dark_gray>",
                            "",
                            es ? "<metal>Cuando un clan te invite aparecerá aquí.</metal>"
                               : "<metal>Clan invitations will appear here.</metal>"
                    )
                    .hideAll()
                    .build());
        } else {
            int slot = MenuLayout.NOCLAN_INVITES_START;
            for (ClanInvitation inv : pending) {
                if (slot > MenuLayout.NOCLAN_INVITES_END) break;
                Clan clan = manager.getClanService().getClanById(inv.getClanId());
                if (clan == null) continue;

                String leader = clan.getLeader().map(ClanMember::getName).orElse("—");
                long remSec = Math.max(1, (inv.getExpiresAt() - System.currentTimeMillis()) / 1000L);

                int maxMembers = manager.getProgressionService() != null
                        ? manager.getProgressionService().getEffectiveMaxMembers(clan)
                        : manager.getConfigService().getMaxMembers();

                setItem(slot++, ItemBuilder.clanBanner(clan.getTag())
                        .name("<rust><bold>" + clan.getName() + "</bold></rust> <metal>[" + clan.getTag() + "]</metal>")
                        .lore(
                                es ? "<dark_gray>▪ Invitación Pendiente</dark_gray>" : "<dark_gray>▪ Pending Invitation</dark_gray>",
                                "",
                                (es ? "<metal>▪ Líder:</metal> <white>" : "<metal>▪ Leader:</metal> <white>") + leader + "</white>",
                                (es ? "<metal>▪ Nivel:</metal> <warn>" : "<metal>▪ Level:</metal> <warn>") + clan.getLevel()
                                        + "</warn> <dark_gray>·</dark_gray> <metal>" + (es ? "Miembros" : "Members") + ":</metal> <white>"
                                        + clan.getMemberCount() + "/" + maxMembers + "</white>",
                                (es ? "<metal>▪ Expira en:</metal> <warn>" : "<metal>▪ Expires in:</metal> <warn>") + remSec + "s</warn>",
                                "",
                                es ? "<rad>▸ Clic izq.: Aceptar</rad>" : "<rad>▸ Left-click: Accept</rad>",
                                es ? "<blood>▸ Clic der.: Rechazar</blood>" : "<blood>▸ Right-click: Deny</blood>"
                        )
                        .glow(true)
                        .build(), (p, click) -> {
                    if (click.isRightClick()) {
                        manager.getClanService().denyInvitation(p, clan.getName());
                        refresh();
                    } else {
                        if (manager.getClanService().acceptInvitation(p, clan.getName())) {
                            manager.playConfirmSound(p);
                            manager.openClanHome(p);
                        } else {
                            refresh();
                        }
                    }
                });
            }
        }

        setItem(MenuLayout.NOCLAN_BROWSE, ItemBuilder.of(Material.FILLED_MAP)
                .name(es ? "<warn><bold>EXPLORAR CLANES</bold></warn>" : "<warn><bold>BROWSE CLANS</bold></warn>")
                .lore(
                        es ? "<dark_gray>▪ Directorio de Clanes</dark_gray>" : "<dark_gray>▪ Clan Directory</dark_gray>",
                        "",
                        es ? "<metal>Mira todos los clanes del servidor,</metal>" : "<metal>View all server clans,</metal>",
                        es ? "<metal>su información y envía solicitudes.</metal>" : "<metal>their stats and send join requests.</metal>",
                        "",
                        es ? "<yellow>▸ Clic para abrir lista</yellow>" : "<yellow>▸ Click to browse</yellow>"
                )
                .hideAll()
                .build(), (p, c) -> new ClanDirectoryMenu(manager, p, 0).open());

        // Footer Dock: Return to /menu (21) + Close (23)
        setItem(MenuLayout.NOCLAN_HUB, ItemBuilder.navHome(es).build(), (p, c) -> openServerHub(p));
        setItem(MenuLayout.NOCLAN_CLOSE, ItemBuilder.navClose(es).build(), (p, c) -> p.closeInventory());
    }
}
