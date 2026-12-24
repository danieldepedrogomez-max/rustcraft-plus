package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanRole;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * 27-slot Clan Settings panel:
 * - Toggle Clan/Global chat
 * - Toggle personal HUD alerts
 * - Show territory border particles
 * - Disband Clan (Leader only, double confirmation via exact clan name in chat)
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
                es ? "<metal><bold>⚙ Ajustes · " + clan.getTag() + "</bold></metal>"
                   : "<metal><bold>⚙ Settings · " + clan.getTag() + "</bold></metal>"
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillBorder(Material.GRAY_STAINED_GLASS_PANE);

        // Chat Mode Toggle
        boolean clanChat = manager.getClanService().isClanChatActive(viewer.getUniqueId());
        setItem(MenuLayout.SETTINGS_CHAT_MODE, ItemBuilder.of(clanChat ? Material.LIME_CONCRETE : Material.LIGHT_GRAY_CONCRETE)
                .name(es ? "<warn><bold>💬 Modo de Chat</bold></warn>" : "<warn><bold>💬 Chat Mode</bold></warn>")
                .lore(
                        (es ? "<metal>Actual:</metal> " : "<metal>Current:</metal> ")
                                + (clanChat ? "<rad>Chat de Clan</rad>" : "<warn>Chat Global</warn>"),
                        "",
                        es ? "<rad>▶ Clic para alternar</rad>" : "<rad>▶ Click to toggle</rad>"
                )
                .glow(clanChat)
                .hideAll()
                .build(), (p, c) -> {
            boolean active = manager.getClanService().toggleClanChat(p.getUniqueId());
            manager.getLocalizationService().sendMessage(p, active ? "chat-mode-clan" : "chat-mode-global");
            refresh();
        });

        // Personal HUD Toggle
        boolean hudEnabled = manager.getHudService() == null || !manager.getHudService().isHudMuted(viewer.getUniqueId());
        setItem(MenuLayout.SETTINGS_HUD_TOGGLE, ItemBuilder.of(hudEnabled ? Material.ENDER_EYE : Material.ENDER_PEARL)
                .name(es ? "<rad><bold>👁 Avisos de HUD</bold></rad>" : "<rad><bold>👁 HUD Alerts</bold></rad>")
                .lore(
                        (es ? "<metal>Estado:</metal> " : "<metal>Status:</metal> ")
                                + (hudEnabled ? (es ? "<rad>Activado</rad>" : "<rad>Enabled</rad>")
                                              : (es ? "<blood>Silenciado</blood>" : "<blood>Muted</blood>")),
                        es ? "<metal>Controla BossBar, ActionBar y Titles propios</metal>"
                           : "<metal>Controls your personal BossBar, ActionBar & Titles</metal>",
                        "",
                        es ? "<rad>▶ Clic para alternar</rad>" : "<rad>▶ Click to toggle</rad>"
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

        // Border Particles
        setItem(MenuLayout.SETTINGS_BORDER, ItemBuilder.of(Material.GLOWSTONE_DUST)
                .name(es ? "<rust><bold>✦ Ver Frontera</bold></rust>" : "<rust><bold>✦ Show Border</bold></rust>")
                .lore(es ? "<metal>Dibuja partículas en tu perímetro durante 10s</metal>"
                         : "<metal>Draws border particles for 10 seconds</metal>")
                .hideAll()
                .build(), (p, c) -> {
            p.closeInventory();
            if (manager.getWorldEffectsService() != null) {
                manager.getWorldEffectsService().showBorder(p, clan);
            }
        });

        // Disband Clan (Leader only, double confirmation by typing clan name)
        ClanMember actor = clan.getMember(viewer.getUniqueId());
        if (actor != null && actor.getRole() == ClanRole.LEADER) {
            setItem(MenuLayout.SETTINGS_DISBAND, ItemBuilder.of(Material.TNT)
                    .name(es ? "<blood><bold>☠ Disolver Clan</bold></blood>" : "<blood><bold>☠ Disband Clan</bold></blood>")
                    .lore(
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

        setItem(MenuLayout.SETTINGS_BACK, ItemBuilder.of(Material.ARROW)
                .name(es ? "<warn>« Volver</warn>" : "<warn>« Back</warn>")
                .hideAll()
                .build(), (p, c) -> new ClanMainMenu(manager, p, clan).open());
    }
}
