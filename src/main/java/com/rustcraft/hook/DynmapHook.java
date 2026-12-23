package com.rustcraft.hook;

import com.rustcraft.RustCraftPlugin;
import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanWar;
import com.rustcraft.domain.model.StructureType;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.service.ResupplyService;
import com.rustcraft.storage.SqliteClanRepository;
import com.rustcraft.ui.Theme;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Locale;
import java.util.logging.Level;

/**
 * Decoupled Dynmap integration using safe reflection.
 * v1.1.0: Deterministic clan colors, war/expired styling, rich HTML popups,
 * Clan Chest point markers, and a separate toggleable layer for procedural structures.
 */
public class DynmapHook {
    private final RustCraftPlugin plugin;
    private boolean enabled = false;
    private Object markerApi;
    private Object markerSet;
    private Object structuresMarkerSet;

    public DynmapHook(RustCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void initialize() {
        if (!plugin.getConfigService().isDynmapEnabled()) {
            plugin.getLogger().info("[Dynmap] Disabled via config.yml.");
            return;
        }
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

            String layerName = plugin.getConfigService().getDynmapLayerName();
            this.markerSet = getOrCreateMarkerSet("rustcraft.territories", layerName);
            this.structuresMarkerSet = getOrCreateMarkerSet("rustcraft.structures", "Estructuras RustCraft+");

            this.enabled = (markerSet != null);
            if (enabled) {
                plugin.getLogger().info("[Dynmap] Successfully hooked into Dynmap! Clan territories & structures active.");
                refreshAll();
            }
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING, "[Dynmap] Could not initialize Dynmap hook: " + t.getMessage());
            this.enabled = false;
        }
    }

    private Object getOrCreateMarkerSet(String id, String label) throws Exception {
        Method getMarkerSetMethod = markerApi.getClass().getMethod("getMarkerSet", String.class);
        Object set = getMarkerSetMethod.invoke(markerApi, id);
        if (set == null) {
            Method createMarkerSetMethod = markerApi.getClass().getMethod(
                    "createMarkerSet", String.class, String.class, java.util.Set.class, boolean.class);
            set = createMarkerSetMethod.invoke(markerApi, id, label, null, false);
        }
        return set;
    }

    public void refreshAll() {
        if (!enabled || markerSet == null) return;
        Collection<Clan> clans = plugin.getClanService().getAllClans();
        for (Clan clan : clans) {
            updateTerritory(clan);
        }
        refreshStructures();
    }

    public void updateTerritory(Clan clan) {
        if (!enabled || markerSet == null || clan == null) return;
        Territory t = clan.getTerritory();
        if (t == null) return;

        try {
            String markerId = "clan_" + clan.getId();
            deleteAreaMarkerIfExists(markerId);
            deletePointMarkerIfExists(markerSet, "chest_" + clan.getId());

            double minX = t.getCenterX() - t.getRadius();
            double maxX = t.getCenterX() + t.getRadius();
            double minZ = t.getCenterZ() - t.getRadius();
            double maxZ = t.getCenterZ() + t.getRadius();

            double[] xPoints = new double[]{minX, maxX, maxX, minX};
            double[] zPoints = new double[]{minZ, minZ, maxZ, maxZ};

            long now = System.currentTimeMillis();
            boolean inWar = plugin.getWarService() != null && plugin.getWarService().getActiveWar(clan.getId()) != null;
            boolean protectedActive = clan.isProtectionActive(now);

            String popupHtml = buildClanPopupHtml(clan, inWar, protectedActive, now);

            Method createAreaMarkerMethod = markerSet.getClass().getMethod("createAreaMarker",
                    String.class, String.class, boolean.class, String.class, double[].class, double[].class, boolean.class);
            Object newMarker = createAreaMarkerMethod.invoke(markerSet, markerId, popupHtml, true, t.getWorld(), xPoints, zPoints, false);

            if (newMarker != null) {
                int clanRgb = Theme.clanColorRgb(clan.getTag());
                int lineColor;
                int lineWeight;
                double lineOpacity;
                int fillColor;
                double fillOpacity;

                if (inWar) {
                    lineColor = 0xB3261E; // War crimson border
                    lineWeight = 3;
                    lineOpacity = 0.95;
                    fillColor = clanRgb;
                    fillOpacity = plugin.getConfigService().getDynmapFillOpacity();
                } else if (!protectedActive) {
                    lineColor = 0x8A8D91; // Expired gray border
                    lineWeight = 2;
                    lineOpacity = 0.6;
                    fillColor = 0x8A8D91;
                    fillOpacity = 0.15;
                } else {
                    lineColor = clanRgb;
                    lineWeight = 2;
                    lineOpacity = 0.85;
                    fillColor = clanRgb;
                    fillOpacity = plugin.getConfigService().getDynmapFillOpacity();
                }

                Method setLineStyle = newMarker.getClass().getMethod("setLineStyle", int.class, double.class, int.class);
                setLineStyle.invoke(newMarker, lineWeight, lineOpacity, lineColor);

                Method setFillStyle = newMarker.getClass().getMethod("setFillStyle", double.class, int.class);
                setFillStyle.invoke(newMarker, fillOpacity, fillColor);
            }

            // Clan Chest point marker
            Object chestIcon = getMarkerIcon("chest");
            if (chestIcon != null) {
                Method createMarker = markerSet.getClass().getMethod("createMarker",
                        String.class, String.class, boolean.class, String.class,
                        double.class, double.class, double.class, chestIcon.getClass().getInterfaces()[0], boolean.class);
                createMarker.invoke(markerSet, "chest_" + clan.getId(),
                        "Cofre [" + clan.getTag() + "] " + clan.getName(), false,
                        t.getWorld(), t.getCenterX() + 0.5, (double) t.getCenterY(), t.getCenterZ() + 0.5,
                        chestIcon, false);
            }
        } catch (Throwable ex) {
            plugin.getLogger().log(Level.FINE, "Failed to update Dynmap territory for " + clan.getName(), ex);
        }
    }

    private String buildClanPopupHtml(Clan clan, boolean inWar, boolean protectedActive, long now) {
        String hex = Theme.clanColorHex(clan.getTag());
        String status;
        if (clan.isDragonEggProtected()) {
            status = "<span style='color:#B57EDC;font-weight:bold;'>🥚 Protección Indefinida</span>";
        } else if (protectedActive) {
            String rem = ResupplyService.formatRemainingTime(Math.max(0L, clan.getResupplyExpiresAt() - now));
            status = "<span style='color:#9BE15D;'>🛡 Protegido (" + rem + ")</span>";
        } else {
            status = "<span style='color:#B3261E;font-weight:bold;'>⚠ Mantenimiento Vencido</span>";
        }

        String warBadge = inWar ? "<br/><span style='color:#B3261E;font-weight:bold;'>⚔ EN GUERRA ACTIVA</span>" : "";
        String valueStr = plugin.getLocalizationService().formatMoney(clan.getCachedTerritoryValue());

        return "<div style='font-family:sans-serif;min-width:160px;'>"
                + "<b style='color:" + hex + ";'>[" + escapeHtml(clan.getTag()) + "]</b> "
                + "<b>" + escapeHtml(clan.getName()) + "</b><br/>"
                + "Nivel: <b>" + clan.getLevel() + "</b> · Miembros: <b>" + clan.getMemberCount() + "</b><br/>"
                + "Valor: <b>" + escapeHtml(valueStr) + "</b><br/>"
                + status + warBadge
                + "</div>";
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public void refreshStructures() {
        if (!enabled || structuresMarkerSet == null) return;
        if (!plugin.getConfigService().isDynmapShowStructures() || plugin.getStructureService() == null) return;
        for (SqliteClanRepository.StructureRecord rec : plugin.getStructureService().getGeneratedStructureRecords()) {
            addStructureMarker(rec);
        }
    }

    public void addStructureMarker(SqliteClanRepository.StructureRecord rec) {
        if (!enabled || structuresMarkerSet == null || rec == null) return;
        if (!plugin.getConfigService().isDynmapShowStructures()) return;
        try {
            String id = "struct_" + rec.world() + "_" + rec.chunkX() + "_" + rec.chunkZ();
            deletePointMarkerIfExists(structuresMarkerSet, id);

            Object icon = getMarkerIcon("compass");
            if (icon == null) icon = getMarkerIcon("pin");
            if (icon == null) return;

            String label = formatStructureName(rec.type());
            double bx = rec.chunkX() * 16.0 + 8.0;
            double bz = rec.chunkZ() * 16.0 + 8.0;

            Class<?> iconInterface = icon.getClass().getInterfaces().length > 0
                    ? icon.getClass().getInterfaces()[0]
                    : icon.getClass();
            Method createMarker = structuresMarkerSet.getClass().getMethod("createMarker",
                    String.class, String.class, boolean.class, String.class,
                    double.class, double.class, double.class, iconInterface, boolean.class);
            createMarker.invoke(structuresMarkerSet, id, "☢ " + label, false,
                    rec.world(), bx, 64.0, bz, icon, false);
        } catch (Throwable ignored) {}
    }

    private String formatStructureName(String typeName) {
        if (typeName == null) return "Structure";
        try {
            return StructureType.valueOf(typeName.toUpperCase(Locale.ROOT)).getDisplayName();
        } catch (IllegalArgumentException e) {
            return typeName;
        }
    }

    private Object getMarkerIcon(String iconName) {
        try {
            Method getIcon = markerApi.getClass().getMethod("getMarkerIcon", String.class);
            return getIcon.invoke(markerApi, iconName);
        } catch (Throwable t) {
            return null;
        }
    }

    private void deleteAreaMarkerIfExists(String markerId) throws Exception {
        Method findAreaMarkerMethod = markerSet.getClass().getMethod("findAreaMarker", String.class);
        Object existing = findAreaMarkerMethod.invoke(markerSet, markerId);
        if (existing != null) {
            existing.getClass().getMethod("deleteMarker").invoke(existing);
        }
    }

    private void deletePointMarkerIfExists(Object set, String markerId) throws Exception {
        Method findMarkerMethod = set.getClass().getMethod("findMarker", String.class);
        Object existing = findMarkerMethod.invoke(set, markerId);
        if (existing != null) {
            existing.getClass().getMethod("deleteMarker").invoke(existing);
        }
    }

    public void removeTerritory(Clan clan) {
        if (!enabled || markerSet == null || clan == null) return;
        try {
            deleteAreaMarkerIfExists("clan_" + clan.getId());
            deletePointMarkerIfExists(markerSet, "chest_" + clan.getId());
        } catch (Throwable ignored) {}
    }

    public void cleanup() {
        if (!enabled) return;
        try {
            if (markerSet != null) {
                markerSet.getClass().getMethod("deleteMarkerSet").invoke(markerSet);
            }
            if (structuresMarkerSet != null) {
                structuresMarkerSet.getClass().getMethod("deleteMarkerSet").invoke(structuresMarkerSet);
            }
        } catch (Throwable ignored) {}
    }

    public boolean isEnabled() {
        return enabled;
    }
}
