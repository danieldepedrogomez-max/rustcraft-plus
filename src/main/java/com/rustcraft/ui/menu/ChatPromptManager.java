package com.rustcraft.ui.menu;

import com.rustcraft.service.LocalizationService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Lightweight chat-input prompt manager used by GUIs for custom numeric amounts
 * or double-confirmation clan disband inputs.
 * Thread-safe: AsyncChatEvent checks and consumes pending prompts, dispatching
 * callbacks safely on the main server thread.
 */
public class ChatPromptManager {
    private record PendingPrompt(Consumer<String> onInput, BukkitTask timeoutTask) {}

    private final JavaPlugin plugin;
    private final LocalizationService localizationService;
    private final Map<UUID, PendingPrompt> pending = new ConcurrentHashMap<>();

    public ChatPromptManager(JavaPlugin plugin, LocalizationService localizationService) {
        this.plugin = plugin;
        this.localizationService = localizationService;
    }

    public void prompt(Player player, int timeoutSeconds, Consumer<String> onInput) {
        cancel(player.getUniqueId());
        BukkitTask timeout = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            PendingPrompt removed = pending.remove(player.getUniqueId());
            if (removed != null && player.isOnline()) {
                localizationService.sendMessage(player, "gui-prompt-cancelled");
            }
        }, timeoutSeconds * 20L);
        pending.put(player.getUniqueId(), new PendingPrompt(onInput, timeout));
    }

    public boolean hasPending(UUID playerUuid) {
        return pending.containsKey(playerUuid);
    }

    /**
     * Called from AsyncChatEvent. Returns true if the message was consumed by a pending prompt.
     */
    public boolean handleChatInput(Player player, String rawMessage) {
        PendingPrompt prompt = pending.remove(player.getUniqueId());
        if (prompt == null) {
            return false;
        }
        prompt.timeoutTask().cancel();

        String trimmed = rawMessage == null ? "" : rawMessage.trim();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            if (trimmed.equalsIgnoreCase("cancel") || trimmed.equalsIgnoreCase("cancelar")) {
                localizationService.sendMessage(player, "gui-prompt-cancelled");
                return;
            }
            prompt.onInput().accept(trimmed);
        });
        return true;
    }

    public void cancel(UUID playerUuid) {
        PendingPrompt old = pending.remove(playerUuid);
        if (old != null) {
            old.timeoutTask().cancel();
        }
    }

    public void clearAll() {
        for (PendingPrompt p : pending.values()) {
            p.timeoutTask().cancel();
        }
        pending.clear();
    }
}
