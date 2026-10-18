package com.rustcraft.command;

import com.rustcraft.service.ConfigService;
import com.rustcraft.service.LocalizationService;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collections;
import java.util.List;

public class RustCraftCommand implements CommandExecutor, TabCompleter {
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

        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            configService.loadConfig();
            localizationService.loadMessages();
            if (plugin instanceof com.rustcraft.RustCraftPlugin rcp && rcp.getDynmapHook() != null) {
                rcp.getDynmapHook().refreshAll();
            }
            localizationService.sendMessage(sender, "config-reloaded");
            return true;
        }

        sender.sendMessage(ChatColor.GOLD + "=== RustCraft+ v" + plugin.getPluginMeta().getVersion() + " ===");
        sender.sendMessage(ChatColor.YELLOW + "/rustcraft reload " + ChatColor.GRAY + "- Recarga config.yml y languages.yml de forma segura.");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("rustcraft.admin")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            if ("reload".startsWith(args[0].toLowerCase())) {
                return List.of("reload");
            }
        }
        return Collections.emptyList();
    }
}
