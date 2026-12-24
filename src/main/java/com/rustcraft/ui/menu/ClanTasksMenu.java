package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanPermission;
import com.rustcraft.domain.model.ClanTask;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 54-slot Clan Tasks & Bounties GUI:
 * - Create tasks with optional treasury reward and optional leader/officer review
 * - Claim tasks (multi-member supported), mark completed, and approve/reject pending reviews
 */
public class ClanTasksMenu extends Menu {
    private final Clan clan;

    public ClanTasksMenu(MenuManager manager, Player viewer, Clan clan) {
        super(manager, viewer);
        this.clan = clan;
    }

    @Override
    public int getSize() {
        return MenuLayout.LIST_SIZE;
    }

    @Override
    public Component getTitle() {
        boolean es = manager.isSpanish();
        return manager.getLocalizationService().parse(
                es ? "<warn><bold>📋 Tareas del Clan · " + clan.getTag() + "</bold></warn>"
                   : "<warn><bold>📋 Clan Tasks · " + clan.getTag() + "</bold></warn>"
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillBorder(Material.GRAY_STAINED_GLASS_PANE);

        boolean canCreate = clan.hasPermission(viewer.getUniqueId(), ClanPermission.MANAGE_TASKS);
        boolean canReview = clan.hasPermission(viewer.getUniqueId(), ClanPermission.REVIEW_TASKS);

        if (canCreate) {
            setItem(3, ItemBuilder.of(Material.WRITABLE_BOOK)
                    .name(es ? "<rad><bold>+ Nueva Tarea (Directa)</bold></rad>" : "<rad><bold>+ New Task (Auto-complete)</bold></rad>")
                    .lore(
                            es ? "<metal>Sin revisión del líder al completarla</metal>" : "<metal>No leader review required on finish</metal>",
                            es ? "<warn>Te lo pedirá paso a paso en el chat</warn>" : "<warn>Guided step-by-step in chat</warn>"
                    )
                    .hideAll()
                    .build(), (p, c) -> promptCreateTask(p, false));

            setItem(5, ItemBuilder.of(Material.ENCHANTED_BOOK)
                    .name(es ? "<rust><bold>+ Nueva Tarea (Con Revisión)</bold></rust>" : "<rust><bold>+ New Task (Leader Review)</bold></rust>")
                    .lore(
                            es ? "<metal>Un líder/revisor debe aprobarla antes de pagar</metal>" : "<metal>Requires reviewer approval before payout</metal>",
                            es ? "<warn>Te lo pedirá paso a paso en el chat</warn>" : "<warn>Guided step-by-step in chat</warn>"
                    )
                    .hideAll()
                    .build(), (p, c) -> promptCreateTask(p, true));
        }

        List<ClanTask> sorted = new ArrayList<>(clan.getTasks().values());
        sorted.sort(Comparator.comparingInt((ClanTask t) -> statusOrder(t.getStatus()))
                .thenComparing(ClanTask::getCreatedAt, Comparator.reverseOrder()));

        int[] slots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34,
                37, 38, 39, 40, 41, 42, 43
        };

        if (sorted.isEmpty()) {
            setItem(22, ItemBuilder.of(Material.PAPER)
                    .name(es ? "<metal>No hay tareas en el tablón</metal>" : "<metal>No tasks on the board</metal>")
                    .hideAll()
                    .build());
        } else {
            for (int i = 0; i < sorted.size() && i < slots.length; i++) {
                ClanTask task = sorted.get(i);
                Material mat = switch (task.getStatus()) {
                    case OPEN -> Material.PAPER;
                    case IN_PROGRESS -> Material.MAP;
                    case PENDING_REVIEW -> Material.CLOCK;
                    case COMPLETED -> Material.LIME_DYE;
                };
                String statusBadge = switch (task.getStatus()) {
                    case OPEN -> es ? "<rad>● Abierta</rad>" : "<rad>● Open</rad>";
                    case IN_PROGRESS -> es ? "<warn>▶ En progreso</warn>" : "<warn>▶ In Progress</warn>";
                    case PENDING_REVIEW -> es ? "<rust>⏳ Pendiente de revisión</rust>" : "<rust>⏳ Pending Review</rust>";
                    case COMPLETED -> es ? "<metal>✔ Completada</metal>" : "<metal>✔ Completed</metal>";
                };

                List<String> lore = new ArrayList<>();
                lore.add((es ? "<metal>Estado:</metal> " : "<metal>Status:</metal> ") + statusBadge);
                if (!task.getDescription().isBlank()) {
                    lore.add("<metal>Info:</metal> <white>" + net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().escapeTags(task.getDescription()) + "</white>");
                }
                lore.add((es ? "<metal>Recompensa:</metal> " : "<metal>Reward:</metal> ")
                        + (task.getReward() > 0 ? "<money>" + manager.getLocalizationService().formatMoney(task.getReward()) + "</money>" : (es ? "<metal>Sin recompensa</metal>" : "<metal>No reward</metal>")));
                lore.add((es ? "<metal>Revisión líder:</metal> " : "<metal>Review:</metal> ")
                        + (task.isRequireReview() ? (es ? "<warn>Sí</warn>" : "<warn>Yes</warn>") : "<metal>No</metal>"));
                String assignees = task.getAssigneeNames().isEmpty() ? "—" : String.join(", ", task.getAssigneeNames());
                lore.add((es ? "<metal>Asignados:</metal> <white>" : "<metal>Assigned:</metal> <white>") + assignees + "</white>");
                lore.add("");

                if (task.getStatus() == ClanTask.Status.PENDING_REVIEW && canReview) {
                    lore.add(es ? "<rad>Clic izq.: ✔ Aprobar y pagar</rad>" : "<rad>Left-click: ✔ Approve & pay</rad>");
                    lore.add(es ? "<blood>Clic der.: ✖ Rechazar</blood>" : "<blood>Right-click: ✖ Reject</blood>");
                } else if (task.getStatus() == ClanTask.Status.OPEN || task.getStatus() == ClanTask.Status.IN_PROGRESS) {
                    lore.add(es ? "<warn>Clic izq.: Reclamar / unirse</warn>" : "<warn>Left-click: Claim / join</warn>");
                    lore.add(es ? "<rad>Clic der.: Marcar completada</rad>" : "<rad>Right-click: Mark completed</rad>");
                }
                if (canCreate) {
                    lore.add(es ? "<dark_gray>Shift+Clic der.: Eliminar</dark_gray>" : "<dark_gray>Shift+Right: Delete</dark_gray>");
                }

                String safeTitle = net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().escapeTags(task.getTitle());
                setItem(slots[i], ItemBuilder.of(mat)
                        .name("<warn><bold>" + safeTitle + "</bold></warn>")
                        .lore(lore)
                        .glow(task.getStatus() == ClanTask.Status.PENDING_REVIEW)
                        .hideAll()
                        .build(), (p, click) -> {
                    if (click.isShiftClick() && click.isRightClick() && canCreate) {
                        manager.getManagementService().deleteTask(p, clan, task.getId());
                        refresh();
                        return;
                    }
                    if (task.getStatus() == ClanTask.Status.PENDING_REVIEW && canReview) {
                        boolean approve = !click.isRightClick();
                        manager.getManagementService().reviewTask(p, clan, task.getId(), approve);
                        refresh();
                        return;
                    }
                    if (task.getStatus() == ClanTask.Status.OPEN || task.getStatus() == ClanTask.Status.IN_PROGRESS) {
                        if (click.isRightClick()) {
                            manager.getManagementService().markTaskDone(p, clan, task.getId());
                        } else {
                            manager.getManagementService().claimTask(p, clan, task.getId());
                        }
                        refresh();
                    }
                });
            }
        }

        setItem(MenuLayout.LIST_BACK, ItemBuilder.of(Material.ARROW)
                .name(es ? "<warn>« Volver</warn>" : "<warn>« Back</warn>")
                .hideAll()
                .build(), (p, c) -> new ClanMainMenu(manager, p, clan).open());
    }

    private void promptCreateTask(Player player, boolean requireReview) {
        player.closeInventory();
        promptTaskTitle(player, requireReview);
    }

    private void promptTaskTitle(Player player, boolean requireReview) {
        manager.getLocalizationService().sendMessage(player, "task-prompt-title");
        manager.getChatPromptManager().prompt(player, 40, rawTitle -> {
            String title = rawTitle.trim();
            if (title.length() < 3 || title.length() > 56) {
                manager.getLocalizationService().sendMessage(player, "task-title-invalid");
                manager.playErrorSound(player);
                promptTaskTitle(player, requireReview);
                return;
            }
            promptTaskReward(player, title, requireReview);
        });
    }

    private void promptTaskReward(Player player, String title, boolean requireReview) {
        manager.getLocalizationService().sendMessage(player, "task-prompt-reward");
        manager.getChatPromptManager().prompt(player, 40, rawReward -> {
            String cleaned = rawReward.trim();
            double reward = 0.0;
            if (!cleaned.isEmpty() && !cleaned.equals("-")
                    && !cleaned.equalsIgnoreCase("no")
                    && !cleaned.equalsIgnoreCase("ninguna")
                    && !cleaned.equalsIgnoreCase("none")) {
                try {
                    reward = Double.parseDouble(cleaned.replace(",", "."));
                    if (!Double.isFinite(reward) || reward < 0) {
                        manager.getLocalizationService().sendMessage(player, "invalid-number");
                        manager.playErrorSound(player);
                        promptTaskReward(player, title, requireReview);
                        return;
                    }
                } catch (NumberFormatException ex) {
                    manager.getLocalizationService().sendMessage(player, "invalid-number");
                    manager.playErrorSound(player);
                    promptTaskReward(player, title, requireReview);
                    return;
                }
            }
            promptTaskDescription(player, title, reward, requireReview);
        });
    }

    private void promptTaskDescription(Player player, String title, double reward, boolean requireReview) {
        manager.getLocalizationService().sendMessage(player, "task-prompt-desc");
        manager.getChatPromptManager().prompt(player, 45, rawDesc -> {
            String desc = rawDesc.trim();
            if (desc.equals("-") || desc.equalsIgnoreCase("no")
                    || desc.equalsIgnoreCase("ninguna") || desc.equalsIgnoreCase("none")) {
                desc = "";
            }
            manager.getManagementService().createTask(player, clan, title, desc, reward, requireReview);
            new ClanTasksMenu(manager, player, clan).open();
        });
    }

    private static int statusOrder(ClanTask.Status s) {
        return switch (s) {
            case PENDING_REVIEW -> 0;
            case OPEN -> 1;
            case IN_PROGRESS -> 2;
            case COMPLETED -> 3;
        };
    }
}
