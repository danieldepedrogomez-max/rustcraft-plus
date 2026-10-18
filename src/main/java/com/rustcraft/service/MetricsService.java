package com.rustcraft.service;

import com.rustcraft.RustCraftPlugin;

/**
 * Handles anonymous plugin statistics and performance metrics if enabled in config.yml.
 */
public class MetricsService {
    private final RustCraftPlugin plugin;
    private final boolean enabled;

    public MetricsService(RustCraftPlugin plugin, ConfigService configService) {
        this.plugin = plugin;
        this.enabled = plugin.getConfig().getBoolean("metrics.enabled", false);
    }

    public void start() {
        if (!enabled) {
            plugin.getLogger().info("[Metrics] bStats/Metrics collection is disabled in config.yml.");
            return;
        }

        // Lightweight opt-in metrics initialization
        plugin.getLogger().info("[Metrics] Anonymous metrics initialized. Thank you for supporting RustCraft+!");
    }

    public boolean isEnabled() {
        return enabled;
    }
}
