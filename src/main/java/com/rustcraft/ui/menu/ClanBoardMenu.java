package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanAnnouncement;
import com.rustcraft.domain.model.ClanPermission;
import com.rustcraft.domain.model.ClanRule;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.*;

/**
 * 54-slot Clan Announcements (left) & Internal Rules (right) Board GUI.
 */
public class ClanBoardMenu extends Menu {
    private final Clan clan;

    public ClanBoardMenu(MenuManager manager, Player viewer, Clan clan) {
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
                es ? "<rust><bold>📢 Anuncios y Reglas · " + clan.getTag() + "</bold></rust>"
                   : "<rust><bold>📢 Announcements & Rules · " + clan.getTag() + "</bold></rust>"
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillBorder(Material.GRAY_STAINED_GLASS_PANE);
        // Vertical center divider
        for (int s : new int[]{13, 22, 31, 40}) {
            setItem(s, ItemBuilder.pane(Material.ORANGE_STAINED_GLASS_PANE).build());
        }

        boolean canPost = clan.hasPermission(viewer.getUniqueId(), ClanPermission.MANAGE_ANNOUNCEMENTS);
        boolean canEditRules = clan.hasPermission(viewer.getUniqueId(), ClanPermission.MANAGE_RULES);

        // Headers / Add buttons
        setItem(2, ItemBuilder.of(Material.BELL)
                .name(es ? "<rust><bold>📢 Anuncios del Clan</bold></rust>" : "<rust><bold>📢 Announcements</bold></rust>")
                .lore(canPost
                        ? (es ? "<rad>▶ Clic para publicar un anuncio</rad>" : "<rad>▶ Click to post an announcement</rad>")
                        : (es ? "<metal>Eventos y comunicados del clan</metal>" : "<metal>Clan events & notices</metal>"))
                .glow(canPost)
                .hideAll()
                .build(), canPost ? (p, c) -> promptAnnouncement(p) : null);

        setItem(6, ItemBuilder.of(Material.BOOK)
                .name(es ? "<warn><bold>📜 Reglas Internas</bold></warn>" : "<warn><bold>📜 Internal Rules</bold></warn>")
                .lore(canEditRules
                        ? (es ? "<rad>▶ Clic para añadir una regla</rad>" : "<rad>▶ Click to add a rule</rad>")
                        : (es ? "<metal>Normas internas de tu clan</metal>" : "<metal>Your clan's internal rules</metal>"))
                .glow(canEditRules)
                .hideAll()
                .build(), canEditRules ? (p, c) -> promptRule(p) : null);

        // Left side: Announcements
        List<ClanAnnouncement> anns = new ArrayList<>(clan.getAnnouncements().values());
        anns.sort(Comparator.comparing(ClanAnnouncement::isPinned).reversed()
                .thenComparing(ClanAnnouncement::getCreatedAt, Comparator.reverseOrder()));
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM HH:mm");

        int[] leftSlots = {10, 11, 12, 19, 20, 21, 28, 29, 30, 37, 38, 39};
        for (int i = 0; i < anns.size() && i < leftSlots.length; i++) {
            ClanAnnouncement a = anns.get(i);
            List<String> lore = new ArrayList<>();
            if (!a.getBody().isBlank()) lore.add("<metal>Info:</metal> <white>" + net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().escapeTags(a.getBody()) + "</white>");
            lore.add((es ? "<metal>Por " : "<metal>By ") + a.getAuthorName() + " · " + sdf.format(new Date(a.getCreatedAt())) + "</metal>");
            if (canPost) {
                lore.add("");
                lore.add(es ? "<warn>Clic izq.: Fijar/Desfijar · Shift+Der: Borrar</warn>"
                            : "<warn>Left: Pin/Unpin · Shift+Right: Delete</warn>");
            }
            String safeAnnTitle = net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().escapeTags(a.getTitle());
            setItem(leftSlots[i], ItemBuilder.of(a.isPinned() ? Material.GLOWSTONE_DUST : Material.PAPER)
                    .name((a.isPinned() ? "<warn>📌 " : "<rust>") + "<bold>" + safeAnnTitle + "</bold>" + (a.isPinned() ? "</warn>" : "</rust>"))
                    .lore(lore)
                    .glow(a.isPinned())
                    .hideAll()
                    .build(), canPost ? (p, click) -> {
                if (click.isShiftClick() && click.isRightClick()) {
                    manager.getManagementService().deleteAnnouncement(p, clan, a.getId());
                } else {
                    manager.getManagementService().togglePinAnnouncement(p, clan, a.getId());
                }
                refresh();
            } : null);
        }

        // Right side: Rules
        List<ClanRule> rules = new ArrayList<>(clan.getRules().values());
        rules.sort(Comparator.comparingInt(ClanRule::getOrder));
        int[] rightSlots = {14, 15, 16, 23, 24, 25, 32, 33, 34, 41, 42, 43};
        for (int i = 0; i < rules.size() && i < rightSlots.length; i++) {
            ClanRule r = rules.get(i);
            List<String> lore = new ArrayList<>();
            lore.add("<white>" + net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().escapeTags(r.getText()) + "</white>");
            if (canEditRules) {
                lore.add("");
                lore.add(es ? "<blood>Shift+Clic der.: Eliminar regla</blood>" : "<blood>Shift+Right-click: Delete rule</blood>");
            }
            setItem(rightSlots[i], ItemBuilder.of(Material.FILLED_MAP)
                    .name("<warn><bold>#" + r.getOrder() + "</bold></warn>")
                    .lore(lore)
                    .hideAll()
                    .build(), canEditRules ? (p, click) -> {
                if (click.isShiftClick() && click.isRightClick()) {
                    manager.getManagementService().deleteRule(p, clan, r.getId());
                    refresh();
                }
            } : null);
        }

        setItem(MenuLayout.LIST_BACK, ItemBuilder.of(Material.ARROW)
                .name(es ? "<warn>« Volver</warn>" : "<warn>« Back</warn>")
                .hideAll()
                .build(), (p, c) -> new ClanMainMenu(manager, p, clan).open());
    }

    private void promptAnnouncement(Player player) {
        player.closeInventory();
        promptAnnouncementTitle(player);
    }

    private void promptAnnouncementTitle(Player player) {
        manager.getLocalizationService().sendMessage(player, "announcement-prompt-title");
        manager.getChatPromptManager().prompt(player, 40, rawTitle -> {
            String title = rawTitle.trim();
            if (title.length() < 2 || title.length() > 56) {
                manager.getLocalizationService().sendMessage(player, "announcement-invalid");
                manager.playErrorSound(player);
                promptAnnouncementTitle(player);
                return;
            }
            promptAnnouncementBody(player, title);
        });
    }

    private void promptAnnouncementBody(Player player, String title) {
        manager.getLocalizationService().sendMessage(player, "announcement-prompt-body");
        manager.getChatPromptManager().prompt(player, 45, rawBody -> {
            String body = rawBody.trim();
            if (body.equals("-") || body.equalsIgnoreCase("no")
                    || body.equalsIgnoreCase("ninguno") || body.equalsIgnoreCase("none")) {
                body = "";
            }
            manager.getManagementService().postAnnouncement(player, clan, title, body, false);
            new ClanBoardMenu(manager, player, clan).open();
        });
    }

    private void promptRule(Player player) {
        player.closeInventory();
        manager.getLocalizationService().sendMessage(player, "rule-prompt");
        manager.getChatPromptManager().prompt(player, 35, input -> {
            manager.getManagementService().addRule(player, clan, input);
            new ClanBoardMenu(manager, player, clan).open();
        });
    }
}
