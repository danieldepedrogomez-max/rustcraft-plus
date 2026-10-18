package com.rustcraft.command;

import com.rustcraft.RustCraftPlugin;
import com.rustcraft.domain.model.Clan;
import com.rustcraft.service.ConfigService;
import com.rustcraft.service.LocalizationService;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class RustCraftCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SPECIAL_ITEMS = List.of("c4", "key", "banner", "berserk", "core");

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
            if (args[0].equalsIgnoreCase("reload")) {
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
                    if (rcp.getDynmapHook() != null) {
                        rcp.getDynmapHook().refreshAll();
                    }
                }
                localizationService.sendMessage(sender, "config-reloaded");
                return true;
            }

            if (args[0].equalsIgnoreCase("give")) {
                if (args.length < 3) {
                    sender.sendMessage(ChatColor.RED + "Uso: /rustcraft give <jugador> <c4|key|banner|berserk|core>");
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
                        sender.sendMessage(ChatColor.RED + "Objeto especial desconocido. Opciones: c4, key, banner, berserk, core");
                        return true;
                    }
                    target.getInventory().addItem(specialItem);
                    localizationService.sendMessage(sender, "special-item-given",
                            "{ITEM}", args[2].toUpperCase(),
                            "{PLAYER}", target.getName());
                }
                return true;
            }
        }

        sender.sendMessage(ChatColor.GOLD + "=== RustCraft+ v" + plugin.getPluginMeta().getVersion() + " ===");
        sender.sendMessage(ChatColor.YELLOW + "/rustcraft reload " + ChatColor.GRAY + "- Recarga config.yml, languages.yml y servicios de forma segura.");
        sender.sendMessage(ChatColor.YELLOW + "/rustcraft give <jugador> <item> " + ChatColor.GRAY + "- Entrega un objeto especial (c4, key, banner, berserk, core).");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("rustcraft.admin")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return Arrays.asList("reload", "give").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                    .toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            return SPECIAL_ITEMS.stream()
                    .filter(s -> s.startsWith(args[2].toLowerCase()))
                    .toList();
        }
        return Collections.emptyList();
    }
}
