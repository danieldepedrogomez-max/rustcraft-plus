package com.rustcraft.ui.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;

/**
 * Reusable 27-slot confirmation modal:
 * Green panes on left (confirm), Red panes on right (cancel), summary item in center.
 * Auto-cancels after 15 seconds to prevent stale confirmations.
 */
public class ConfirmMenu extends Menu {
    private final String titleMini;
    private final Material iconMaterial;
    private final String summaryTitle;
    private final List<String> summaryLore;
    private final Runnable onConfirm;
    private final Runnable onCancel;
    private BukkitTask autoCancelTask;
    private boolean resolved = false;

    public ConfirmMenu(MenuManager manager, Player viewer, String titleMini, Material iconMaterial,
                       String summaryTitle, List<String> summaryLore,
                       Runnable onConfirm, Runnable onCancel) {
        super(manager, viewer);
        this.titleMini = titleMini;
        this.iconMaterial = iconMaterial;
        this.summaryTitle = summaryTitle;
        this.summaryLore = summaryLore;
        this.onConfirm = onConfirm;
        this.onCancel = onCancel;
    }

    @Override
    public int getSize() {
        return MenuLayout.CONFIRM_SIZE;
    }

    @Override
    public Component getTitle() {
        return manager.getLocalizationService().parse(titleMini);
    }

    @Override
    public void open() {
        super.open();
        this.autoCancelTask = Bukkit.getScheduler().runTaskLater(manager.getPlugin(), () -> {
            if (!resolved && viewer.isOnline() && viewer.getOpenInventory().getTopInventory().getHolder() == this) {
                resolved = true;
                viewer.closeInventory();
                manager.getLocalizationService().sendMessage(viewer, "gui-prompt-cancelled");
            }
        }, 15 * 20L);
    }

    @Override
    public void onClose() {
        if (autoCancelTask != null) {
            autoCancelTask.cancel();
            autoCancelTask = null;
        }
    }

    @Override
    public void render() {
        fillAll(Material.GRAY_STAINED_GLASS_PANE);

        boolean es = manager.isSpanish();
        var confirmItem = ItemBuilder.of(Material.LIME_STAINED_GLASS_PANE)
                .name(es ? "<rad><bold>✔ CONFIRMAR</bold></rad>" : "<rad><bold>✔ CONFIRM</bold></rad>")
                .lore(es ? "<metal>Clic para ejecutar la acción</metal>" : "<metal>Click to proceed</metal>")
                .build();

        var cancelItem = ItemBuilder.of(Material.RED_STAINED_GLASS_PANE)
                .name(es ? "<blood><bold>✖ CANCELAR</bold></blood>" : "<blood><bold>✖ CANCEL</bold></blood>")
                .lore(es ? "<metal>Volver sin hacer cambios</metal>" : "<metal>Return without changes</metal>")
                .build();

        for (int slot : MenuLayout.CONFIRM_ACCEPT_SLOTS) {
            setItem(slot, confirmItem, (p, click) -> {
                if (resolved) return;
                resolved = true;
                onClose();
                manager.playConfirmSound(p);
                p.closeInventory();
                if (onConfirm != null) onConfirm.run();
            });
        }

        for (int slot : MenuLayout.CONFIRM_CANCEL_SLOTS) {
            setItem(slot, cancelItem, (p, click) -> {
                if (resolved) return;
                resolved = true;
                onClose();
                p.closeInventory();
                if (onCancel != null) onCancel.run();
            });
        }

        setItem(MenuLayout.CONFIRM_SUMMARY, ItemBuilder.of(iconMaterial)
                .name(summaryTitle)
                .lore(summaryLore)
                .glow(true)
                .hideAll()
                .build());
    }
}
