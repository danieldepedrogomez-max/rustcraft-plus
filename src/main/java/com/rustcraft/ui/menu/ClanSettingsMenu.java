package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * 27-slot Clan Settings panel aligned with PipirodMC Industrial UI.
 */
public class ClanSettingsMenu extends Menu {
    private final Clan clan;

    public ClanSettingsMenu(MenuManager manager, Player viewer, Clan clan) {
        super(manager, viewer);
        this.clan = clan;
    }

    @Override
    public int getSize() {
        return MenuLayout.SETTINGS_SIZE;
    }

    @Override
    public Component getTitle() {
        boolean es = manager.isSpanish();
        return manager.getLocalizationService().parse(
                Theme.clanTitle(clan.getTag(), es ? "Ajustes" : "Settings")
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillIndustrialFrame();

        // Chat Mode Toggle (slot 10)
        boolean clanChat = manager.getClanService().isClanChatActive(viewer.getUniqueId());
        setItem(MenuLayout.SETTINGS_CHAT_MODE, ItemBuilder.of(clanChat ? Material.LIME_CONCRETE : Material.LIGHT_GRAY_CONCRETE)
                .name(es ? "<warn><bold>MODO DE CHAT</bold></warn>" : "<warn><bold>CHAT MODE</bold></warn>")
                .lore(
                        es ? "<dark_gray>▪ Canal de Comunicación</dark_gray>" : "<dark_gray>▪ Chat Channel</dark_gray>",
                        "",
                        (es ? "<metal>▪ Actual:</metal> " : "<metal>▪ Current:</metal> ")
                                + (clanChat ? "<rad>Chat de Clan</rad>" : "<warn>Chat Global</warn>"),
                        "",
                        es ? "<yellow>▸ Clic para alternar</yellow>" : "<yellow>▸ Click to toggle</yellow>"
                )
                .glow(clanChat)
                .hideAll()
                .build(), (p, c) -> {
            boolean active = manager.getClanService().toggleClanChat(p.getUniqueId());
            manager.getLocalizationService().sendMessage(p, active ? "chat-mode-clan" : "chat-mode-global");
            refresh();
        });

        // Personal HUD Toggle (slot 12)
        boolean hudEnabled = manager.getHudService() == null || !manager.getHudService().isHudMuted(viewer.getUniqueId());
        setItem(MenuLayout.SETTINGS_HUD_TOGGLE, ItemBuilder.of(hudEnabled ? Material.ENDER_EYE : Material.ENDER_PEARL)
                .name(es ? "<rad><bold>AVISOS DE HUD</bold></rad>" : "<rad><bold>HUD ALERTS</bold></rad>")
                .lore(
                        es ? "<dark_gray>▪ Interfaz en Pantalla</dark_gray>" : "<dark_gray>▪ On-Screen HUD</dark_gray>",
                        "",
                        (es ? "<metal>▪ Estado:</metal> " : "<metal>▪ Status:</metal> ")
                                + (hudEnabled ? (es ? "<rad>Activado</rad>" : "<rad>Enabled</rad>")
                                              : (es ? "<blood>Silenciado</blood>" : "<blood>Muted</blood>")),
                        es ? "<metal>Controla BossBar, ActionBar y Titles.</metal>"
                           : "<metal>Controls BossBar, ActionBar & Titles.</metal>",
                        "",
                        es ? "<yellow>▸ Clic para alternar</yellow>" : "<yellow>▸ Click to toggle</yellow>"
                )
                .glow(hudEnabled)
                .hideAll()
                .build(), (p, c) -> {
            if (manager.getHudService() != null) {
                boolean nowEnabled = manager.getHudService().toggleHud(p);
                manager.getLocalizationService().sendMessage(p, nowEnabled ? "hud-toggled-on" : "hud-toggled-off");
            }
            refresh();
        });

        // Border Particles (slot 14)
        setItem(MenuLayout.SETTINGS_BORDER, ItemBuilder.of(Material.GLOWSTONE_DUST)
                .name(es ? "<rust><bold>VER FRONTERA</bold></rust>" : "<rust><bold>SHOW BORDER</bold></rust>")
                .lore(
                        es ? "<dark_gray>▪ Perímetro Territorial</dark_gray>" : "<dark_gray>▪ Territory Perimeter</dark_gray>",
                        "",
                        es ? "<metal>Dibuja partículas en tu frontera 10s.</metal>"
                           : "<metal>Draws border particles for 10s.</metal>",
                        "",
                        es ? "<yellow>▸ Clic para activar</yellow>" : "<yellow>▸ Click to activate</yellow>"
                )
                .hideAll()
                .build(), (p, c) -> {
            p.closeInventory();
            if (manager.getWorldEffectsService() != null) {
                manager.getWorldEffectsService().showBorder(p, clan);
            }
        });

        // Disband Clan (slot 16 — Leader only)
        ClanMember actor = clan.getMember(viewer.getUniqueId());
        if (actor != null && actor.getRole() == ClanRole.LEADER) {
            setItem(MenuLayout.SETTINGS_DISBAND, ItemBuilder.of(Material.TNT)
                    .name(es ? "<blood><bold>DISOLVER CLAN</bold></blood>" : "<blood><bold>DISBAND CLAN</bold></blood>")
                    .lore(
                            es ? "<dark_gray>▪ Zona Peligrosa</dark_gray>" : "<dark_gray>▪ Danger Zone</dark_gray>",
                            "",
                            es ? "<blood>¡Acción irreversible!</blood>" : "<blood>Irreversible action!</blood>",
                            es ? "<metal>Libera el territorio y elimina el clan.</metal>" : "<metal>Releases territory and deletes the clan.</metal>",
                            es ? "<warn>Pedirá escribir el nombre exacto en chat.</warn>" : "<warn>Requires typing exact clan name in chat.</warn>"
                    )
                    .hideAll()
                    .build(), (p, c) -> {
                p.closeInventory();
                manager.getLocalizationService().sendMessage(p, "gui-prompt-disband", "{CLAN}", clan.getName());
                manager.getChatPromptManager().prompt(p, 20, input -> {
                    Clan active = manager.getClanService().getClanByPlayer(p.getUniqueId());
                    if (active == null || !active.getId().equals(clan.getId())) {
                        manager.getLocalizationService().sendMessage(p, "clan-not-in-clan");
                        return;
                    }
                    ClanMember currentActor = active.getMember(p.getUniqueId());
                    if (currentActor == null || currentActor.getRole() != ClanRole.LEADER) {
                        manager.getLocalizationService().sendMessage(p, "no-permission");
                        return;
                    }
                    if (input.equals(active.getName())) {
                        manager.getClanService().disbandClan(p, active);
                    } else {
                        manager.getLocalizationService().sendMessage(p, "gui-prompt-disband-mismatch");
                        manager.playErrorSound(p);
                    }
                });
            });
        }

        setFooterDock(() -> new ClanMainMenu(manager, viewer, clan).open(),
                es ? "<warn><bold>« Volver al Clan</bold></warn>" : "<warn><bold>« Back to Clan</bold></warn>",
                true, true);
    }
}
