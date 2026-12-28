package com.rustcraft.ui.menu;

import com.rustcraft.RustCraftPlugin;
import com.rustcraft.service.ConfigService;
import com.rustcraft.ui.HudService;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight, opt-in bridge that unifies external plugin GUIs (AuctionHouse, SmileyPlayerTrader, Jobs)
 * with the PipirodMC Industrial Frame and maintains a persistent "Main Menu (/menu)" return button
 * even when external plugins (like AuctionHouse) periodically re-render their inventory slots.
 */
public class ExternalMenuBridgeListener implements Listener {
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private final RustCraftPlugin plugin;
    private final ConfigService configService;
    private final NamespacedKey homeButtonKey;
    private final Map<UUID, BridgedSession> activeSessions = new ConcurrentHashMap<>();
    private BukkitTask keepAliveTask;

    private record BridgedSession(Inventory inventory, MenuType type) {}

    private enum MenuType {
        AUCTION_HOUSE,
        SMILEY_TRADER,
        JOBS
    }

    public ExternalMenuBridgeListener(RustCraftPlugin plugin, ConfigService configService) {
        this.plugin = plugin;
        this.configService = configService;
        this.homeButtonKey = new NamespacedKey(plugin, "external_home_btn");
    }

    public void start() {
        stop();
        // Fast lightweight check every 4 ticks ONLY for menus that don't have a native layout config (Jobs / SPT).
        // AuctionHouse uses its own native layout.yml so we never fight its refresh loop (zero flicker!).
        this.keepAliveTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!configService.isUiExternalMenuBridge() || activeSessions.isEmpty()) return;
            for (Map.Entry<UUID, BridgedSession> entry : activeSessions.entrySet()) {
                Player p = Bukkit.getPlayer(entry.getKey());
                BridgedSession session = entry.getValue();
                if (p == null || !p.isOnline() || p.getOpenInventory().getTopInventory() != session.inventory()) {
                    activeSessions.remove(entry.getKey());
                    continue;
                }
                if (session.type() == MenuType.AUCTION_HOUSE) continue;
                decorateAndInjectHome(session.inventory(), session.type());
            }
        }, 4L, 4L);
    }

    public void stop() {
        if (keepAliveTask != null) {
            keepAliveTask.cancel();
            keepAliveTask = null;
        }
        activeSessions.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!configService.isUiExternalMenuBridge()) return;
        if (!(event.getPlayer() instanceof Player player)) return;

        Inventory top = event.getView().getTopInventory();
        if (top.getHolder() instanceof Menu) return; // Never touch RustCraft+ own menus

        String title = PLAIN.serialize(event.getView().title());
        MenuType type = classifyExternalMenu(title);
        if (type == null) return;

        activeSessions.put(player.getUniqueId(), new BridgedSession(top, type));

        // Run on next tick so the external plugin finishes populating its layout first
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            Inventory currentTop = player.getOpenInventory().getTopInventory();
            if (currentTop != top) return;
            decorateAndInjectHome(currentTop, type);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        activeSessions.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        activeSessions.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!configService.isUiExternalMenuBridge()) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;
        ItemMeta meta = clicked.getItemMeta();
        if (!meta.getPersistentDataContainer().has(homeButtonKey, PersistentDataType.BYTE)) return;

        event.setCancelled(true);
        HudService hud = plugin.getHudService();
        if (hud != null) hud.playSound(player, "gui-click");

        activeSessions.remove(player.getUniqueId());

        // Seamlessly swap back to /menu on next tick without close flicker
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                player.performCommand("menu");
            }
        });
    }

    private MenuType classifyExternalMenu(String plainTitle) {
        if (plainTitle == null || plainTitle.isBlank()) return null;
        String lower = plainTitle.toLowerCase(Locale.ROOT);
        if (lower.contains("pipirodmc | subastas") || lower.contains("pipirodmc | mis subastas")
                || lower.contains("pipirodmc | ver subasta") || lower.contains("casa de subastas")
                || lower.contains("mis subastas")) {
            return null; // Handled natively via AuctionHouse/layout.yml (zero flicker)
        }
        if (lower.contains("pipirodmc | comercio") || lower.contains("pipirodmc | mis productos")
                || lower.contains("mis productos (pág.") || lower.contains("tiendas de jugadores")) {
            return MenuType.SMILEY_TRADER;
        }
        if (lower.contains("pipirodmc | trabajos") || lower.contains("escoje una profesión")
                || lower.contains("información") && lower.contains("pipirodmc")) {
            return MenuType.JOBS;
        }
        return null;
    }

    private void decorateAndInjectHome(Inventory inv, MenuType type) {
        int size = inv.getSize();
        if (size < 27 || size % 9 != 0) return;
        int rows = size / 9;

        ItemStack corner = ItemBuilder.pane(Material.ORANGE_STAINED_GLASS_PANE).build();
        ItemStack steel = ItemBuilder.pane(Material.BLACK_STAINED_GLASS_PANE).build();
        ItemStack bars = ItemBuilder.ironBar().build();

        // 1. Apply PipirodMC Industrial Frame onto existing decorative panes or empty border slots
        int[] corners = {0, 8, size - 9, size - 1};
        for (int c : corners) {
            if (canDecorateBorder(inv.getItem(c), type, c)) {
                setIfDifferent(inv, c, corner);
            }
        }
        for (int col = 1; col < 8; col++) {
            if (canDecorateBorder(inv.getItem(col), type, col)) {
                setIfDifferent(inv, col, steel);
            }
            int bottom = size - 9 + col;
            if (canDecorateBorder(inv.getItem(bottom), type, bottom)) {
                setIfDifferent(inv, bottom, steel);
            }
        }
        for (int r = 1; r < rows - 1; r++) {
            int left = r * 9;
            int right = r * 9 + 8;
            if (canDecorateBorder(inv.getItem(left), type, left)) {
                setIfDifferent(inv, left, bars);
            }
            if (canDecorateBorder(inv.getItem(right), type, right)) {
                setIfDifferent(inv, right, bars);
            }
        }

        // 2. Jobs cleanup: replace the ugly grey "?" head at slot 9 (if present) with iron bars
        if (type == MenuType.JOBS && size > 9) {
            ItemStack slot9 = inv.getItem(9);
            if (slot9 != null && slot9.getType() == Material.PLAYER_HEAD) {
                inv.setItem(9, bars);
            }
        }

        // 3. Inject persistent "Main Menu (/menu)" button in a consistent footer slot
        int lastRow = size - 9;
        int targetSlot = switch (type) {
            case AUCTION_HOUSE -> lastRow + 2; // Slot 47 is '#' filler in AH layout ('s o # p r n # f m')
            case JOBS -> lastRow + 4;          // Center bottom slot
            case SMILEY_TRADER -> lastRow + 4; // Center bottom slot
        };

        if (hasHomeButton(inv.getItem(targetSlot))) return;

        int[] fallbackSlots = {targetSlot, lastRow + 6, lastRow + 2, lastRow + 4, lastRow + 1, lastRow + 7};
        for (int slot : fallbackSlots) {
            if (slot < 0 || slot >= size) continue;
            ItemStack existing = inv.getItem(slot);
            if (hasHomeButton(existing)) return;
            if (existing == null || existing.getType().isAir() || isDecorativeFiller(existing)) {
                inv.setItem(slot, createHomeButton());
                break;
            }
        }
    }

    private boolean canDecorateBorder(ItemStack item, MenuType type, int slot) {
        if (item == null) return type == MenuType.JOBS; // Jobs leaves empty border slots on AddEdge
        if (hasHomeButton(item)) return false;
        if (item.getType().isAir()) return type == MenuType.JOBS;
        return isDecorativeFiller(item);
    }

    private void setIfDifferent(Inventory inv, int slot, ItemStack target) {
        ItemStack current = inv.getItem(slot);
        if (current != null && current.getType() == target.getType() && !hasHomeButton(current)) {
            return;
        }
        inv.setItem(slot, target);
    }

    private boolean hasHomeButton(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(homeButtonKey, PersistentDataType.BYTE);
    }

    private boolean isDecorativeFiller(ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        Material type = item.getType();
        return type == Material.BLACK_STAINED_GLASS_PANE
                || type == Material.GRAY_STAINED_GLASS_PANE
                || type == Material.LIGHT_GRAY_STAINED_GLASS_PANE
                || type == Material.WHITE_STAINED_GLASS_PANE;
    }

    private ItemStack createHomeButton() {
        boolean es = configService.getLanguage() == null
                || configService.getLanguage().toLowerCase(Locale.ROOT).startsWith("es");
        ItemStack item = ItemBuilder.navHome(es).build();
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(homeButtonKey, PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }
}
