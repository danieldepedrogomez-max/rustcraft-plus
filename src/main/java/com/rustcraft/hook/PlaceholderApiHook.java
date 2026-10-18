package com.rustcraft.hook;

import com.rustcraft.RustCraftPlugin;

/**
 * Isolated bridge to register RustCraftExpansion only when PlaceholderAPI is confirmed present.
 */
public final class PlaceholderApiHook {
    private PlaceholderApiHook() {}

    public static boolean register(RustCraftPlugin plugin) {
        try {
            return new RustCraftExpansion(plugin).register();
        } catch (Throwable t) {
            plugin.getLogger().warning("[Hooks] Failed to register PlaceholderAPI expansion: " + t.getMessage());
            return false;
        }
    }
}
