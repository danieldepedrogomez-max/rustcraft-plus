package com.rustcraft.hook;

import com.rustcraft.RustCraftPlugin;
import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.Territory;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.logging.Level;

/**
 * Lightweight decoupled Dynmap integration using safe reflection.
 * Renders clan territory boundaries on the live map without crashing if Dynmap is missing or updated.
 */
public class DynmapHook {
    private final RustCraftPlugin plugin;
    private boolean enabled = false;
    private Object markerApi;
    private Object markerSet;

    public DynmapHook(RustCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void initialize() {
        Plugin dynmap = Bukkit.getPluginManager().getPlugin("dynmap");
        if (dynmap == null || !dynmap.isEnabled()) {
            plugin.getLogger().info("[Dynmap] Dynmap not installed. Live map territories disabled.");
            return;
        }

        try {
            Method getMarkerApiMethod = dynmap.getClass().getMethod("getMarkerAPI");
            this.markerApi = getMarkerApiMethod.invoke(dynmap);
            if (markerApi == null) {
                plugin.getLogger().warning("[Dynmap] Failed to retrieve MarkerAPI from Dynmap.");
                return;
            }

            // Get or create MarkerSet
            Method getMarkerSetMethod = markerApi.getClass().getMethod("getMarkerSet", String.class);
            this.markerSet = getMarkerSetMethod.invoke(markerApi, "rustcraft.territories");

            if (this.markerSet == null) {
                Method createMarkerSetMethod = markerApi.getClass().getMethod("createMarkerSet", String.class, String.class, java.util.Set.class, boolean.class);
                this.markerSet = createMarkerSetMethod.invoke(markerApi, "rustcraft.territories", "Territorios de Clanes", null, false);
            }

            this.enabled = (markerSet != null);
            if (enabled) {
                plugin.getLogger().info("[Dynmap] Successfully hooked into Dynmap! Clan territories will appear on the web map.");
                refreshAll();
            }
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING, "[Dynmap] Could not initialize Dynmap hook: " + t.getMessage());
            this.enabled = false;
        }
    }

    public void refreshAll() {
        if (!enabled || markerSet == null) return;
        Collection<Clan> clans = plugin.getClanService().getAllClans();
        for (Clan clan : clans) {
            updateTerritory(clan);
        }
    }

    public void updateTerritory(Clan clan) {
        if (!enabled || markerSet == null || clan == null) return;
        Territory t = clan.getTerritory();
        if (t == null) return;

        try {
            String markerId = "clan_" + clan.getId().toString();
            Method findAreaMarkerMethod = markerSet.getClass().getMethod("findAreaMarker", String.class);
            Object existingMarker = findAreaMarkerMethod.invoke(markerSet, markerId);

            if (existingMarker != null) {
                Method deleteMarkerMethod = existingMarker.getClass().getMethod("deleteMarker");
                deleteMarkerMethod.invoke(existingMarker);
            }

            // Calculate bounding box corners
            double minX = t.getCenterX() - t.getRadius();
            double maxX = t.getCenterX() + t.getRadius();
            double minZ = t.getCenterZ() - t.getRadius();
            double maxZ = t.getCenterZ() + t.getRadius();

            double[] xPoints = new double[]{minX, maxX, maxX, minX};
            double[] zPoints = new double[]{minZ, minZ, maxZ, maxZ};

            String label = "Clan: " + clan.getName() + " [" + clan.getTag() + "] (Nivel " + clan.getLevel() + ")";

            Method createAreaMarkerMethod = markerSet.getClass().getMethod("createAreaMarker",
                    String.class, String.class, boolean.class, String.class, double[].class, double[].class, boolean.class);

            Object newMarker = createAreaMarkerMethod.invoke(markerSet, markerId, label, false, t.getWorld(), xPoints, zPoints, false);

            if (newMarker != null) {
                // Set style (Red/Gold border, semi-transparent fill)
                Method setLineStyle = newMarker.getClass().getMethod("setLineStyle", int.class, double.class, int.class);
                setLineStyle.invoke(newMarker, 2, 0.8, 0xFF5555);

                Method setFillStyle = newMarker.getClass().getMethod("setFillStyle", double.class, int.class);
                setFillStyle.invoke(newMarker, 0.35, 0xFFAA00);
            }
        } catch (Throwable ex) {
            plugin.getLogger().log(Level.FINE, "Failed to update Dynmap territory for " + clan.getName(), ex);
        }
    }

    public void removeTerritory(Clan clan) {
        if (!enabled || markerSet == null || clan == null) return;
        try {
            String markerId = "clan_" + clan.getId().toString();
            Method findAreaMarkerMethod = markerSet.getClass().getMethod("findAreaMarker", String.class);
            Object existingMarker = findAreaMarkerMethod.invoke(markerSet, markerId);
            if (existingMarker != null) {
                Method deleteMarkerMethod = existingMarker.getClass().getMethod("deleteMarker");
                deleteMarkerMethod.invoke(existingMarker);
            }
        } catch (Throwable ignored) {
        }
    }

    public void cleanup() {
        if (!enabled || markerSet == null) return;
        try {
            Method deleteMarkerSetMethod = markerSet.getClass().getMethod("deleteMarkerSet");
            deleteMarkerSetMethod.invoke(markerSet);
        } catch (Throwable ignored) {
        }
    }

    public boolean isEnabled() {
        return enabled;
    }
}
