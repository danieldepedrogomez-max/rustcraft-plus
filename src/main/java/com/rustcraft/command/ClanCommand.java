package com.rustcraft.command;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.listener.ClanChatListener;
import com.rustcraft.service.ClanService;
import com.rustcraft.service.ConfigService;
import com.rustcraft.service.LocalizationService;
import com.rustcraft.service.EconomyService;
import com.rustcraft.service.ResupplyService;
import com.rustcraft.service.WarService;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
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
    private final ClanService clanService;
    private final ConfigService configService;
    private final LocalizationService localizationService;
    private final ClanChatListener clanChatListener;
    private final ResupplyService resupplyService;
    private final WarService warService;
    private final EconomyService economyService;

    public ClanCommand(ClanService clanService, ConfigService configService, LocalizationService localizationService, ClanChatListener clanChatListener, ResupplyService resupplyService, WarService warService, EconomyService economyService) {
        this.clanService = clanService;
        this.configService = configService;
        this.localizationService = localizationService;
        this.clanChatListener = clanChatListener;
        this.resupplyService = resupplyService;
        this.warService = warService;
        this.economyService = economyService;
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
            sendHelp(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        String subPerm = "rustcraft.clan." + (sub.equals("c") ? "chat" : sub);
        if (player.isPermissionSet(subPerm) && !player.hasPermission(subPerm)) {
            localizationService.sendMessage(player, "no-permission");
            return true;
        }

        switch (sub) {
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
            default -> sendHelp(player);
        }
        return true;
    }

    private void handleCreate(Player player, String[] args) {
        if (!player.hasPermission("rustcraft.clan.create")) {
            localizationService.sendMessage(player, "no-permission");
            return;
        }
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Uso: /clan create <nombre> [etiqueta]");
            return;
        }

        Block targetBlock = player.getTargetBlockExact(5);
        if (targetBlock == null || (targetBlock.getType() != Material.CHEST && targetBlock.getType() != Material.TRAPPED_CHEST && targetBlock.getType() != Material.BARREL)) {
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
            player.sendMessage(ChatColor.RED + "Uso: /clan invite <jugador>");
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
            player.sendMessage(ChatColor.RED + "Uso: /clan kick <jugador>");
            return;
        }
        clanService.kickMember(player, args[1]);
    }

    private void handleLead(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Uso: /clan lead <jugador>");
            return;
        }
        clanService.transferLeadership(player, args[1]);
    }

    private void handleMoveChest(Player player) {
        Block targetBlock = player.getTargetBlockExact(5);
        if (targetBlock == null || (targetBlock.getType() != Material.CHEST && targetBlock.getType() != Material.TRAPPED_CHEST && targetBlock.getType() != Material.BARREL)) {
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

        player.sendMessage(ChatColor.GOLD + "=== Miembros de " + clan.getName() + " [" + clan.getTag() + "] ===");
        clan.getLeader().ifPresent(leader ->
                player.sendMessage(ChatColor.RED + "[Líder] " + ChatColor.WHITE + leader.getName() + (isOnline(leader) ? ChatColor.GREEN + " (Online)" : ChatColor.GRAY + " (Offline)"))
        );
        for (ClanMember officer : clan.getOfficers()) {
            player.sendMessage(ChatColor.GOLD + "[Oficial] " + ChatColor.WHITE + officer.getName() + (isOnline(officer) ? ChatColor.GREEN + " (Online)" : ChatColor.GRAY + " (Offline)"));
        }
        for (ClanMember member : clan.getRegularMembers()) {
            player.sendMessage(ChatColor.GRAY + "[Miembro] " + ChatColor.WHITE + member.getName() + (isOnline(member) ? ChatColor.GREEN + " (Online)" : ChatColor.GRAY + " (Offline)"));
        }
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
        player.sendMessage(ChatColor.GOLD + "========== [ " + clan.getName() + " (" + clan.getTag() + ") ] ==========");
        player.sendMessage(ChatColor.YELLOW + "Nivel: " + ChatColor.WHITE + clan.getLevel());
        player.sendMessage(ChatColor.YELLOW + "Líder: " + ChatColor.WHITE + clan.getLeader().map(ClanMember::getName).orElse("Ninguno"));
        player.sendMessage(ChatColor.YELLOW + "Miembros: " + ChatColor.WHITE + clan.getMemberCount() + "/" + configService.getMaxMembers());
        player.sendMessage(ChatColor.YELLOW + "Kills: " + ChatColor.WHITE + clan.getKills() + " | Victorias: " + clan.getWarWins() + " | Derrotas: " + clan.getWarLosses());
        player.sendMessage(ChatColor.YELLOW + "Tesorería: " + ChatColor.GREEN + "$" + String.format("%.2f", clan.getBalance())
                + ChatColor.YELLOW + " | Valor Territorio: " + ChatColor.GOLD + "$" + String.format("%.2f", clan.getCachedTerritoryValue()));
        player.sendMessage(ChatColor.YELLOW + "Fundado: " + ChatColor.GRAY + sdf.format(new Date(clan.getCreatedAt())));

        Territory t = clan.getTerritory();
        if (t != null) {
            player.sendMessage(ChatColor.YELLOW + "Radio de Protección: " + ChatColor.WHITE + t.getRadius() + " bloques");
            if (clan.isMember(player.getUniqueId())) {
                player.sendMessage(ChatColor.YELLOW + "Cofre de Clan: " + ChatColor.WHITE + t.getWorld() + " (" + t.getCenterX() + ", " + t.getCenterY() + ", " + t.getCenterZ() + ")");
            }
        }
        if (clan.isDragonEggProtected()) {
            player.sendMessage(ChatColor.LIGHT_PURPLE + "★ Protección Indefinida por Huevo de Dragón Activa ★");
        }
    }

    private void handleChat(Player player, String[] args) {
        Clan clan = clanService.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(player, "clan-not-in-clan");
            return;
        }

        if (args.length == 1) {
            // Toggle
            boolean active = clanService.toggleClanChat(player.getUniqueId());
            if (active) {
                localizationService.sendMessage(player, "chat-mode-clan");
            } else {
                localizationService.sendMessage(player, "chat-mode-global");
            }
        } else {
            // One-shot message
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

        player.sendMessage(ChatColor.GOLD + "=== Suministros de Mantenimiento: " + clan.getName() + " ===");
        if (report.isDragonEggProtected()) {
            player.sendMessage(ChatColor.LIGHT_PURPLE + "Estado: " + ChatColor.WHITE + "Protección Indefinida activa (Huevo de Dragón).");
        } else if (report.isProtected()) {
            player.sendMessage(ChatColor.GREEN + "Estado: " + ChatColor.WHITE + "Protegido (Mantenimiento pagado por: " + report.remainingTimeString() + ")");
        } else {
            player.sendMessage(ChatColor.RED + "Estado: " + ChatColor.DARK_RED + "¡VENCIDO! Territorio vulnerable a saqueo.");
        }

        player.sendMessage(ChatColor.YELLOW + "Recursos para el próximo ciclo (depositar en el Cofre de Clan):");
        for (Map.Entry<String, Integer> entry : report.requiredItems().entrySet()) {
            String matName = entry.getKey();
            int required = entry.getValue();
            int available = report.currentItems().getOrDefault(matName, 0);
            int missing = report.missingItems().getOrDefault(matName, 0);

            if (missing <= 0) {
                player.sendMessage(ChatColor.GREEN + "  ✔ " + matName + ": " + available + "/" + required + " (Completado)");
            } else {
                player.sendMessage(ChatColor.RED + "  ✖ " + matName + ": " + available + "/" + required + " (Faltan " + missing + ")");
            }
        }
    }

    private void handleWar(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Uso: /clan war <clan>");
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
            player.sendMessage(ChatColor.RED + "Uso: /clan deposit <cantidad>");
            return;
        }
        try {
            double amount = Double.parseDouble(args[1]);
            economyService.depositToClan(player, amount);
        } catch (NumberFormatException e) {
            player.sendMessage(ChatColor.RED + "Cantidad numérica inválida.");
        }
    }

    private void handleWithdraw(Player player, String[] args) {
        if (!player.hasPermission("rustcraft.clan.withdraw")) {
            localizationService.sendMessage(player, "no-permission");
            return;
        }
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Uso: /clan withdraw <cantidad>");
            return;
        }
        try {
            double amount = Double.parseDouble(args[1]);
            economyService.withdrawFromClan(player, amount);
        } catch (NumberFormatException e) {
            player.sendMessage(ChatColor.RED + "Cantidad numérica inválida.");
        }
    }

    private void handleBounty(Player player, String[] args) {
        if (!player.hasPermission("rustcraft.clan.bounty")) {
            localizationService.sendMessage(player, "no-permission");
            return;
        }
        if (args.length < 3) {
            player.sendMessage(ChatColor.RED + "Uso: /clan bounty <jugador> <cantidad>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            player.sendMessage(ChatColor.RED + "Jugador no encontrado o desconectado.");
            return;
        }
        try {
            double amount = Double.parseDouble(args[2]);
            economyService.addBounty(player, target, amount);
        } catch (NumberFormatException e) {
            player.sendMessage(ChatColor.RED + "Cantidad numérica inválida.");
        }
    }

    private void sendHelp(Player player) {
        player.sendMessage(ChatColor.GOLD + "=== Comandos de RustCraft+ (/clan) ===");
        player.sendMessage(ChatColor.YELLOW + "/clan create <nombre> [tag] " + ChatColor.GRAY + "- Crea tu clan mirando a un cofre.");
        player.sendMessage(ChatColor.YELLOW + "/clan invite <jugador> " + ChatColor.GRAY + "- Invita a un jugador a tu clan.");
        player.sendMessage(ChatColor.YELLOW + "/clan accept [clan] " + ChatColor.GRAY + "- Acepta una invitación.");
        player.sendMessage(ChatColor.YELLOW + "/clan deny [clan] " + ChatColor.GRAY + "- Rechaza una invitación.");
        player.sendMessage(ChatColor.YELLOW + "/clan leave " + ChatColor.GRAY + "- Abandona tu clan.");
        player.sendMessage(ChatColor.YELLOW + "/clan kick <jugador> " + ChatColor.GRAY + "- Expulsa a un miembro.");
        player.sendMessage(ChatColor.YELLOW + "/clan lead <jugador> " + ChatColor.GRAY + "- Transfiere el liderazgo.");
        player.sendMessage(ChatColor.YELLOW + "/clan movechest " + ChatColor.GRAY + "- Reubica el cofre del clan al cofre mirado.");
        player.sendMessage(ChatColor.YELLOW + "/clan tp " + ChatColor.GRAY + "- Teletranspórtate al cofre del clan.");
        player.sendMessage(ChatColor.YELLOW + "/clan members " + ChatColor.GRAY + "- Lista miembros del clan.");
        player.sendMessage(ChatColor.YELLOW + "/clan info [clan] " + ChatColor.GRAY + "- Información detallada de un clan.");
        player.sendMessage(ChatColor.YELLOW + "/clan needs " + ChatColor.GRAY + "- Muestra suministros de mantenimiento requeridos.");
        player.sendMessage(ChatColor.YELLOW + "/clan war <clan> " + ChatColor.GRAY + "- Declara la guerra a otro clan (solo líder).");
        player.sendMessage(ChatColor.YELLOW + "/clan deposit <cantidad> " + ChatColor.GRAY + "- Deposita dinero en la tesorería.");
        player.sendMessage(ChatColor.YELLOW + "/clan withdraw <cantidad> " + ChatColor.GRAY + "- Retira dinero de la tesorería (Oficial+).");
        player.sendMessage(ChatColor.YELLOW + "/clan bounty <jugador> <cantidad> " + ChatColor.GRAY + "- Fija una recompensa por la cabeza de alguien.");
        player.sendMessage(ChatColor.YELLOW + "/clan chat [mensaje] " + ChatColor.GRAY + "- Alterna o envía chat privado de clan.");
        player.sendMessage(ChatColor.YELLOW + "/clan disband " + ChatColor.GRAY + "- Disuelve tu clan (solo líder).");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) return Collections.emptyList();

        if (args.length == 1) {
            List<String> subcommands = Arrays.asList("create", "invite", "accept", "deny", "leave", "kick", "lead", "movechest", "tp", "members", "info", "needs", "war", "deposit", "withdraw", "bounty", "chat", "disband");
            return subcommands.stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }

        if (args.length == 2) {
            String sub = args[0].toLowerCase();
            Clan clan = clanService.getClanByPlayer(player.getUniqueId());

            if (sub.equals("kick") || sub.equals("lead")) {
                if (clan != null) {
                    return clan.getMembers().values().stream()
                            .map(ClanMember::getName)
                            .filter(n -> !n.equalsIgnoreCase(player.getName()))
                            .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                            .toList();
                }
            } else if (sub.equals("invite") || sub.equals("bounty")) {
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(n -> !n.equalsIgnoreCase(player.getName()))
                        .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                        .toList();
            } else if (sub.equals("info") || sub.equals("war")) {
                return clanService.getAllClans().stream()
                        .filter(c -> clan == null || !c.getId().equals(clan.getId()))
                        .map(Clan::getName)
                        .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                        .toList();
            }
        }
        return Collections.emptyList();
    }
}
