package com.rustcraft.ui.menu;

import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;

/**
 * Reusable 27-slot confirmation modal aligned with PipirodMC Industrial UI:
 * Seamless transitions (never closes inventory before running onCancel/onConfirm if they open a menu).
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
        boolean es = manager.isSpanish();
        if (titleMini != null && !titleMini.isBlank()) {
            return manager.getLocalizationService().parse(Theme.menuTitle(titleMini));
        }
        return manager.getLocalizationService().parse(Theme.menuTitle(es ? "Confirmar Acción" : "Confirm Action"));
    }

    @Override
    public void open() {
        super.open();
        this.autoCancelTask = Bukkit.getScheduler().runTaskLater(manager.getPlugin(), () -> {
            if (!resolved && viewer.isOnline() && viewer.getOpenInventory().getTopInventory().getHolder() == this) {
                resolved = true;
                if (onCancel != null) {
                    onCancel.run();
                } else {
                    viewer.closeInventory();
                }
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
        fillIndustrialFrame(true);

        boolean es = manager.isSpanish();
        var confirmItem = ItemBuilder.of(Material.LIME_STAINED_GLASS_PANE)
                .name(es ? "<rad><bold>✔ CONFIRMAR</bold></rad>" : "<rad><bold>✔ CONFIRM</bold></rad>")
                .lore(es ? "<metal>▸ Clic para ejecutar la acción</metal>" : "<metal>▸ Click to proceed</metal>")
                .hideAll()
                .build();

        var cancelItem = ItemBuilder.of(Material.RED_STAINED_GLASS_PANE)
                .name(es ? "<blood><bold>✖ CANCELAR</bold></blood>" : "<blood><bold>✖ CANCEL</bold></blood>")
                .lore(es ? "<metal>▸ Volver sin hacer cambios</metal>" : "<metal>▸ Return without changes</metal>")
                .hideAll()
                .build();

        for (int slot : MenuLayout.CONFIRM_ACCEPT_SLOTS) {
            setItem(slot, confirmItem, (p, click) -> {
                if (resolved) return;
                resolved = true;
                onClose();
                manager.playConfirmSound(p);
                if (onConfirm != null) {
                    onConfirm.run();
                    if (p.getOpenInventory().getTopInventory().getHolder() == this) {
                        p.closeInventory();
                    }
                } else {
                    p.closeInventory();
                }
            });
        }

        for (int slot : MenuLayout.CONFIRM_CANCEL_SLOTS) {
            setItem(slot, cancelItem, (p, click) -> {
                if (resolved) return;
                resolved = true;
                onClose();
                if (onCancel != null) {
                    onCancel.run();
                } else {
                    p.closeInventory();
                }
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
