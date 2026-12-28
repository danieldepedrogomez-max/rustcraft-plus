package com.rustcraft.command;

import com.rustcraft.RustCraftPlugin;
import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.StructureCategory;
import com.rustcraft.domain.model.StructureInstance;
import com.rustcraft.domain.model.StructureType;
import com.rustcraft.hook.WorldEditHook;
import com.rustcraft.service.ConfigService;
import com.rustcraft.service.LocalizationService;
import com.rustcraft.service.StructureService;
import com.rustcraft.storage.SqliteClanRepository;
import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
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
        StructureService svc = rcp.getStructureService();

        switch (action) {
            case "paste", "spawn" -> {
                if (args.length < 3) {
                    localizationService.sendMessage(sender, "usage-structure");
                    return;
                }
                StructureType type = StructureType.parse(args[2]);
                if (type == null) {
                    localizationService.sendMessage(sender, "structure-unknown-type");
                    return;
                }

                // Syntax: /rc structure paste <type> [variant|random] [rot|random] [x y z] [force]
                String variant = (args.length >= 4 && !args[3].equalsIgnoreCase("force")) ? args[3] : null;
                Integer rotation = null;
                boolean force = false;
                Location targetLoc = null;

                for (String a : args) {
                    if (a.equalsIgnoreCase("force")) force = true;
                }
                if (args.length >= 5 && !args[4].equalsIgnoreCase("random") && !args[4].equalsIgnoreCase("force")) {
                    try {
                        rotation = Integer.parseInt(args[4]);
                    } catch (NumberFormatException ignored) {}
                }
                if (args.length >= 8) {
                    try {
                        int tx = Integer.parseInt(args[5]);
                        int ty = Integer.parseInt(args[6]);
                        int tz = Integer.parseInt(args[7]);
                        World w = (sender instanceof Player p) ? p.getWorld() : Bukkit.getWorlds().get(0);
                        targetLoc = new Location(w, tx, ty, tz);
                    } catch (NumberFormatException ignored) {}
                }

                if (targetLoc == null) {
                    if (!(sender instanceof Player player)) {
                        localizationService.sendMessage(sender, "only-players");
                        return;
                    }
                    org.bukkit.util.Vector dir = player.getLocation().getDirection().setY(0);
                    if (dir.lengthSquared() < 1e-4) dir = new org.bukkit.util.Vector(1, 0, 0);
                    else dir.normalize();
                    int offset = type.isMonument() ? 16 : 10;
                    targetLoc = player.getLocation().add(dir.multiply(offset));
                }

                // Default admin paste forces placement unless terrain check is requested; use 'check' to test terrain validation
                boolean skipTerrain = true;
                for (String a : args) {
                    if (a.equalsIgnoreCase("check")) skipTerrain = false;
                }
                if (force) skipTerrain = true;

                svc.pasteStructureAdmin(targetLoc, type, variant, rotation, skipTerrain, res -> {
                    if (!res.success() || res.instance() == null) {
                        localizationService.sendMessage(sender, "structure-paste-failed",
                                "{REASON}", res.message() != null ? res.message() : "Error");
                        return;
                    }
                    StructureInstance inst = res.instance();
                    localizationService.sendMessage(sender, "structure-spawned",
                            "{ID}", String.valueOf(inst.id()),
                            "{TYPE}", type.getDisplayName() + " [" + inst.variant() + ", " + inst.rotation() + "°]",
                            "{X}", String.valueOf(inst.x()),
                            "{Y}", String.valueOf(inst.y()),
                            "{Z}", String.valueOf(inst.z()),
                            "{CRATES}", String.valueOf(res.cratesConverted()));
                });
            }
            case "undo" -> {
                String idOrLast = args.length >= 3 ? args[2] : "last";
                StructureService.PasteResult res = svc.undoStructure(idOrLast);
                if (!res.success()) {
                    localizationService.sendMessage(sender, "structure-undo-failed", "{REASON}", res.message());
                } else {
                    StructureInstance inst = res.instance();
                    localizationService.sendMessage(sender, "structure-undone",
                            "{ID}", inst != null ? String.valueOf(inst.id()) : idOrLast,
                            "{TYPE}", inst != null ? inst.type() : "?");
                }
            }
            case "reload" -> {
                configService.loadConfig();
                svc.reload();
                int count = rcp.getWorldEditHook() != null ? rcp.getWorldEditHook().countInstalledSchematics() : 0;
                localizationService.sendMessage(sender, "structure-reloaded", "{COUNT}", String.valueOf(count));
            }
            case "list" -> {
                String filter = args.length >= 3 ? args[2].toLowerCase(Locale.ROOT) : "all";
                List<StructureInstance> instances = svc.getStructureInstances().stream()
                        .filter(i -> filter.equals("all")
                                || (filter.equals("small") && i.category() == StructureCategory.SMALL)
                                || (filter.equals("monument") && i.category() == StructureCategory.MONUMENT))
                        .toList();

                if (instances.isEmpty()) {
                    List<SqliteClanRepository.StructureRecord> legacy = svc.getGeneratedStructureRecords();
                    if (legacy.isEmpty()) {
                        localizationService.sendMessage(sender, "structure-list-empty");
                        return;
                    }
                    localizationService.sendComponent(sender, localizationService.parse(Theme.separator()));
                    localizationService.sendRawMessage(sender, "structure-list-header", "{COUNT}", String.valueOf(legacy.size()));
                    int limit = Math.min(legacy.size(), 25);
                    for (int i = 0; i < limit; i++) {
                        SqliteClanRepository.StructureRecord rec = legacy.get(i);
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
                    return;
                }

                localizationService.sendComponent(sender, localizationService.parse(Theme.separator()));
                localizationService.sendRawMessage(sender, "structure-list-header", "{COUNT}", String.valueOf(instances.size()));
                int limit = Math.min(instances.size(), 25);
                for (int i = 0; i < limit; i++) {
                    StructureInstance inst = instances.get(i);
                    String catTag = inst.category() == StructureCategory.MONUMENT ? "<blood>[MON]</blood>" : "<metal>[PEQ]</metal>";
                    Component row = localizationService.parse(
                            "<warn>#" + inst.id() + "</warn> " + catTag + " <rust>" + inst.type() + "</rust> "
                                    + "<metal>(" + inst.variant() + ", " + inst.rotation() + "° · "
                                    + inst.x() + ", " + inst.y() + ", " + inst.z() + ")</metal> "
                    ).append(localizationService.parse("<rad><bold>[TP]</bold></rad> ")
                            .clickEvent(ClickEvent.runCommand("/rustcraft structure tp " + inst.id())));
                    if (inst.undoFile() != null) {
                        row = row.append(localizationService.parse("<blood>[UNDO]</blood>")
                                .clickEvent(ClickEvent.runCommand("/rustcraft structure undo " + inst.id())));
                    }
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
                    long id = Long.parseLong(args[2]);
                    dest = svc.getStructureTeleportLocationById(id);
                    if (dest == null) {
                        dest = svc.getStructureTeleportLocation((int) id);
                    }
                    tpLabel = "#" + id;
                } catch (NumberFormatException e) {
                    StructureType wantedType = StructureType.parse(args[2]);
                    String wanted = wantedType != null ? wantedType.name() : args[2].toUpperCase(Locale.ROOT);
                    for (StructureInstance inst : svc.getStructureInstances()) {
                        if (inst.type().equalsIgnoreCase(wanted)) {
                            dest = svc.getStructureTeleportLocationById(inst.id());
                            tpLabel = wanted + " (#" + inst.id() + ")";
                            break;
                        }
                    }
                    if (dest == null) {
                        List<SqliteClanRepository.StructureRecord> all = svc.getGeneratedStructureRecords();
                        for (int i = 0; i < all.size(); i++) {
                            if (all.get(i).type().equalsIgnoreCase(wanted)) {
                                dest = svc.getStructureTeleportLocation(i + 1);
                                tpLabel = wanted + " (#" + (i + 1) + ")";
                                break;
                            }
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
            case "export" -> {
                if (args.length >= 7) {
                    // /rc structure export <type> <variant> <x> <y> <z> [overwrite]
                    StructureType type = StructureType.parse(args[2]);
                    if (type == null) {
                        localizationService.sendComponent(sender, localizationService.parse("<blood>Tipo inválido:</blood> " + args[2]));
                        return;
                    }
                    String variant = args[3];
                    int ox, oy, oz;
                    try {
                        ox = Integer.parseInt(args[4]);
                        oy = Integer.parseInt(args[5]);
                        oz = Integer.parseInt(args[6]);
                    } catch (NumberFormatException e) {
                        localizationService.sendComponent(sender, localizationService.parse("<blood>Coordenadas inválidas.</blood>"));
                        return;
                    }
                    World w = (sender instanceof Player p) ? p.getWorld() : Bukkit.getWorlds().get(0);
                    boolean overwrite = args.length >= 8 && args[7].equalsIgnoreCase("overwrite");
                    StructureService.PasteResult res = svc.exportStructureAt(w, type, variant, ox, oy, oz, overwrite);
                    if (res.success()) {
                        localizationService.sendComponent(sender, localizationService.parse(
                                "<rad>✔ Exportada " + type.getKey() + " [" + variant + "]</rad> <metal>(" + res.cratesConverted() + " marcadores de loot) → </metal><warn>" + res.message() + "</warn>"));
                    } else {
                        localizationService.sendComponent(sender, localizationService.parse("<blood>✘ Error al exportar:</blood> " + res.message()));
                    }
                    return;
                }
                if (args.length < 3) {
                    localizationService.sendComponent(sender, localizationService.parse(
                            "<warn>Uso:</warn> <metal>/rc structure export <id | tipo variante x y z> [overwrite]</metal>"));
                    return;
                }
                long exportId;
                try {
                    exportId = Long.parseLong(args[2]);
                } catch (NumberFormatException e) {
                    localizationService.sendComponent(sender, localizationService.parse("<blood>ID inválido:</blood> " + args[2]));
                    return;
                }
                boolean overwrite = args.length >= 4 && args[3].equalsIgnoreCase("overwrite");
                StructureService.PasteResult res = svc.exportStructure(exportId, overwrite);
                if (res.success()) {
                    localizationService.sendComponent(sender, localizationService.parse(
                            "<rad>✔ Exportada #" + exportId + "</rad> <metal>(" + res.cratesConverted() + " marcadores de loot) → </metal><warn>" + res.message() + "</warn>"));
                } else {
                    localizationService.sendComponent(sender, localizationService.parse("<blood>✘ Error al exportar:</blood> " + res.message()));
                }
            }
            case "findsite" -> {
                // /rc structure findsite <type> <targetX> <targetZ> [searchRadius]
                if (args.length < 5) {
                    localizationService.sendComponent(sender, localizationService.parse(
                            "<warn>Uso:</warn> <metal>/rc structure findsite <tipo> <targetX> <targetZ> [radio]</metal>"));
                    return;
                }
                StructureType type = StructureType.parse(args[2]);
                if (type == null) {
                    localizationService.sendComponent(sender, localizationService.parse("<blood>Tipo inválido:</blood> " + args[2]));
                    return;
                }
                int tx, tz, rad;
                try {
                    tx = Integer.parseInt(args[3]);
                    tz = Integer.parseInt(args[4]);
                    rad = args.length >= 6 ? Integer.parseInt(args[5]) : 220;
                } catch (NumberFormatException e) {
                    localizationService.sendComponent(sender, localizationService.parse("<blood>Parámetros numéricos inválidos.</blood>"));
                    return;
                }
                World w = (sender instanceof Player p) ? p.getWorld() : Bukkit.getWorlds().get(0);
                List<int[]> existing = new ArrayList<>();
                for (StructureInstance inst : svc.getStructureInstances()) {
                    if (inst.category() == StructureCategory.MONUMENT && inst.world().equalsIgnoreCase(w.getName())) {
                        existing.add(new int[]{inst.x(), inst.z()});
                    }
                }
                int borderRad = plugin.getConfig().getInt("structures.world-border-radius", 2500);
                var cand = com.rustcraft.service.RoadGenerator.findBestMonumentSite(
                        w, tx, tz, rad, type.getSizeX() / 2, type.getSizeZ() / 2,
                        0, 32, borderRad, existing, 600);
                if (cand == null) {
                    localizationService.sendComponent(sender, localizationService.parse(
                            "<blood>✘ No se encontró sitio seco/válido para " + type.getKey() + " cerca de (" + tx + ", " + tz + ").</blood>"));
                } else {
                    localizationService.sendComponent(sender, localizationService.parse(
                            "<rad>✔ SITIO " + type.getKey() + ":</rad> <warn>" + cand.x() + " " + cand.y() + " " + cand.z()
                                    + "</warn> <metal>| slope=" + cand.slope() + " | distSpawn=" + Math.round(cand.distFromSpawn())
                                    + " | biome=" + cand.biomeName() + "</metal>"));
                }
            }
            case "road" -> {
                // /rc structure road <x1> <z1> <x2> <z2>
                if (args.length < 6) {
                    localizationService.sendComponent(sender, localizationService.parse(
                            "<warn>Uso:</warn> <metal>/rc structure road <x1> <z1> <x2> <z2></metal>"));
                    return;
                }
                int x1, z1, x2, z2;
                try {
                    x1 = Integer.parseInt(args[2]);
                    z1 = Integer.parseInt(args[3]);
                    x2 = Integer.parseInt(args[4]);
                    z2 = Integer.parseInt(args[5]);
                } catch (NumberFormatException e) {
                    localizationService.sendComponent(sender, localizationService.parse("<blood>Coordenadas inválidas.</blood>"));
                    return;
                }
                World w = (sender instanceof Player p) ? p.getWorld() : Bukkit.getWorlds().get(0);
                localizationService.sendComponent(sender, localizationService.parse(
                        "<warn>⚙ Trazando carretera rota</warn> <metal>(" + x1 + "," + z1 + ") → (" + x2 + "," + z2 + ")...</metal>"));
                com.rustcraft.service.RoadGenerator.buildBrokenRoad(plugin, svc, w, x1, z1, x2, z2, placed ->
                        localizationService.sendComponent(sender, localizationService.parse(
                                "<rad>✔ Carretera rota completada</rad> <metal>(" + x1 + "," + z1 + " → " + x2 + "," + z2
                                        + ") · " + placed + " bloques.</metal>")));
            }
            case "blend" -> {
                // /rc structure blend <minX> <maxX> <minZ> <maxZ> <baseY> [radius] [city]
                if (args.length < 7) {
                    localizationService.sendComponent(sender, localizationService.parse(
                            "<warn>Uso:</warn> <metal>/rc structure blend <minX> <maxX> <minZ> <maxZ> <baseY> [radio] [city]</metal>"));
                    return;
                }
                try {
                    int bMinX = Integer.parseInt(args[2]);
                    int bMaxX = Integer.parseInt(args[3]);
                    int bMinZ = Integer.parseInt(args[4]);
                    int bMaxZ = Integer.parseInt(args[5]);
                    int bBaseY = Integer.parseInt(args[6]);
                    int bRad = args.length >= 8 && !args[7].equalsIgnoreCase("city") ? Integer.parseInt(args[7]) : 22;
                    boolean cityMode = (Math.abs(bMaxX - bMinX) >= 90 && Math.abs(bMaxZ - bMinZ) >= 90)
                            || Arrays.stream(args).anyMatch(a -> a.equalsIgnoreCase("city"));
                    World w = (sender instanceof Player p) ? p.getWorld() : Bukkit.getWorlds().get(0);
                    WorldEditHook.PasteBounds box = new WorldEditHook.PasteBounds(bMinX, bBaseY, bMinZ, bMaxX, bBaseY + 25, bMaxZ);
                    int changed = cityMode
                            ? com.rustcraft.service.TerrainValidator.blendCityPerimeter(w, box, bBaseY, bRad, svc)
                            : com.rustcraft.service.TerrainValidator.blendTerrainSkirt(w, box, bBaseY, bRad, svc);
                    localizationService.sendComponent(sender, localizationService.parse(
                            "<rad>✔ " + (cityMode ? "Fundido orgánico de ciudad aplicado" : "Talud orgánico aplicado")
                                    + "</rad> <metal>(radio " + bRad + " · " + changed + " bloques).</metal>"));
                } catch (NumberFormatException e) {
                    localizationService.sendComponent(sender, localizationService.parse("<blood>Parámetros numéricos inválidos.</blood>"));
                }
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
                return List.of("paste", "spawn", "undo", "list", "tp", "reload", "export", "findsite", "road", "blend").stream()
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
            if (sub.equals("structure") || sub.equals("struct")) {
                String act = args[1].toLowerCase(Locale.ROOT);
                if (act.equals("paste") || act.equals("spawn") || act.equals("tp")) {
                    return Arrays.stream(StructureType.values())
                            .map(StructureType::getKey)
                            .filter(s -> s.startsWith(args[2].toLowerCase(Locale.ROOT)))
                            .toList();
                }
                if (act.equals("list")) {
                    return List.of("all", "small", "monument").stream()
                            .filter(s -> s.startsWith(args[2].toLowerCase(Locale.ROOT)))
                            .toList();
                }
                if (act.equals("undo")) {
                    return List.of("last");
                }
            }
        }
        if (args.length == 4 && (sub.equals("structure") || sub.equals("struct"))
                && (args[1].equalsIgnoreCase("paste") || args[1].equalsIgnoreCase("spawn"))
                && plugin instanceof RustCraftPlugin rcp && rcp.getWorldEditHook() != null) {
            StructureType t = StructureType.parse(args[2]);
            List<String> opts = new ArrayList<>();
            opts.add("random");
            if (t != null) {
                for (WorldEditHook.SchematicEntry e : rcp.getWorldEditHook().getVariants(t)) {
                    opts.add(e.variant());
                }
            }
            return opts.stream().filter(s -> s.startsWith(args[3].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 5 && (sub.equals("structure") || sub.equals("struct"))
                && (args[1].equalsIgnoreCase("paste") || args[1].equalsIgnoreCase("spawn"))) {
            return List.of("random", "0", "90", "180", "270").stream()
                    .filter(s -> s.startsWith(args[4].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        return Collections.emptyList();
    }
}
