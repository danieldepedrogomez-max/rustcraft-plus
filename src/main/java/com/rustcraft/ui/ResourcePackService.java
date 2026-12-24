package com.rustcraft.ui;

import com.rustcraft.service.ConfigService;
import com.rustcraft.service.LocalizationService;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Manages optional/required RustCraft+ Resource Pack delivery via Adventure ResourcePackRequest,
 * tracks which online players have successfully loaded the pack, and provides clean vanilla
 * fallbacks for players who decline it.
 */
public class ResourcePackService implements Listener {
    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final LocalizationService localizationService;
    private final Logger logger;

    private final Set<UUID> loadedPlayers = ConcurrentHashMap.newKeySet();
    private volatile UUID currentPackUuid;
    private Consumer<Player> onPlayerPackLoaded;

    public ResourcePackService(JavaPlugin plugin, ConfigService configService, LocalizationService localizationService) {
        this.plugin = plugin;
        this.configService = configService;
        this.localizationService = localizationService;
        this.logger = plugin.getLogger();
        reload();
    }

    public void setOnPlayerPackLoaded(Consumer<Player> callback) {
        this.onPlayerPackLoaded = callback;
    }

    public void reload() {
        String url = configService.getRpUrl();
        String sha1 = configService.getRpSha1();
        if (isServerManagedPack()) {
            this.currentPackUuid = null;
            logger.info("[ResourcePack] Managed natively by server.properties (pre-join loading enabled; tracking status for 3D models & sounds).");
        } else if (configService.isRpEnabled() && isConfigured(url, sha1)) {
            this.currentPackUuid = UUID.nameUUIDFromBytes(("rustcraft-rp:" + url + ":" + sha1).getBytes(StandardCharsets.UTF_8));
            logger.info("[ResourcePack] Enabled (" + (configService.isRpRequired() ? "required" : "optional") + "): " + url);
        } else {
            this.currentPackUuid = null;
            if (configService.isRpEnabled()) {
                logger.warning("[ResourcePack] Enabled in config.yml, but 'resource-pack.url' or 40-char 'sha1' is missing/invalid. Delivery skipped.");
            }
        }
    }

    private boolean isServerManagedPack() {
        String serverPack = Bukkit.getResourcePack();
        return serverPack != null && !serverPack.isBlank();
    }

    public boolean isActive() {
        return configService.isRpEnabled() && currentPackUuid != null;
    }

    private boolean isConfigured(String url, String sha1) {
        if (url == null || url.isBlank()) return false;
        if (!(url.startsWith("https://") || url.startsWith("http://"))) return false;
        return CustomModelIds.isValidSha1(sha1);
    }

    public boolean sendPack(Player player) {
        if (player == null || !player.isOnline()) return false;
        if (isServerManagedPack()) {
            localizationService.sendMessage(player, "rp-loaded");
            return true;
        }
        if (!isActive()) {
            localizationService.sendMessage(player, "rp-not-configured");
            return false;
        }
        try {
            URI uri = URI.create(configService.getRpUrl().trim());
            String sha1 = configService.getRpSha1().trim().toLowerCase();
            Component prompt = localizationService.parse(configService.getRpPrompt());

            ResourcePackInfo info = ResourcePackInfo.resourcePackInfo()
                    .id(currentPackUuid)
                    .uri(uri)
                    .hash(sha1)
                    .build();

            ResourcePackRequest request = ResourcePackRequest.resourcePackRequest()
                    .packs(info)
                    .prompt(prompt)
                    .required(configService.isRpRequired())
                    .build();

            player.sendResourcePacks(request);
            return true;
        } catch (IllegalArgumentException ex) {
            logger.warning("[ResourcePack] Invalid URL configured in resource-pack.url: " + ex.getMessage());
            return false;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!isActive() || isServerManagedPack()) return;
        Player player = event.getPlayer();
        // Slight delay (20 ticks) so login handshake & world join settle cleanly before prompting
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                sendPack(player);
            }
        }, 20L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onResourcePackStatus(PlayerResourcePackStatusEvent event) {
        if (!isServerManagedPack() && (currentPackUuid == null || !currentPackUuid.equals(event.getID()))) {
            return;
        }
        Player player = event.getPlayer();
        PlayerResourcePackStatusEvent.Status status = event.getStatus();

        switch (status) {
            case SUCCESSFULLY_LOADED -> {
                loadedPlayers.add(player.getUniqueId());
                localizationService.sendMessage(player, "rp-loaded");
                if (onPlayerPackLoaded != null) {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (player.isOnline()) {
                            onPlayerPackLoaded.accept(player);
                        }
                    });
                }
            }
            case DECLINED -> {
                loadedPlayers.remove(player.getUniqueId());
                if (!configService.isRpRequired()) {
                    localizationService.sendMessage(player, "rp-declined-optional");
                }
            }
            case FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL, DISCARDED -> {
                loadedPlayers.remove(player.getUniqueId());
                if (!configService.isRpRequired()) {
                    localizationService.sendMessage(player, "rp-failed-optional");
                }
            }
            default -> {
                // ACCEPTED / DOWNLOADED — intermediate states
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        loadedPlayers.remove(event.getPlayer().getUniqueId());
    }

    public boolean hasResourcePack(UUID playerUuid) {
        if (playerUuid == null) return false;
        if (loadedPlayers.contains(playerUuid)) return true;
        // Fallback for Paper 26.x pre-join server.properties packs where the status event fired during CONFIGURATION
        if (isServerManagedPack()) {
            Player p = Bukkit.getPlayer(playerUuid);
            if (p != null && p.getResourcePackStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) {
                loadedPlayers.add(playerUuid);
                return true;
            }
        }
        return false;
    }

    public boolean useCustomBlockModels(UUID playerUuid) {
        return configService.isRpCustomBlockModels() && hasResourcePack(playerUuid);
    }

    public boolean useCustomSounds(UUID playerUuid) {
        return configService.isRpCustomSounds() && hasResourcePack(playerUuid);
    }

    public boolean useCustomFontIcons(UUID playerUuid) {
        return configService.isRpCustomFontIcons() && hasResourcePack(playerUuid);
    }

    public String icon(Player player, String codepoint, String vanillaFallback) {
        boolean custom = player != null && useCustomFontIcons(player.getUniqueId());
        return CustomModelIds.iconMini(codepoint, vanillaFallback, custom);
    }

    public void clear() {
        loadedPlayers.clear();
    }
}
