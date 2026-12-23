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
 * Reads exclusively from in-memory service caches — never executes DB queries on open.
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

    protected void fillBorder(Material outerPane) {
        int size = getSize();
        int rows = size / 9;
        ItemStack pane = ItemBuilder.pane(outerPane).build();
        for (int slot = 0; slot < size; slot++) {
            int row = slot / 9;
            int col = slot % 9;
            if (row == 0 || row == rows - 1 || col == 0 || col == 8) {
                setItem(slot, pane);
            }
        }
    }

    protected void fillAll(Material paneMaterial) {
        ItemStack pane = ItemBuilder.pane(paneMaterial).build();
        for (int i = 0; i < getSize(); i++) {
            setItem(i, pane);
        }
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
