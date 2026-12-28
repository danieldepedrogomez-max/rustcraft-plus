package com.rustcraft.service;

import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Adventure MiniMessage-native localization service with semantic Rust palette tags
 * and backward compatibility for legacy '&' color codes in custom languages.yml files.
 */
public class LocalizationService {
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final Pattern LEGACY_CODE_PATTERN = Pattern.compile("&[0-9a-fk-orA-FK-OR]");
    private static final Pattern BRACE_PLACEHOLDER = Pattern.compile("\\{([A-Za-z0-9_]+)}");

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

        YamlConfiguration defaultConfig = null;
        try (InputStream defaultStream = plugin.getResource("languages.yml")) {
            if (defaultStream != null) {
                try (InputStreamReader reader = new InputStreamReader(defaultStream, StandardCharsets.UTF_8)) {
                    defaultConfig = YamlConfiguration.loadConfiguration(reader);
                    config.setDefaults(defaultConfig);
                }
            }
        } catch (java.io.IOException ignored) {}

        String lang = configService.getLanguage().toLowerCase(Locale.ROOT);
        if (!config.contains(lang) && (defaultConfig == null || !defaultConfig.contains(lang))) {
            lang = "es";
        }

        // First load defaults for this language so newly added keys in v1.1.0 are always available
        if (defaultConfig != null && defaultConfig.isConfigurationSection(lang)) {
            ConfigurationSection defSec = defaultConfig.getConfigurationSection(lang);
            if (defSec != null) {
                for (String key : defSec.getKeys(true)) {
                    if (defSec.isString(key)) {
                        messages.put(key, defSec.getString(key));
                    }
                }
            }
        }

        // Overlay user-customized keys from disk
        if (config.isConfigurationSection(lang)) {
            ConfigurationSection userSec = config.getConfigurationSection(lang);
            if (userSec != null) {
                for (String key : userSec.getKeys(true)) {
                    if (userSec.isString(key)) {
                        messages.put(key, userSec.getString(key));
                    }
                }
            }
        }
    }

    public String getRaw(String key) {
        return messages.getOrDefault(key, "<blood>[Missing string: " + key + "]</blood>");
    }

    public String getLanguage() {
        return configService != null ? configService.getLanguage() : "es";
    }

    public String formatMoney(double amount) {
        return Theme.formatMoney(amount, getLanguage());
    }

    public String formatMoney(BigDecimal amount) {
        return Theme.formatMoney(amount, getLanguage());
    }

    /**
     * Parses an arbitrary MiniMessage (or legacy '&') string with palette tags and extra resolvers.
     */
    public Component parse(String template, TagResolver... extraResolvers) {
        if (template == null || template.isEmpty()) {
            return Component.empty();
        }
        if (containsLegacyCodes(template)) {
            return LegacyComponentSerializer.legacyAmpersand().deserialize(template);
        }
        TagResolver.Builder builder = TagResolver.builder().resolver(Theme.paletteResolver());
        if (extraResolvers != null) {
            for (TagResolver r : extraResolvers) {
                if (r != null) builder.resolver(r);
            }
        }
        return MINI_MESSAGE.deserialize(template, builder.build());
    }

    /**
     * Renders a localized message key into a safe Adventure Component.
     * Supports both "{KEY}" and "<key>" placeholders; values are injected via
     * Placeholder.unparsed so player-supplied strings (clan names, player names)
     * cannot inject MiniMessage tags.
     */
    public Component getComponent(String key, String... placeholders) {
        String raw = getRaw(key);

        if (containsLegacyCodes(raw)) {
            String replaced = raw;
            for (int i = 0; i + 1 < placeholders.length; i += 2) {
                String k = placeholders[i];
                String v = placeholders[i + 1] != null ? placeholders[i + 1] : "";
                replaced = replaced.replace(k, v);
            }
            return LegacyComponentSerializer.legacyAmpersand().deserialize(replaced);
        }

        TagResolver.Builder resolverBuilder = TagResolver.builder()
                .resolver(Theme.paletteResolver());

        // Normalize "{KEY}" occurrences in template to "<key>" MiniMessage placeholder tags
        String normalized = normalizeBraces(raw);

        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            String rawKey = placeholders[i];
            String val = placeholders[i + 1] != null ? placeholders[i + 1] : "";
            String tagName = cleanTagName(rawKey);
            if (!tagName.isEmpty()) {
                resolverBuilder.resolver(Placeholder.unparsed(tagName, val));
            }
        }

        return MINI_MESSAGE.deserialize(normalized, resolverBuilder.build());
    }

    /**
     * Renders a localized message key with explicit Adventure TagResolvers (e.g. parsed components or click events).
     */
    public Component getComponent(String key, TagResolver first, TagResolver... rest) {
        String raw = getRaw(key);
        if (containsLegacyCodes(raw)) {
            return LegacyComponentSerializer.legacyAmpersand().deserialize(raw);
        }
        TagResolver.Builder builder = TagResolver.builder().resolver(Theme.paletteResolver());
        if (first != null) builder.resolver(first);
        if (rest != null) {
            for (TagResolver r : rest) {
                if (r != null) builder.resolver(r);
            }
        }
        return MINI_MESSAGE.deserialize(normalizeBraces(raw), builder.build());
    }

    public Component getPrefix() {
        return getComponent("prefix");
    }

    public void sendMessage(CommandSender sender, String key, String... placeholders) {
        if (sender == null) return;
        sender.sendMessage(getPrefix().append(getComponent(key, placeholders)));
    }

    public void sendMessage(CommandSender sender, String key, TagResolver first, TagResolver... rest) {
        if (sender == null) return;
        sender.sendMessage(getPrefix().append(getComponent(key, first, rest)));
    }

    public void sendRawMessage(CommandSender sender, String key, String... placeholders) {
        if (sender == null) return;
        sender.sendMessage(getComponent(key, placeholders));
    }

    public void sendPrefixed(CommandSender sender, Component content) {
        if (sender == null || content == null) return;
        sender.sendMessage(getPrefix().append(content));
    }

    public void sendComponent(CommandSender sender, Component content) {
        if (sender == null || content == null) return;
        sender.sendMessage(content);
    }

    public static boolean containsLegacyCodes(String text) {
        return text != null && LEGACY_CODE_PATTERN.matcher(text).find();
    }

    private static String normalizeBraces(String template) {
        Matcher m = BRACE_PLACEHOLDER.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String inner = m.group(1).toLowerCase(Locale.ROOT);
            m.appendReplacement(sb, "<" + inner + ">");
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String cleanTagName(String rawKey) {
        if (rawKey == null) return "";
        String trimmed = rawKey.trim();
        if (trimmed.startsWith("{") && trimmed.endsWith("}") && trimmed.length() > 2) {
            trimmed = trimmed.substring(1, trimmed.length() - 1);
        } else if (trimmed.startsWith("<") && trimmed.endsWith(">") && trimmed.length() > 2) {
            trimmed = trimmed.substring(1, trimmed.length() - 1);
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }
}
