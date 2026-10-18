package com.rustcraft.service;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;

public class LocalizationService {
    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final Map<String, String> messages = new HashMap<>();

    public LocalizationService(JavaPlugin plugin, ConfigService configService) {
        this.plugin = plugin;
        this.configService = configService;
        loadMessages();
    }

    public void loadMessages() {
        messages.clear();
        File langFile = new File(plugin.getDataFolder(), "languages.yml");
        if (!langFile.exists()) {
            plugin.saveResource("languages.yml", false);
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(langFile);

        // Fallback to embedded resource
        InputStream defaultStream = plugin.getResource("languages.yml");
        if (defaultStream != null) {
            YamlConfiguration defaultConfig = YamlConfiguration.loadConfiguration(new InputStreamReader(defaultStream, StandardCharsets.UTF_8));
            config.setDefaults(defaultConfig);
        }

        String lang = configService.getLanguage().toLowerCase();
        if (!config.contains(lang)) {
            lang = "es";
        }

        if (config.isConfigurationSection(lang)) {
            for (String key : config.getConfigurationSection(lang).getKeys(true)) {
                if (config.isString(lang + "." + key)) {
                    messages.put(key, config.getString(lang + "." + key));
                }
            }
        }
    }

    public String getRaw(String key) {
        return messages.getOrDefault(key, "&c[Missing string: " + key + "]");
    }

    public String getFormatted(String key, String... placeholders) {
        String msg = getRaw(key);
        for (int i = 0; i < placeholders.length; i += 2) {
            if (i + 1 < placeholders.length) {
                msg = msg.replace(placeholders[i], placeholders[i + 1]);
            }
        }
        return ChatColor.translateAlternateColorCodes('&', msg);
    }

    public Component getComponent(String key, String... placeholders) {
        String formatted = getFormatted(key, placeholders);
        return LegacyComponentSerializer.legacyAmpersand().deserialize(formatted);
    }

    public void sendMessage(CommandSender sender, String key, String... placeholders) {
        String prefix = getFormatted("prefix");
        String message = getFormatted(key, placeholders);
        sender.sendMessage(prefix + message);
    }

    public void sendRawMessage(CommandSender sender, String key, String... placeholders) {
        sender.sendMessage(getFormatted(key, placeholders));
    }
}
