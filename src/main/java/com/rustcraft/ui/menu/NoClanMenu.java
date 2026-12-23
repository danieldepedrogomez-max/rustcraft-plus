package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanInvitation;
import com.rustcraft.domain.model.ClanMember;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * 27-slot menu shown to players who do not currently belong to a clan.
 * Displays creation instructions and interactive pending clan invitations.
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
                es ? "<rust><bold>RustCraft+</bold></rust> <metal>· Sin Clan</metal>"
                   : "<rust><bold>RustCraft+</bold></rust> <metal>· No Clan</metal>"
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillBorder(Material.GRAY_STAINED_GLASS_PANE);

        // Create clan hint
        setItem(MenuLayout.NOCLAN_CREATE_HINT, ItemBuilder.of(Material.BARREL)
                .name(es ? "<rust><bold>⚒ Fundar un Clan</bold></rust>" : "<rust><bold>⚒ Found a Clan</bold></rust>")
                .lore(
                        es ? "<metal>1. Coloca un barril en tu base.</metal>" : "<metal>1. Place a barrel at your base.</metal>",
                        es ? "<metal>2. Míralo de cerca (≤5 bloques).</metal>" : "<metal>2. Look directly at it (≤5 blocks).</metal>",
                        es ? "<metal>3. Ejecuta:</metal> <warn>/clan create <nombre> [tag]</warn>" : "<metal>3. Run:</metal> <warn>/clan create <name> [tag]</warn>",
                        "",
                        es ? "<rad>▶ Clic para recibir la pista en chat</rad>" : "<rad>▶ Click for chat hint</rad>"
                )
                .glow(true)
                .hideAll()
                .build(), (p, click) -> {
            p.closeInventory();
            manager.getLocalizationService().sendMessage(p, "gui-create-hint");
        });

        // Pending invitations
        List<ClanInvitation> pending = manager.getClanService().getPendingInvitations(viewer.getUniqueId());
        if (pending.isEmpty()) {
            setItem(MenuLayout.NOCLAN_INVITES_START, ItemBuilder.of(Material.PAPER)
                    .name(es ? "<metal>✉ Sin invitaciones pendientes</metal>" : "<metal>✉ No pending invitations</metal>")
                    .lore(es ? "<dark_gray>Cuando un clan te invite aparecerá aquí.</dark_gray>"
                             : "<dark_gray>Clan invitations will appear here.</dark_gray>")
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
                        .name("<rust><bold>✉ " + clan.getName() + "</bold></rust> <metal>[" + clan.getTag() + "]</metal>")
                        .lore(
                                (es ? "<metal>Líder:</metal> <white>" : "<metal>Leader:</metal> <white>") + leader + "</white>",
                                (es ? "<metal>Nivel:</metal> <warn>" : "<metal>Level:</metal> <warn>") + clan.getLevel()
                                        + "</warn> <metal>· " + (es ? "Miembros" : "Members") + ":</metal> <white>"
                                        + clan.getMemberCount() + "/" + maxMembers + "</white>",
                                (es ? "<metal>Expira en:</metal> <warn>" : "<metal>Expires in:</metal> <warn>") + remSec + "s</warn>",
                                "",
                                es ? "<rad>▶ Clic izq.: Aceptar</rad>" : "<rad>▶ Left-click: Accept</rad>",
                                es ? "<blood>▶ Clic der.: Rechazar</blood>" : "<blood>▶ Right-click: Deny</blood>"
                        )
                        .glow(true)
                        .build(), (p, click) -> {
                    p.closeInventory();
                    if (click.isRightClick()) {
                        manager.getClanService().denyInvitation(p, clan.getName());
                    } else {
                        if (manager.getClanService().acceptInvitation(p, clan.getName())) {
                            manager.playConfirmSound(p);
                        }
                    }
                });
            }
        }

        setItem(MenuLayout.NOCLAN_CLOSE, ItemBuilder.of(Material.BARRIER)
                .name(es ? "<blood><bold>✖ Cerrar</bold></blood>" : "<blood><bold>✖ Close</bold></blood>")
                .hideAll()
                .build(), (p, c) -> p.closeInventory());
    }
}
