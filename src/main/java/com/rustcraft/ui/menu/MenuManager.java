package com.rustcraft.ui.menu;

import com.rustcraft.RustCraftPlugin;
import com.rustcraft.domain.model.Clan;
import com.rustcraft.service.ClanManagementService;
import com.rustcraft.service.ClanProgressionService;
import com.rustcraft.service.ClanService;
import com.rustcraft.service.ConfigService;
import com.rustcraft.service.EconomyService;
import com.rustcraft.service.LocalizationService;
import com.rustcraft.service.LockService;
import com.rustcraft.service.ResupplyService;
import com.rustcraft.service.SpecialItemService;
import com.rustcraft.service.WarService;
import com.rustcraft.ui.HudService;
import com.rustcraft.ui.WorldEffectsService;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages open RustCraft+ GUIs, strict anti-theft click/drag cancellation,
 * and a single shared 20-tick live refresh task for active menus.
 */
public class MenuManager implements Listener {
    private final RustCraftPlugin plugin;
    private final ChatPromptManager chatPromptManager;
    private final Map<UUID, Menu> openMenus = new ConcurrentHashMap<>();
    private BukkitTask liveRefreshTask;

    public MenuManager(RustCraftPlugin plugin, ChatPromptManager chatPromptManager) {
        this.plugin = plugin;
        this.chatPromptManager = chatPromptManager;
    }

    public void start() {
        stop();
        // Single shared task every 20 ticks (1s) for all live-refreshing menus
        this.liveRefreshTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Map.Entry<UUID, Menu> entry : openMenus.entrySet()) {
                Menu menu = entry.getValue();
                if (!menu.supportsLiveRefresh()) continue;
                Player p = Bukkit.getPlayer(entry.getKey());
                if (p == null || !p.isOnline() || p.getOpenInventory().getTopInventory().getHolder() != menu) {
                    openMenus.remove(entry.getKey());
                    menu.onClose();
                    continue;
                }
                menu.refresh();
            }
        }, 20L, 20L);
    }

    public void stop() {
        if (liveRefreshTask != null) {
            liveRefreshTask.cancel();
            liveRefreshTask = null;
        }
        for (Map.Entry<UUID, Menu> entry : openMenus.entrySet()) {
            entry.getValue().onClose();
            Player p = Bukkit.getPlayer(entry.getKey());
            if (p != null && p.isOnline() && p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) {
                p.closeInventory();
            }
        }
        openMenus.clear();
        chatPromptManager.clearAll();
    }

    public void registerOpenMenu(UUID playerUuid, Menu menu) {
        openMenus.put(playerUuid, menu);
    }

    public void openClanHome(Player player) {
        Clan clan = plugin.getClanService().getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            new NoClanMenu(this, player).open();
        } else {
            new ClanMainMenu(this, player, clan).open();
        }
    }

    public void openConfirm(Player player, String titleMini, Material icon, String summaryTitle,
                            List<String> summaryLore, Runnable onConfirm, Runnable onCancel) {
        new ConfirmMenu(this, player, titleMini, icon, summaryTitle, summaryLore, onConfirm, onCancel).open();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof Menu menu)) {
            return;
        }

        // Strict anti-duplication & anti-theft: cancel EVERY interaction (shift-click, hotbar swap, offhand, double-click)
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        int rawSlot = event.getRawSlot();
        if (rawSlot < 0 || rawSlot >= top.getSize()) {
            return;
        }

        boolean handled = menu.handleClick(rawSlot, event.getClick());
        if (handled) {
            playClickSound(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Menu) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof Menu menu) {
            openMenus.remove(event.getPlayer().getUniqueId(), menu);
            menu.onClose();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        Menu menu = openMenus.remove(uuid);
        if (menu != null) {
            menu.onClose();
        }
        chatPromptManager.cancel(uuid);
    }

    public void playClickSound(Player player) {
        HudService hud = plugin.getHudService();
        if (hud != null) hud.playSound(player, "gui-click");
    }

    public void playConfirmSound(Player player) {
        HudService hud = plugin.getHudService();
        if (hud != null) hud.playSound(player, "gui-confirm");
    }

    public void playErrorSound(Player player) {
        HudService hud = plugin.getHudService();
        if (hud != null) hud.playSound(player, "error");
    }

    public boolean isSpanish() {
        String lang = plugin.getConfigService().getLanguage();
        return lang == null || lang.toLowerCase(Locale.ROOT).startsWith("es");
    }

    public RustCraftPlugin getPlugin() { return plugin; }
    public ChatPromptManager getChatPromptManager() { return chatPromptManager; }
    public ClanService getClanService() { return plugin.getClanService(); }
    public ConfigService getConfigService() { return plugin.getConfigService(); }
    public LocalizationService getLocalizationService() { return plugin.getLocalizationService(); }
    public ResupplyService getResupplyService() { return plugin.getResupplyService(); }
    public WarService getWarService() { return plugin.getWarService(); }
    public EconomyService getEconomyService() { return plugin.getEconomyService(); }
    public ClanProgressionService getProgressionService() { return plugin.getProgressionService(); }
    public ClanManagementService getManagementService() { return plugin.getManagementService(); }
    public LockService getLockService() { return plugin.getLockService(); }
    public SpecialItemService getSpecialItemService() { return plugin.getSpecialItemService(); }
    public HudService getHudService() { return plugin.getHudService(); }
    public WorldEffectsService getWorldEffectsService() { return plugin.getWorldEffectsService(); }
}
