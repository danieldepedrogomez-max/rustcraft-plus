package com.rustcraft.command;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.domain.service.ClanLevelCurve;
import com.rustcraft.listener.ClanChatListener;
import com.rustcraft.service.ClanService;
import com.rustcraft.service.ConfigService;
import com.rustcraft.service.EconomyService;
import com.rustcraft.service.LocalizationService;
import com.rustcraft.service.ResupplyService;
import com.rustcraft.service.WarService;
import com.rustcraft.ui.Bars;
import com.rustcraft.ui.HudService;
import com.rustcraft.ui.ResourcePackService;
import com.rustcraft.ui.Theme;
import com.rustcraft.ui.WorldEffectsService;
import com.rustcraft.ui.menu.ClanBoardMenu;
import com.rustcraft.ui.menu.ClanDirectoryMenu;
import com.rustcraft.ui.menu.ClanJoinRequestsMenu;
import com.rustcraft.ui.menu.ClanRolesMenu;
import com.rustcraft.ui.menu.ClanShopMenu;
import com.rustcraft.ui.menu.ClanTasksMenu;
import com.rustcraft.ui.menu.ClanUpgradesMenu;
import com.rustcraft.ui.menu.MenuManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.*;

public class ClanCommand implements CommandExecutor, TabCompleter {
    private record HelpEntry(String syntax, String descKey, String perm, String minRole) {}

    private static final List<HelpEntry> HELP_ENTRIES = List.of(
            new HelpEntry("/clan", "help-cmd-menu", "rustcraft.clan.use", "—"),
            new HelpEntry("/clan create <nombre> [tag]", "help-cmd-create", "rustcraft.clan.create", "—"),
            new HelpEntry("/clan invite <jugador>", "help-cmd-invite", "rustcraft.clan.use", "Officer+"),
            new HelpEntry("/clan accept [clan]", "help-cmd-accept", "rustcraft.clan.use", "—"),
            new HelpEntry("/clan deny [clan]", "help-cmd-deny", "rustcraft.clan.use", "—"),
            new HelpEntry("/clan leave", "help-cmd-leave", "rustcraft.clan.use", "Member+"),
            new HelpEntry("/clan kick <jugador>", "help-cmd-kick", "rustcraft.clan.use", "Officer+"),
            new HelpEntry("/clan lead <jugador>", "help-cmd-lead", "rustcraft.clan.use", "Leader"),
            new HelpEntry("/clan movechest", "help-cmd-movechest", "rustcraft.clan.use", "Officer+"),
            new HelpEntry("/clan tp", "help-cmd-tp", "rustcraft.clan.use", "Member+"),
            new HelpEntry("/clan border", "help-cmd-border", "rustcraft.clan.use", "Member+"),
            new HelpEntry("/clan members", "help-cmd-members", "rustcraft.clan.use", "Member+"),
            new HelpEntry("/clan info [clan]", "help-cmd-info", "rustcraft.clan.use", "—"),
            new HelpEntry("/clan needs", "help-cmd-needs", "rustcraft.clan.use", "Member+"),
            new HelpEntry("/clan war <clan>", "help-cmd-war", "rustcraft.clan.use", "Leader"),
            new HelpEntry("/clan shop", "help-cmd-shop", "rustcraft.clan.use", "Member+"),
            new HelpEntry("/clan upgrades", "help-cmd-upgrades", "rustcraft.clan.use", "Member+"),
            new HelpEntry("/clan roles", "help-cmd-roles", "rustcraft.clan.use", "Member+"),
            new HelpEntry("/clan tasks", "help-cmd-tasks", "rustcraft.clan.use", "Member+"),
            new HelpEntry("/clan board", "help-cmd-board", "rustcraft.clan.use", "Member+"),
            new HelpEntry("/clan deposit <cantidad>", "help-cmd-deposit", "rustcraft.clan.deposit", "Member+"),
            new HelpEntry("/clan withdraw <cantidad>", "help-cmd-withdraw", "rustcraft.clan.withdraw", "Officer+"),
            new HelpEntry("/clan bounty <jugador> <cant>", "help-cmd-bounty", "rustcraft.clan.bounty", "—"),
            new HelpEntry("/clan chat [mensaje]", "help-cmd-chat", "rustcraft.clan.use", "Member+"),
            new HelpEntry("/clan pack", "help-cmd-pack", "rustcraft.clan.use", "—"),
            new HelpEntry("/clan disband", "help-cmd-disband", "rustcraft.clan.use", "Leader")
    );
    private static final int HELP_PAGE_SIZE = 7;

    private final ClanService clanService;
    private final ConfigService configService;
    private final LocalizationService localizationService;
    private final ClanChatListener clanChatListener;
    private final ResupplyService resupplyService;
    private final WarService warService;
    private final EconomyService economyService;
    private final MenuManager menuManager;
    private final HudService hudService;
    private final WorldEffectsService worldEffectsService;
    private final ResourcePackService resourcePackService;

    public ClanCommand(ClanService clanService, ConfigService configService, LocalizationService localizationService,
                       ClanChatListener clanChatListener, ResupplyService resupplyService, WarService warService,
                       EconomyService economyService, MenuManager menuManager, HudService hudService,
                       WorldEffectsService worldEffectsService, ResourcePackService resourcePackService) {
        this.clanService = clanService;
        this.configService = configService;
        this.localizationService = localizationService;
        this.clanChatListener = clanChatListener;
        this.resupplyService = resupplyService;
        this.warService = warService;
        this.economyService = economyService;
        this.menuManager = menuManager;
        this.hudService = hudService;
        this.worldEffectsService = worldEffectsService;
        this.resourcePackService = resourcePackService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            localizationService.sendMessage(sender, "only-players");
            return true;
        }

        if (!player.hasPermission("rustcraft.clan.use")) {
            localizationService.sendMessage(player, "no-permission");
            return true;
        }

        if (args.length == 0) {
            if (configService.isUiGuiEnabled() && menuManager != null) {
                menuManager.openClanHome(player);
            } else {
                sendHelp(player, 1);
            }
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        String canonical = switch (sub) {
            case "c" -> "chat";
            case "gui" -> "menu";
            case "tienda" -> "shop";
            case "mejoras", "tree" -> "upgrades";
            case "tareas" -> "tasks";
            case "anuncios", "reglas", "announcements", "rules" -> "board";
            case "resourcepack" -> "pack";
            default -> sub;
        };
        String subPerm = "rustcraft.clan." + canonical;
        if (player.isPermissionSet(subPerm) && !player.hasPermission(subPerm)) {
            localizationService.sendMessage(player, "no-permission");
            return true;
        }

        switch (sub) {
            case "menu", "gui" -> {
                if (menuManager != null) menuManager.openClanHome(player);
            }
            case "list", "browse", "clanes", "directory" -> {
                if (menuManager != null) new ClanDirectoryMenu(menuManager, player, 0).open();
            }
            case "requests", "solicitudes" -> {
                Clan c = clanService.getClanByPlayer(player.getUniqueId());
                if (c == null) {
                    localizationService.sendMessage(player, "clan-not-in-clan");
                } else if (menuManager != null) {
                    new ClanJoinRequestsMenu(menuManager, player, c).open();
                }
            }
            case "help", "?" -> handleHelp(player, args);
            case "border" -> handleBorder(player);
            case "hud" -> handleHudToggle(player);
            case "pack", "resourcepack" -> handlePack(player);
            case "shop", "tienda" -> openSubMenu(player, "shop");
            case "upgrades", "tree", "mejoras" -> openSubMenu(player, "upgrades");
            case "roles" -> openSubMenu(player, "roles");
            case "tasks", "tareas" -> openSubMenu(player, "tasks");
            case "board", "announcements", "anuncios", "rules", "reglas" -> openSubMenu(player, "board");
            case "create" -> handleCreate(player, args);
            case "disband" -> handleDisband(player);
            case "invite" -> handleInvite(player, args);
            case "accept" -> handleAccept(player, args);
            case "deny" -> handleDeny(player, args);
            case "leave" -> handleLeave(player);
            case "kick" -> handleKick(player, args);
            case "lead" -> handleLead(player, args);
            case "movechest" -> handleMoveChest(player);
            case "tp" -> handleTp(player);
            case "members" -> handleMembers(player);
            case "info" -> handleInfo(player, args);
            case "needs" -> handleNeeds(player);
            case "war" -> handleWar(player, args);
            case "deposit" -> handleDeposit(player, args);
            case "withdraw" -> handleWithdraw(player, args);
            case "bounty" -> handleBounty(player, args);
            case "chat", "c" -> handleChat(player, args);
            default -> sendHelp(player, 1);
        }
        return true;
    }

    private void handleHelp(Player player, String[] args) {
        int page = 1;
        if (args.length >= 2) {
            try {
                page = Integer.parseInt(args[1]);
            } catch (NumberFormatException ignored) {}
        }
        sendHelp(player, page);
    }

    private void handleBorder(Player player) {
        Clan clan = clanService.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(player, "clan-not-in-clan");
            return;
        }
        if (worldEffectsService != null) {
            worldEffectsService.showBorder(player, clan);
        }
    }

    private void handleHudToggle(Player player) {
        if (hudService != null) {
            boolean enabled = hudService.toggleHud(player);
            localizationService.sendMessage(player, enabled ? "hud-toggled-on" : "hud-toggled-off");
        }
    }

    private void handlePack(Player player) {
        if (resourcePackService != null) {
            resourcePackService.sendPack(player);
        }
    }

    private void openSubMenu(Player player, String which) {
        Clan clan = clanService.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(player, "clan-not-in-clan");
            return;
        }
        if (menuManager == null) return;
        switch (which) {
            case "shop" -> new ClanShopMenu(menuManager, player, clan).open();
            case "upgrades" -> new ClanUpgradesMenu(menuManager, player, clan).open();
            case "roles" -> new ClanRolesMenu(menuManager, player, clan).open();
            case "tasks" -> new ClanTasksMenu(menuManager, player, clan).open();
            case "board" -> new ClanBoardMenu(menuManager, player, clan).open();
        }
    }

    private void handleCreate(Player player, String[] args) {
        if (!player.hasPermission("rustcraft.clan.create")) {
            localizationService.sendMessage(player, "no-permission");
            return;
        }
        if (args.length < 2) {
            localizationService.sendMessage(player, "usage-create");
            return;
        }

        Block targetBlock = player.getTargetBlockExact(5);
        if (targetBlock == null || targetBlock.getType() != Material.BARREL) {
            localizationService.sendMessage(player, "clan-must-look-chest");
            return;
        }

        String name = args[1];
        String tag = args.length >= 3 ? args[2] : null;
        clanService.createClan(player, name, tag, targetBlock.getLocation());
    }

    private void handleDisband(Player player) {
        Clan clan = clanService.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(player, "clan-not-in-clan");
            return;
        }

        ClanMember member = clan.getMember(player.getUniqueId());
        if (member == null || member.getRole() != ClanRole.LEADER) {
            localizationService.sendMessage(player, "no-permission");
            return;
        }

        clanService.disbandClan(player, clan);
    }

    private void handleInvite(Player player, String[] args) {
        if (args.length < 2) {
            localizationService.sendMessage(player, "usage-invite");
            return;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null || !target.isOnline()) {
            localizationService.sendMessage(player, "player-not-found");
            return;
        }

        clanService.invitePlayer(player, target);
    }

    private void handleAccept(Player player, String[] args) {
        String clanName = args.length >= 2 ? args[1] : null;
        clanService.acceptInvitation(player, clanName);
    }

    private void handleDeny(Player player, String[] args) {
        String clanName = args.length >= 2 ? args[1] : null;
        clanService.denyInvitation(player, clanName);
    }

    private void handleLeave(Player player) {
        clanService.leaveClan(player);
    }

    private void handleKick(Player player, String[] args) {
        if (args.length < 2) {
            localizationService.sendMessage(player, "usage-kick");
            return;
        }
        clanService.kickMember(player, args[1]);
    }

    private void handleLead(Player player, String[] args) {
        if (args.length < 2) {
            localizationService.sendMessage(player, "usage-lead");
            return;
        }
        clanService.transferLeadership(player, args[1]);
    }

    private void handleMoveChest(Player player) {
        Block targetBlock = player.getTargetBlockExact(5);
        if (targetBlock == null || targetBlock.getType() != Material.BARREL) {
            localizationService.sendMessage(player, "clan-must-look-chest");
            return;
        }

        clanService.moveClanChest(player, targetBlock.getLocation());
    }

    private void handleTp(Player player) {
        clanService.teleportToClanChest(player);
    }

    private void handleMembers(Player player) {
        Clan clan = clanService.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(player, "clan-not-in-clan");
            return;
        }

        localizationService.sendComponent(player, localizationService.parse(Theme.separator()));
        localizationService.sendRawMessage(player, "members-header",
                "{CLAN}", clan.getName(),
                "{TAG}", clan.getTag(),
                "{COUNT}", String.valueOf(clan.getMemberCount()),
                "{MAX}", String.valueOf(configService.getMaxMembers()));

        clan.getLeader().ifPresent(leader -> sendMemberRow(player, "<blood>👑 [" + localizationService.getRaw("role-leader") + "]</blood>", leader));
        for (ClanMember officer : clan.getOfficers()) {
            sendMemberRow(player, "<warn>⭐ [" + localizationService.getRaw("role-officer") + "]</warn>", officer);
        }
        for (ClanMember member : clan.getRegularMembers()) {
            sendMemberRow(player, "<metal>● [" + localizationService.getRaw("role-member") + "]</metal>", member);
        }
        localizationService.sendComponent(player, localizationService.parse(Theme.separator()));
    }

    private void sendMemberRow(Player viewer, String roleBadgeMini, ClanMember member) {
        Component badge = localizationService.parse(roleBadgeMini);
        Component name = localizationService.parse(" <white>" + member.getName() + "</white> ");
        Component status = localizationService.getComponent(isOnline(member) ? "status-online" : "status-offline");
        localizationService.sendComponent(viewer, badge.append(name).append(status));
    }

    private boolean isOnline(ClanMember member) {
        Player p = Bukkit.getPlayer(member.getUniqueId());
        return p != null && p.isOnline();
    }

    private void handleInfo(Player player, String[] args) {
        Clan clan;
        if (args.length >= 2) {
            clan = clanService.getClanByName(args[1]);
            if (clan == null) clan = clanService.getClanByTag(args[1]);
        } else {
            clan = clanService.getClanByPlayer(player.getUniqueId());
        }

        if (clan == null) {
            localizationService.sendMessage(player, "clan-not-in-clan");
            return;
        }

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        Territory t = clan.getTerritory();
        int radius = t != null ? t.getRadius() : configService.getRadiusForLevel(clan.getLevel());

        localizationService.sendComponent(player, localizationService.parse(Theme.separator()));
        localizationService.sendRawMessage(player, "info-header", "{CLAN}", clan.getName(), "{TAG}", clan.getTag());
        localizationService.sendRawMessage(player, "info-level",
                "{LEVEL}", String.valueOf(clan.getLevel()),
                "{RADIUS}", String.valueOf(radius));
        long nextXp = ClanLevelCurve.xpRequiredForLevel(Math.min(ClanLevelCurve.MAX_LEVEL, clan.getLevel() + 1));
        Component xpBar = localizationService.parse(Bars.miniBar(ClanLevelCurve.progressToNextLevel(clan.getXp()), 10));
        localizationService.sendComponent(player, localizationService.getComponent("info-xp",
                Placeholder.unparsed("xp", String.valueOf(clan.getXp())),
                Placeholder.unparsed("next", String.valueOf(nextXp)),
                Placeholder.unparsed("points", String.valueOf(clan.getPoints())),
                Placeholder.component("bar", xpBar)));
        localizationService.sendRawMessage(player, "info-leader",
                "{LEADER}", clan.getLeader().map(ClanMember::getName).orElse("—"),
                "{MEMBERS}", String.valueOf(clan.getMemberCount()),
                "{MAX}", String.valueOf(clanService.getProgressionService() != null
                        ? clanService.getProgressionService().getEffectiveMaxMembers(clan)
                        : configService.getMaxMembers()));
        localizationService.sendRawMessage(player, "info-stats",
                "{KILLS}", String.valueOf(clan.getKills()),
                "{WINS}", String.valueOf(clan.getWarWins()),
                "{LOSSES}", String.valueOf(clan.getWarLosses()));
        localizationService.sendRawMessage(player, "info-economy",
                "{BALANCE}", localizationService.formatMoney(clan.getBalance()),
                "{VALUE}", localizationService.formatMoney(clan.getCachedTerritoryValue()));
        localizationService.sendRawMessage(player, "info-founded",
                "{DATE}", sdf.format(new Date(clan.getCreatedAt())));

        if (t != null && clan.isMember(player.getUniqueId())) {
            Component chestLine = localizationService.getComponent("info-chest",
                    "{WORLD}", t.getWorld(),
                    "{X}", String.valueOf(t.getCenterX()),
                    "{Y}", String.valueOf(t.getCenterY()),
                    "{Z}", String.valueOf(t.getCenterZ()))
                    .hoverEvent(HoverEvent.showText(localizationService.getComponent("info-chest-hover")))
                    .clickEvent(ClickEvent.suggestCommand(t.getCenterX() + " " + t.getCenterY() + " " + t.getCenterZ()));
            localizationService.sendComponent(player, chestLine);
        }
        if (clan.isDragonEggProtected()) {
            localizationService.sendRawMessage(player, "info-dragon");
        }
        localizationService.sendComponent(player, localizationService.parse(Theme.separator()));
    }

    private void handleChat(Player player, String[] args) {
        Clan clan = clanService.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(player, "clan-not-in-clan");
            return;
        }

        if (args.length == 1) {
            boolean active = clanService.toggleClanChat(player.getUniqueId());
            localizationService.sendMessage(player, active ? "chat-mode-clan" : "chat-mode-global");
        } else {
            String msg = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
            clanChatListener.sendClanChatMessage(clan, player, msg);
        }
    }

    private void handleNeeds(Player player) {
        Clan clan = clanService.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(player, "clan-not-in-clan");
            return;
        }

        ResupplyService.ResupplyNeedsReport report = resupplyService.getNeedsReport(clan);

        localizationService.sendComponent(player, localizationService.parse(Theme.separator()));
        localizationService.sendRawMessage(player, "resupply-needs-header", "{CLAN}", clan.getName());
        if (report.isDragonEggProtected()) {
            localizationService.sendRawMessage(player, "resupply-status-dragon");
        } else if (report.isProtected()) {
            localizationService.sendRawMessage(player, "resupply-status-active", "{TIME}", report.remainingTimeString());
        } else {
            localizationService.sendRawMessage(player, "resupply-status-expired");
        }
        localizationService.sendRawMessage(player, "resupply-footprint",
                "{BLOCKS}", String.valueOf(report.footprint().totalBuildingBlocks()),
                "{CONTAINERS}", String.valueOf(report.footprint().containers()),
                "{CYCLES}", String.valueOf(report.fullCyclesCovered()));

        localizationService.sendRawMessage(player, "resupply-next-cycle");
        for (Map.Entry<String, Integer> entry : report.requiredItems().entrySet()) {
            String matName = entry.getKey();
            int required = entry.getValue();
            int available = report.currentItems().getOrDefault(matName, 0);
            int missing = report.missingItems().getOrDefault(matName, 0);
            double ratio = required > 0 ? Math.min(1.0, (double) available / required) : 1.0;
            Component barComp = localizationService.parse(Bars.miniBar(ratio, 10));

            if (missing <= 0) {
                Component line = localizationService.getComponent("resupply-item-ok",
                        Placeholder.unparsed("item", matName),
                        Placeholder.unparsed("have", String.valueOf(available)),
                        Placeholder.unparsed("need", String.valueOf(required)),
                        Placeholder.component("bar", barComp));
                localizationService.sendComponent(player, line);
            } else {
                Component line = localizationService.getComponent("resupply-item-missing",
                        Placeholder.unparsed("item", matName),
                        Placeholder.unparsed("have", String.valueOf(available)),
                        Placeholder.unparsed("need", String.valueOf(required)),
                        Placeholder.unparsed("missing", String.valueOf(missing)),
                        Placeholder.component("bar", barComp));
                localizationService.sendComponent(player, line);
            }
        }
        localizationService.sendComponent(player, localizationService.parse(Theme.separator()));
    }

    private void handleWar(Player player, String[] args) {
        if (args.length < 2) {
            localizationService.sendMessage(player, "usage-war");
            return;
        }
        warService.declareWar(player, args[1]);
    }

    private void handleDeposit(Player player, String[] args) {
        if (!player.hasPermission("rustcraft.clan.deposit")) {
            localizationService.sendMessage(player, "no-permission");
            return;
        }
        if (args.length < 2) {
            localizationService.sendMessage(player, "usage-deposit");
            return;
        }
        try {
            double amount = Double.parseDouble(args[1].replace(",", "."));
            if (!Double.isFinite(amount) || amount <= 0.0) {
                localizationService.sendMessage(player, "invalid-number");
                return;
            }
            economyService.depositToClan(player, amount);
        } catch (NumberFormatException e) {
            localizationService.sendMessage(player, "invalid-number");
        }
    }

    private void handleWithdraw(Player player, String[] args) {
        if (!player.hasPermission("rustcraft.clan.withdraw")) {
            localizationService.sendMessage(player, "no-permission");
            return;
        }
        if (args.length < 2) {
            localizationService.sendMessage(player, "usage-withdraw");
            return;
        }
        try {
            double amount = Double.parseDouble(args[1].replace(",", "."));
            if (!Double.isFinite(amount) || amount <= 0.0) {
                localizationService.sendMessage(player, "invalid-number");
                return;
            }
            economyService.withdrawFromClan(player, amount);
        } catch (NumberFormatException e) {
            localizationService.sendMessage(player, "invalid-number");
        }
    }

    private void handleBounty(Player player, String[] args) {
        if (!player.hasPermission("rustcraft.clan.bounty")) {
            localizationService.sendMessage(player, "no-permission");
            return;
        }
        if (args.length < 3) {
            localizationService.sendMessage(player, "usage-bounty");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            localizationService.sendMessage(player, "player-not-found");
            return;
        }
        try {
            double amount = Double.parseDouble(args[2].replace(",", "."));
            if (!Double.isFinite(amount) || amount <= 0.0) {
                localizationService.sendMessage(player, "invalid-number");
                return;
            }
            economyService.addBounty(player, target, amount);
        } catch (NumberFormatException e) {
            localizationService.sendMessage(player, "invalid-number");
        }
    }

    private void sendHelp(Player player, int requestedPage) {
        int totalPages = (int) Math.ceil((double) HELP_ENTRIES.size() / HELP_PAGE_SIZE);
        int page = Math.max(1, Math.min(totalPages, requestedPage));
        int start = (page - 1) * HELP_PAGE_SIZE;
        int end = Math.min(HELP_ENTRIES.size(), start + HELP_PAGE_SIZE);

        localizationService.sendComponent(player, localizationService.parse(Theme.separator()));
        localizationService.sendRawMessage(player, "help-header",
                "{PAGE}", String.valueOf(page),
                "{TOTAL}", String.valueOf(totalPages));

        for (int i = start; i < end; i++) {
            HelpEntry entry = HELP_ENTRIES.get(i);
            String baseCmd = entry.syntax().split(" ")[0] + (entry.syntax().contains(" ") ? " " + entry.syntax().split(" ")[1] + " " : "");
            Component hover = localizationService.getComponent("help-hover",
                    "{PERM}", entry.perm(),
                    "{ROLE}", entry.minRole());

            Component row = localizationService.parse(
                    "<warn>" + entry.syntax() + "</warn> <metal>- " + localizationService.getRaw(entry.descKey()) + "</metal>"
            ).clickEvent(ClickEvent.suggestCommand(baseCmd.trim()))
             .hoverEvent(HoverEvent.showText(hover));

            localizationService.sendComponent(player, row);
        }

        // Interactive pagination footer: « Prev | 1/3 | Next »
        Component prevBtn = (page > 1)
                ? localizationService.getComponent("help-footer-prev").clickEvent(ClickEvent.runCommand("/clan help " + (page - 1)))
                : localizationService.getComponent("help-footer-disabled");
        Component nextBtn = (page < totalPages)
                ? localizationService.getComponent("help-footer-next").clickEvent(ClickEvent.runCommand("/clan help " + (page + 1)))
                : localizationService.getComponent("help-footer-disabled");
        Component mid = localizationService.parse(" <metal>· " + page + "/" + totalPages + " ·</metal> ");

        localizationService.sendComponent(player, prevBtn.append(mid).append(nextBtn));
        localizationService.sendComponent(player, localizationService.parse(Theme.separator()));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) return Collections.emptyList();

        if (args.length == 1) {
            List<String> subcommands = Arrays.asList(
                    "menu", "help", "border", "hud", "pack",
                    "shop", "upgrades", "roles", "tasks", "board", "rules", "announcements",
                    "create", "invite", "accept", "deny",
                    "leave", "kick", "lead", "movechest", "tp", "members", "info", "needs",
                    "war", "deposit", "withdraw", "bounty", "chat", "disband"
            );
            return subcommands.stream().filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }

        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            Clan clan = clanService.getClanByPlayer(player.getUniqueId());

            if (sub.equals("help")) {
                return List.of("1", "2", "3").stream().filter(p -> p.startsWith(args[1])).toList();
            } else if (sub.equals("kick") || sub.equals("lead")) {
                if (clan != null) {
                    return clan.getMembers().values().stream()
                            .map(ClanMember::getName)
                            .filter(n -> !n.equalsIgnoreCase(player.getName()))
                            .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                            .toList();
                }
            } else if (sub.equals("invite") || sub.equals("bounty")) {
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(n -> !n.equalsIgnoreCase(player.getName()))
                        .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                        .toList();
            } else if (sub.equals("info") || sub.equals("war")) {
                return clanService.getAllClans().stream()
                        .filter(c -> clan == null || !c.getId().equals(clan.getId()))
                        .map(Clan::getName)
                        .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                        .toList();
            }
        }
        return Collections.emptyList();
    }
}
