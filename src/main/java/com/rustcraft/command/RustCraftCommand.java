package com.rustcraft.command;

import com.rustcraft.RustCraftPlugin;
import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.StructureType;
import com.rustcraft.service.ConfigService;
import com.rustcraft.service.LocalizationService;
import com.rustcraft.storage.SqliteClanRepository;
import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class RustCraftCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SPECIAL_ITEMS = List.of(
            "c4", "key", "banner", "berserk", "core",
            "syringe", "flare", "landmine", "radar", "hammer", "lock",
            "cleaver", "blade", "crossbow", "flamethrower", "shield",
            "hazmat", "hazmat_chest", "hazmat_legs", "hazmat_boots",
            "scrap_helmet", "scrap_chest", "scrap_legs", "scrap_boots"
    );

    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final LocalizationService localizationService;

    public RustCraftCommand(JavaPlugin plugin, ConfigService configService, LocalizationService localizationService) {
        this.plugin = plugin;
        this.configService = configService;
        this.localizationService = localizationService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("rustcraft.admin")) {
            localizationService.sendMessage(sender, "no-permission");
            return true;
        }

        if (args.length > 0) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("reload")) {
                configService.loadConfig();
                localizationService.loadMessages();
                if (plugin instanceof RustCraftPlugin rcp) {
                    if (rcp.getResupplyService() != null) {
                        rcp.getResupplyService().reload();
                        rcp.getResupplyService().start();
                    }
                    if (rcp.getStructureService() != null) {
                        rcp.getStructureService().reload();
                    }
                    if (rcp.getEconomyService() != null) {
                        rcp.getEconomyService().reloadShopConfig();
                    }
                    if (rcp.getDynmapHook() != null) {
                        rcp.getDynmapHook().refreshAll();
                    }
                    if (rcp.getResourcePackService() != null) {
                        rcp.getResourcePackService().reload();
                    }
                    if (rcp.getWorldEffectsService() != null) {
                        rcp.getWorldEffectsService().refreshAllHolograms();
                    }
                    if (rcp.getHudService() != null) {
                        rcp.getHudService().refreshWarBossBars();
                    }
                }
                localizationService.sendMessage(sender, "config-reloaded");
                return true;
            }

            if (sub.equals("give")) {
                if (args.length < 3) {
                    localizationService.sendMessage(sender, "usage-give");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    localizationService.sendMessage(sender, "player-not-found");
                    return true;
                }
                if (plugin instanceof RustCraftPlugin rcp && rcp.getSpecialItemService() != null) {
                    Clan targetClan = rcp.getClanService().getClanByPlayer(target.getUniqueId());
                    String clanName = targetClan != null ? targetClan.getName() : "Clan";
                    ItemStack specialItem = rcp.getSpecialItemService().createByType(args[2], clanName);
                    if (specialItem == null) {
                        localizationService.sendMessage(sender, "unknown-special-item");
                        return true;
                    }
                    target.getInventory().addItem(specialItem);
                    localizationService.sendMessage(sender, "special-item-given",
                            "{ITEM}", args[2].toUpperCase(Locale.ROOT),
                            "{PLAYER}", target.getName());
                }
                return true;
            }

            if (sub.equals("structure") || sub.equals("struct")) {
                handleStructureAdmin(sender, args);
                return true;
            }

            if (sub.equals("xp")) {
                handleXpAdmin(sender, args);
                return true;
            }

            if (sub.equals("stats")) {
                handleStatsAdmin(sender);
                return true;
            }
        }

        localizationService.sendComponent(sender, localizationService.parse(Theme.separator()));
        localizationService.sendRawMessage(sender, "admin-header", "{VERSION}", plugin.getPluginMeta().getVersion());
        localizationService.sendRawMessage(sender, "admin-help-reload");
        localizationService.sendRawMessage(sender, "admin-help-give");
        localizationService.sendRawMessage(sender, "admin-help-structure");
        localizationService.sendRawMessage(sender, "admin-help-xp");
        localizationService.sendRawMessage(sender, "admin-help-stats");
        localizationService.sendComponent(sender, localizationService.parse(Theme.separator()));
        return true;
    }

    private void handleStructureAdmin(CommandSender sender, String[] args) {
        if (!(plugin instanceof RustCraftPlugin rcp) || rcp.getStructureService() == null) return;
        if (args.length < 2) {
            localizationService.sendMessage(sender, "usage-structure");
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "spawn" -> {
                if (!(sender instanceof Player player)) {
                    localizationService.sendMessage(sender, "only-players");
                    return;
                }
                if (args.length < 3) {
                    localizationService.sendMessage(sender, "usage-structure");
                    return;
                }
                StructureType type;
                try {
                    type = StructureType.valueOf(args[2].toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ex) {
                    localizationService.sendMessage(sender, "structure-unknown-type");
                    return;
                }
                // Spawn 8 blocks ahead of the player so they don't get suffocated inside blocks
                org.bukkit.util.Vector dir = player.getLocation().getDirection().setY(0);
                if (dir.lengthSquared() < 1e-4) {
                    dir = new org.bukkit.util.Vector(1, 0, 0);
                } else {
                    dir.normalize();
                }
                Location spawnTarget = player.getLocation().add(dir.multiply(8));
                Location builtAt = rcp.getStructureService().spawnStructureAt(spawnTarget, type);
                if (builtAt != null) {
                    localizationService.sendMessage(player, "structure-spawned",
                            "{TYPE}", type.getDisplayName(),
                            "{X}", String.valueOf(builtAt.getBlockX()),
                            "{Y}", String.valueOf(builtAt.getBlockY()),
                            "{Z}", String.valueOf(builtAt.getBlockZ()));
                }
            }
            case "list" -> {
                List<SqliteClanRepository.StructureRecord> list = rcp.getStructureService().getGeneratedStructureRecords();
                if (list.isEmpty()) {
                    localizationService.sendMessage(sender, "structure-list-empty");
                    return;
                }
                localizationService.sendComponent(sender, localizationService.parse(Theme.separator()));
                localizationService.sendRawMessage(sender, "structure-list-header", "{COUNT}", String.valueOf(list.size()));
                int limit = Math.min(list.size(), 25);
                for (int i = 0; i < limit; i++) {
                    SqliteClanRepository.StructureRecord rec = list.get(i);
                    int num = i + 1;
                    int bx = rec.chunkX() * 16 + 8;
                    int bz = rec.chunkZ() * 16 + 8;
                    Component row = localizationService.parse(
                            "<warn>#" + num + "</warn> <rust>" + rec.type() + "</rust> <metal>(" + rec.world() + ": " + bx + ", " + bz + ")</metal> "
                    ).append(localizationService.parse("<rad><bold>[TP]</bold></rad>")
                            .clickEvent(ClickEvent.runCommand("/rustcraft structure tp " + num)));
                    localizationService.sendComponent(sender, row);
                }
                localizationService.sendComponent(sender, localizationService.parse(Theme.separator()));
            }
            case "tp" -> {
                if (!(sender instanceof Player player)) {
                    localizationService.sendMessage(sender, "only-players");
                    return;
                }
                if (args.length < 3) {
                    localizationService.sendMessage(sender, "usage-structure");
                    return;
                }
                Location dest = null;
                String tpLabel = args[2];
                try {
                    int idx = Integer.parseInt(args[2]);
                    dest = rcp.getStructureService().getStructureTeleportLocation(idx);
                    tpLabel = "#" + idx;
                } catch (NumberFormatException e) {
                    // Also allow teleporting by structure type name (e.g. /rustcraft structure tp bunker)
                    List<SqliteClanRepository.StructureRecord> all = rcp.getStructureService().getGeneratedStructureRecords();
                    String wanted = args[2].toUpperCase(Locale.ROOT);
                    for (int i = 0; i < all.size(); i++) {
                        if (all.get(i).type().equalsIgnoreCase(wanted)) {
                            dest = rcp.getStructureService().getStructureTeleportLocation(i + 1);
                            tpLabel = wanted + " (#" + (i + 1) + ")";
                            break;
                        }
                    }
                }
                if (dest == null) {
                    localizationService.sendMessage(player, "structure-not-found");
                    return;
                }
                final String finalLabel = tpLabel;
                player.teleportAsync(dest).thenAccept(ok -> {
                    if (ok && player.isOnline()) {
                        localizationService.sendMessage(player, "structure-tp-success", "{INDEX}", finalLabel);
                    }
                });
            }
            default -> localizationService.sendMessage(sender, "usage-structure");
        }
    }

    private void handleXpAdmin(CommandSender sender, String[] args) {
        if (!(plugin instanceof RustCraftPlugin rcp) || rcp.getProgressionService() == null) return;
        if (args.length < 3) {
            localizationService.sendMessage(sender, "usage-xp");
            return;
        }
        Clan clan = rcp.getClanService().getClanByName(args[1]);
        if (clan == null) clan = rcp.getClanService().getClanByTag(args[1]);
        if (clan == null) {
            localizationService.sendMessage(sender, "war-clan-not-found");
            return;
        }
        try {
            long xp = Long.parseLong(args[2]);
            rcp.getProgressionService().awardXp(clan, xp, "Admin");
            localizationService.sendMessage(sender, "admin-xp-given",
                    "{XP}", String.valueOf(xp), "{CLAN}", clan.getName());
        } catch (NumberFormatException e) {
            localizationService.sendMessage(sender, "invalid-number");
        }
    }

    private void handleStatsAdmin(CommandSender sender) {
        if (!(plugin instanceof RustCraftPlugin rcp) || rcp.getMetricsService() == null) return;
        var s = rcp.getMetricsService().captureSnapshot();
        localizationService.sendComponent(sender, localizationService.parse(Theme.separator()));
        localizationService.sendRawMessage(sender, "admin-stats-header", "{VERSION}", plugin.getPluginMeta().getVersion());
        localizationService.sendRawMessage(sender, "admin-stats-line",
                "{CLANS}", String.valueOf(s.clanCount()),
                "{MEMBERS}", String.valueOf(s.totalMembers()),
                "{WARS}", String.valueOf(s.activeWars()),
                "{LOCKS}", String.valueOf(s.locksCount()),
                "{MINES}", String.valueOf(s.landminesCount()),
                "{BOUNTIES}", String.valueOf(s.bountiesCount()),
                "{STRUCTURES}", String.valueOf(s.structuresCount()),
                "{SCHEMS}", String.valueOf(s.worldEditSchematics()),
                "{RAM_USED}", String.valueOf(s.usedMemoryMb()),
                "{RAM_MAX}", String.valueOf(s.maxMemoryMb()));
        localizationService.sendComponent(sender, localizationService.parse(Theme.separator()));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("rustcraft.admin")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return List.of("reload", "give", "structure", "xp", "stats").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            if (sub.equals("give")) {
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                        .toList();
            }
            if (sub.equals("structure") || sub.equals("struct")) {
                return List.of("spawn", "list", "tp").stream()
                        .filter(s -> s.startsWith(args[1].toLowerCase(Locale.ROOT)))
                        .toList();
            }
            if (sub.equals("xp") && plugin instanceof RustCraftPlugin rcp) {
                return rcp.getClanService().getAllClans().stream()
                        .map(Clan::getName)
                        .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                        .toList();
            }
        }
        if (args.length == 3) {
            if (sub.equals("give")) {
                return SPECIAL_ITEMS.stream()
                        .filter(s -> s.startsWith(args[2].toLowerCase(Locale.ROOT)))
                        .toList();
            }
            if ((sub.equals("structure") || sub.equals("struct")) && (args[1].equalsIgnoreCase("spawn") || args[1].equalsIgnoreCase("tp"))) {
                return Arrays.stream(StructureType.values())
                        .map(t -> t.name().toLowerCase(Locale.ROOT))
                        .filter(s -> s.startsWith(args[2].toLowerCase(Locale.ROOT)))
                        .toList();
            }
        }
        return Collections.emptyList();
    }
}
