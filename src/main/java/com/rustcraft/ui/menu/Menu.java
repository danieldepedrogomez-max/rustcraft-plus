package com.rustcraft.ui.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Lightweight zero-dependency InventoryHolder base class for RustCraft+ GUIs.
 * Provides the unified PipirodMC Industrial Frame (black steel, rust rivets, iron bars)
 * and consistent Footer Dock navigation (Back / Main Menu / Close) with zero forced closes.
 */
public abstract class Menu implements InventoryHolder {
    protected final MenuManager manager;
    protected final Player viewer;
    protected Inventory inventory;
    private final Map<Integer, BiConsumer<Player, ClickType>> clickHandlers = new HashMap<>();

    protected Menu(MenuManager manager, Player viewer) {
        this.manager = manager;
        this.viewer = viewer;
    }

    public abstract int getSize();

    public abstract Component getTitle();

    public abstract void render();

    /**
     * Override and return true if this menu should be refreshed every 20 ticks
     * while open (e.g., active war timer, upkeep countdown).
     */
    public boolean supportsLiveRefresh() {
        return false;
    }

    public void onClose() {
        // Optional lifecycle hook
    }

    public void open() {
        this.inventory = Bukkit.createInventory(this, getSize(), getTitle());
        refresh();
        viewer.openInventory(this.inventory);
        manager.registerOpenMenu(viewer.getUniqueId(), this);
    }

    public void refresh() {
        if (inventory == null) return;
        clickHandlers.clear();
        inventory.clear();
        render();
    }

    protected void setItem(int slot, ItemStack item) {
        if (inventory != null && slot >= 0 && slot < inventory.getSize()) {
            inventory.setItem(slot, item);
        }
    }

    protected void setItem(int slot, ItemStack item, BiConsumer<Player, ClickType> handler) {
        setItem(slot, item);
        if (handler != null && slot >= 0 && slot < getSize()) {
            clickHandlers.put(slot, handler);
        }
    }

    /**
     * Draws the signature PipirodMC Industrial Frame:
     * - 4 corners: orange rust rivets (or red in war/expired alert mode)
     * - Side columns (0 and 8, middle rows): iron bars
     * - Top & bottom rows: black steel glass panes
     * All frame items use hideTooltip() so hovering produces zero visual noise.
     */
    protected void fillIndustrialFrame(boolean alertMode) {
        int size = getSize();
        int rows = size / 9;
        ItemStack corner = ItemBuilder.pane(alertMode ? Material.RED_STAINED_GLASS_PANE : Material.ORANGE_STAINED_GLASS_PANE).build();
        ItemStack steel = ItemBuilder.pane(Material.BLACK_STAINED_GLASS_PANE).build();
        ItemStack bars = ItemBuilder.ironBar().build();

        for (int slot = 0; slot < size; slot++) {
            int row = slot / 9;
            int col = slot % 9;
            boolean isTopOrBottom = (row == 0 || row == rows - 1);
            boolean isLeftOrRight = (col == 0 || col == 8);
            if (isTopOrBottom && isLeftOrRight) {
                setItem(slot, corner);
            } else if (isTopOrBottom) {
                setItem(slot, steel);
            } else if (isLeftOrRight) {
                setItem(slot, bars);
            }
        }
    }

    protected void fillIndustrialFrame() {
        fillIndustrialFrame(false);
    }

    protected void fillBorder(Material outerPane) {
        fillIndustrialFrame(outerPane == Material.RED_STAINED_GLASS_PANE);
    }

    protected void fillAll(Material paneMaterial) {
        ItemStack pane = ItemBuilder.pane(paneMaterial).build();
        for (int i = 0; i < getSize(); i++) {
            setItem(i, pane);
        }
    }

    /**
     * Renders the standardized Footer Dock in the bottom row (cols 3, 4, 5):
     * - col 3 (lastRow + 3): Back button (if onBack != null)
     * - col 4 (lastRow + 4): Main Server Hub (/menu) directly without close flicker
     * - col 5 (lastRow + 5): Close button
     */
    protected void setFooterDock(Runnable onBack, String backLabel, boolean showServerHub, boolean showClose) {
        boolean es = manager.isSpanish();
        int lastRow = getSize() - 9;

        if (onBack != null) {
            setItem(lastRow + 3, ItemBuilder.navBack(es, backLabel).build(), (p, c) -> onBack.run());
        }
        if (showServerHub) {
            setItem(lastRow + 4, ItemBuilder.navHome(es).build(), (p, c) -> openServerHub(p));
        }
        if (showClose) {
            setItem(lastRow + 5, ItemBuilder.navClose(es).build(), (p, c) -> p.closeInventory());
        }
    }

    /**
     * Opens the global PipirodMC DeluxeMenus hub (/menu) directly without calling closeInventory()
     * so the window swaps seamlessly in-place.
     */
    protected void openServerHub(Player p) {
        p.performCommand("menu");
    }

    public boolean handleClick(int rawSlot, ClickType clickType) {
        BiConsumer<Player, ClickType> handler = clickHandlers.get(rawSlot);
        if (handler != null) {
            handler.accept(viewer, clickType);
            return true;
        }
        return false;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
