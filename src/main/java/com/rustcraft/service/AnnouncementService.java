package com.rustcraft.service;

import com.rustcraft.ui.ChatCentering;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.ServerLinks;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.net.URI;
import java.util.*;

/**
 * Configurable chat announcements, pixel-centered welcome banner, and live event broadcasts
 * backed by plugins/RustCraftPlus/announcements.yml (hot-reloadable via /rc reload).
 */
public class AnnouncementService implements Listener {
    private final JavaPlugin plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final Random random = new Random();

    private File file;
    private YamlConfiguration yaml;

    private boolean enabled = true;
    private int intervalSeconds = 240;
    private int minPlayers = 1;
    private boolean randomOrder = false;
    private Sound periodicSound = Sound.BLOCK_NOTE_BLOCK_CHIME;
    private float soundVolume = 0.30f;
    private float soundPitch = 1.25f;

    private boolean welcomeEnabled = true;
    private long welcomeDelayTicks = 25L;
    private List<String> welcomeLines = List.of();

    private final LinkedHashMap<String, AnnouncementEntry> periodicEntries = new LinkedHashMap<>();
    private final List<AnnouncementEntry> activeRotation = new ArrayList<>();
    private final List<ServerLinks.ServerLink> registeredServerLinks = new ArrayList<>();
    private int rotationIndex = 0;
    private String lastRandomId = null;

    private BukkitTask task;

    public record AnnouncementEntry(String id, boolean enabled, List<String> lines) {}

    public AnnouncementService(JavaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        stop();
        if (plugin == null) return;

        this.file = new File(plugin.getDataFolder(), "announcements.yml");
        if (!file.exists()) {
            plugin.saveResource("announcements.yml", false);
        }
        this.yaml = YamlConfiguration.loadConfiguration(file);

        this.enabled = yaml.getBoolean("enabled", true);
        this.intervalSeconds = Math.max(30, yaml.getInt("interval-seconds", 240));
        this.minPlayers = Math.max(0, yaml.getInt("min-players", 1));
        this.randomOrder = yaml.getBoolean("random-order", false);
        this.periodicSound = parseSound(yaml.getString("sound", "BLOCK_NOTE_BLOCK_CHIME"));
        this.soundVolume = (float) yaml.getDouble("sound-volume", 0.30);
        this.soundPitch = (float) yaml.getDouble("sound-pitch", 1.25);

        this.welcomeEnabled = yaml.getBoolean("welcome.enabled", true);
        this.welcomeDelayTicks = Math.max(1L, yaml.getLong("welcome.delay-ticks", 25L));
        this.welcomeLines = yaml.getStringList("welcome.lines");

        periodicEntries.clear();
        activeRotation.clear();
        ConfigurationSection sec = yaml.getConfigurationSection("periodic");
        if (sec != null) {
            for (String id : sec.getKeys(false)) {
                boolean entryEnabled = sec.getBoolean(id + ".enabled", true);
                List<String> lines = sec.getStringList(id + ".lines");
                if (lines.isEmpty()) continue;
                AnnouncementEntry entry = new AnnouncementEntry(id, entryEnabled, List.copyOf(lines));
                periodicEntries.put(id.toLowerCase(Locale.ROOT), entry);
                if (entryEnabled) {
                    activeRotation.add(entry);
                }
            }
        }
        rotationIndex = 0;
        lastRandomId = null;
        reloadServerLinks();
        start();
    }

    private void reloadServerLinks() {
        if (plugin == null) return;
        ServerLinks serverLinks = Bukkit.getServer().getServerLinks();
        for (ServerLinks.ServerLink old : registeredServerLinks) {
            serverLinks.removeLink(old);
        }
        registeredServerLinks.clear();

        if (yaml != null && yaml.getBoolean("server-links.enabled", true)) {
            ConfigurationSection linksSec = yaml.getConfigurationSection("server-links.links");
            if (linksSec != null) {
                for (String key : linksSec.getKeys(false)) {
                    if (!linksSec.getBoolean(key + ".enabled", true)) continue;
                    String rawLabel = linksSec.getString(key + ".label", "");
                    String rawUrl = linksSec.getString(key + ".url", "").trim();
                    if (rawLabel.isBlank() || rawUrl.isBlank()) continue;
                    try {
                        URI uri = URI.create(rawUrl);
                        if (!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme())) {
                            plugin.getLogger().warning("[ServerLinks] Ignored non-http(s) URL for '" + key + "': " + rawUrl);
                            continue;
                        }
                        ServerLinks.ServerLink added = serverLinks.addLink(miniMessage.deserialize(rawLabel), uri);
                        registeredServerLinks.add(added);
                    } catch (IllegalArgumentException ex) {
                        plugin.getLogger().warning("[ServerLinks] Invalid URL for '" + key + "': " + rawUrl);
                    }
                }
            }
        }

        // Push updated links immediately to all currently online players
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendLinks(serverLinks);
        }
    }

    public void start() {
        stop();
        if (plugin == null || !enabled || activeRotation.isEmpty()) return;
        long periodTicks = intervalSeconds * 20L;
        this.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (Bukkit.getOnlinePlayers().size() < minPlayers) return;
            broadcastNext();
        }, periodTicks, periodTicks);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public void cleanupServerLinks() {
        if (plugin == null || registeredServerLinks.isEmpty()) return;
        ServerLinks serverLinks = Bukkit.getServer().getServerLinks();
        for (ServerLinks.ServerLink old : registeredServerLinks) {
            serverLinks.removeLink(old);
        }
        registeredServerLinks.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!enabled || !welcomeEnabled || welcomeLines.isEmpty() || plugin == null) return;
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            Map<String, String> placeholders = Map.of(
                    "{PLAYER}", player.getName(),
                    "{ONLINE}", String.valueOf(Bukkit.getOnlinePlayers().size()),
                    "{MAX_PLAYERS}", String.valueOf(Bukkit.getMaxPlayers())
            );
            sendLines(player, welcomeLines, placeholders, null, 0f, 1f);
        }, welcomeDelayTicks);
    }

    public List<String> getAnnouncementIds() {
        return List.copyOf(periodicEntries.keySet());
    }

    public int getActiveCount() {
        return activeRotation.size();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean broadcastNext() {
        if (activeRotation.isEmpty()) return false;
        AnnouncementEntry next;
        if (randomOrder && activeRotation.size() > 1) {
            List<AnnouncementEntry> candidates = activeRotation.stream()
                    .filter(e -> !e.id().equals(lastRandomId))
                    .toList();
            next = candidates.get(random.nextInt(candidates.size()));
            lastRandomId = next.id();
        } else {
            next = activeRotation.get(rotationIndex % activeRotation.size());
            rotationIndex = (rotationIndex + 1) % activeRotation.size();
        }
        broadcastLines(next.lines(), Map.of(), periodicSound, soundVolume, soundPitch);
        return true;
    }

    public boolean broadcastById(String id) {
        if (id == null) return false;
        if (id.equalsIgnoreCase("welcome") && !welcomeLines.isEmpty()) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                sendLines(p, welcomeLines, Map.of(
                        "{PLAYER}", p.getName(),
                        "{ONLINE}", String.valueOf(Bukkit.getOnlinePlayers().size()),
                        "{MAX_PLAYERS}", String.valueOf(Bukkit.getMaxPlayers())
                ), null, 0f, 1f);
            }
            return true;
        }
        AnnouncementEntry entry = periodicEntries.get(id.toLowerCase(Locale.ROOT));
        if (entry == null) return false;
        broadcastLines(entry.lines(), Map.of(), periodicSound, soundVolume, soundPitch);
        return true;
    }

    public boolean previewById(CommandSender sender, String id) {
        if (sender == null || id == null) return false;
        if (id.equalsIgnoreCase("welcome") && !welcomeLines.isEmpty()) {
            String name = sender instanceof Player p ? p.getName() : "Jugador";
            sendLines(sender, welcomeLines, Map.of(
                    "{PLAYER}", name,
                    "{ONLINE}", String.valueOf(Bukkit.getOnlinePlayers().size()),
                    "{MAX_PLAYERS}", String.valueOf(Bukkit.getMaxPlayers())
            ), null, 0f, 1f);
            return true;
        }
        AnnouncementEntry entry = periodicEntries.get(id.toLowerCase(Locale.ROOT));
        if (entry == null) return false;
        sendLines(sender, entry.lines(), Map.of(), periodicSound, soundVolume, soundPitch);
        return true;
    }

    public void broadcastStorePurchase(String playerName, String product) {
        List<String> lines = yaml != null ? yaml.getStringList("events.store-purchase.lines") : List.of();
        if (lines.isEmpty()) {
            lines = List.of(
                    "",
                    "<#FACC15><bold>TIENDA</bold></#FACC15> <#64748B>▸</#64748B> <#FFFFFF>El jugador <#FDE047>{PLAYER}</#FDE047> acaba de <#FACC15><bold>COMPRAR</bold></#FACC15> en la tienda <#64748B>|</#64748B> <#FDE047>{PRODUCT}</#FDE047> <#64748B>|</#64748B> <#22C55E><bold>¡GRACIAS POR APOYARNOS!</bold></#22C55E></#FFFFFF>",
                    ""
            );
        }
        Sound snd = yaml != null ? parseSound(yaml.getString("events.store-purchase.sound", "ENTITY_PLAYER_LEVELUP")) : Sound.ENTITY_PLAYER_LEVELUP;
        float vol = yaml != null ? (float) yaml.getDouble("events.store-purchase.sound-volume", 0.55) : 0.55f;
        float pitch = yaml != null ? (float) yaml.getDouble("events.store-purchase.sound-pitch", 1.15) : 1.15f;
        broadcastLines(lines, Map.of("{PLAYER}", playerName, "{PRODUCT}", product), snd, vol, pitch);
    }

    public void broadcastCustomEvent(String title, String message) {
        List<String> lines = yaml != null ? yaml.getStringList("events.custom-event.lines") : List.of();
        if (lines.isEmpty()) {
            lines = List.of(
                    "",
                    "[center]<#E85D04><bold>★ {TITLE} ★</bold></#E85D04>",
                    "[center]<#FFFFFF>{MESSAGE}</#FFFFFF>",
                    ""
            );
        }
        Sound snd = yaml != null ? parseSound(yaml.getString("events.custom-event.sound", "UI_TOAST_CHALLENGE_COMPLETE")) : Sound.UI_TOAST_CHALLENGE_COMPLETE;
        float vol = yaml != null ? (float) yaml.getDouble("events.custom-event.sound-volume", 0.65) : 0.65f;
        float pitch = yaml != null ? (float) yaml.getDouble("events.custom-event.sound-pitch", 1.0) : 1.0f;
        broadcastLines(lines, Map.of("{TITLE}", title, "{MESSAGE}", message), snd, vol, pitch);
    }

    private void broadcastLines(List<String> lines, Map<String, String> placeholders, Sound sound, float volume, float pitch) {
        List<Component> rendered = renderLines(lines, placeholders);
        for (Player player : Bukkit.getOnlinePlayers()) {
            for (Component c : rendered) {
                player.sendMessage(c);
            }
            if (sound != null && volume > 0f) {
                player.playSound(player.getLocation(), sound, volume, pitch);
            }
        }
        for (Component c : rendered) {
            Bukkit.getConsoleSender().sendMessage(c);
        }
    }

    private void sendLines(CommandSender target, List<String> lines, Map<String, String> placeholders, Sound sound, float volume, float pitch) {
        for (Component c : renderLines(lines, placeholders)) {
            target.sendMessage(c);
        }
        if (target instanceof Player player && sound != null && volume > 0f) {
            player.playSound(player.getLocation(), sound, volume, pitch);
        }
    }

    public List<Component> renderLines(List<String> rawLines, Map<String, String> placeholders) {
        List<Component> result = new ArrayList<>(rawLines.size());
        for (String raw : rawLines) {
            String line = raw == null ? "" : raw;
            for (Map.Entry<String, String> ph : placeholders.entrySet()) {
                line = line.replace(ph.getKey(), ph.getValue());
            }
            if (line.startsWith(ChatCentering.CENTER_PREFIX)) {
                line = ChatCentering.applyPixelCentering(
                        line.substring(ChatCentering.CENTER_PREFIX.length()),
                        ChatCentering.DEFAULT_CHAT_WIDTH_PX);
            }
            result.add(miniMessage.deserialize(line));
        }
        return result;
    }

    private static Sound parseSound(String name) {
        if (name == null || name.isBlank() || name.equalsIgnoreCase("NONE")) return null;
        try {
            return Sound.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
