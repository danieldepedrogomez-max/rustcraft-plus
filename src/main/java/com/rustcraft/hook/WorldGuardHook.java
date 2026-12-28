package com.rustcraft.hook;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Reflection-based WorldGuard 7.0.22+ (Paper 26.3) monument protection hook.
 * Automatically protects large monuments against building, breaking, explosions & griefing
 * while allowing PvP and loot crate opening.
 */
public class WorldGuardHook {
    private final JavaPlugin plugin;
    private final Logger logger;
    private boolean available = false;

    // Cached reflection handles for zero-lookup hot path in isInProtectedMonumentOrSpawn
    private Method wgGetInstance;
    private Method wgGetPlatform;
    private Method platformGetRegionContainer;
    private Method bukkitAdaptWorld;
    private Method containerGet;
    private Method bv3At;
    private Method regionManagerGetApplicable;
    private Method applicableGetRegions;
    private Method regionGetId;

    public WorldGuardHook(JavaPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
    }

    public boolean initialize() {
        if (!Bukkit.getPluginManager().isPluginEnabled("WorldGuard")) {
            this.available = false;
            return false;
        }
        try {
            Class<?> wgCls = Class.forName("com.sk89q.worldguard.WorldGuard");
            Class<?> platformCls = Class.forName("com.sk89q.worldguard.internal.platform.WorldGuardPlatform");
            Class<?> containerCls = Class.forName("com.sk89q.worldguard.protection.regions.RegionContainer");
            Class<?> bukkitAdapterCls = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Class<?> weWorldInterface = Class.forName("com.sk89q.worldedit.world.World");
            Class<?> bv3Cls = Class.forName("com.sk89q.worldedit.math.BlockVector3");
            Class<?> regionManagerCls = Class.forName("com.sk89q.worldguard.protection.managers.RegionManager");
            Class<?> applicableSetCls = Class.forName("com.sk89q.worldguard.protection.ApplicableRegionSet");
            Class<?> protectedRegionCls = Class.forName("com.sk89q.worldguard.protection.regions.ProtectedRegion");
            Class.forName("com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion");
            Class.forName("com.sk89q.worldguard.protection.flags.Flags");

            this.wgGetInstance = wgCls.getMethod("getInstance");
            this.wgGetPlatform = wgCls.getMethod("getPlatform");
            this.platformGetRegionContainer = platformCls.getMethod("getRegionContainer");
            this.bukkitAdaptWorld = bukkitAdapterCls.getMethod("adapt", World.class);
            this.containerGet = containerCls.getMethod("get", weWorldInterface);
            this.bv3At = bv3Cls.getMethod("at", int.class, int.class, int.class);
            this.regionManagerGetApplicable = regionManagerCls.getMethod("getApplicableRegions", bv3Cls);
            this.applicableGetRegions = applicableSetCls.getMethod("getRegions");
            this.regionGetId = protectedRegionCls.getMethod("getId");

            this.available = true;
            return true;
        } catch (Throwable t) {
            logger.log(Level.WARNING, "[WorldGuard] Incompatible WorldGuard API detected.", t);
            this.available = false;
            return false;
        }
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * Creates or updates a WorldGuard cuboid region for a monument:
     * - DENY: build, block-break, block-place, tnt, creeper-explosion, other-explosion,
     *         wither-damage, fire-spread, lava-fire, lighter, pistons, water-flow, lava-flow, enderman-grief
     * - ALLOW: pvp, chest-access, use, interact
     */
    public boolean createMonumentRegion(World world, String regionId, WorldEditHook.PasteBounds bounds, String displayName) {
        if (!available || world == null || regionId == null || bounds == null) return false;
        try {
            Object regionManager = getRegionManager(world);
            if (regionManager == null) return false;

            Class<?> bv3Cls = Class.forName("com.sk89q.worldedit.math.BlockVector3");
            Method at = bv3Cls.getMethod("at", int.class, int.class, int.class);
            int padH = 2;
            int minY = Math.max(world.getMinHeight(), bounds.minY() - 4);
            int maxY = Math.min(world.getMaxHeight() - 1, bounds.maxY() + 12);
            Object minV = at.invoke(null, bounds.minX() - padH, minY, bounds.minZ() - padH);
            Object maxV = at.invoke(null, bounds.maxX() + padH, maxY, bounds.maxZ() + padH);

            Class<?> cuboidCls = Class.forName("com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion");
            Object region = cuboidCls.getConstructor(String.class, bv3Cls, bv3Cls).newInstance(regionId, minV, maxV);

            Class<?> protectedRegionCls = Class.forName("com.sk89q.worldguard.protection.regions.ProtectedRegion");
            protectedRegionCls.getMethod("setPriority", int.class).invoke(region, 5);

            Class<?> flagsCls = Class.forName("com.sk89q.worldguard.protection.flags.Flags");
            Class<?> stateCls = Class.forName("com.sk89q.worldguard.protection.flags.StateFlag$State");
            Object allow = Enum.valueOf((Class<Enum>) stateCls, "ALLOW");
            Object deny = Enum.valueOf((Class<Enum>) stateCls, "DENY");
            Class<?> flagInterface = Class.forName("com.sk89q.worldguard.protection.flags.Flag");
            Method setFlag = protectedRegionCls.getMethod("setFlag", flagInterface, Object.class);

            String[] denyFlags = {
                    "BUILD", "BLOCK_BREAK", "BLOCK_PLACE", "TNT",
                    "CREEPER_EXPLOSION", "OTHER_EXPLOSION", "WITHER_DAMAGE",
                    "FIRE_SPREAD", "LAVA_FIRE", "LIGHTER", "PISTONS",
                    "WATER_FLOW", "LAVA_FLOW", "ENDER_BUILD"
            };
            for (String f : denyFlags) {
                setFlagSafe(flagsCls, setFlag, region, f, deny);
            }

            String[] allowFlags = {"PVP", "CHEST_ACCESS", "USE", "INTERACT"};
            for (String f : allowFlags) {
                setFlagSafe(flagsCls, setFlag, region, f, allow);
            }

            if (displayName != null && !displayName.isBlank()) {
                setFlagSafe(flagsCls, setFlag, region, "GREET_MESSAGE",
                        "&8[&6MONUMENTO&8] &7Has entrado en &e" + displayName + "&7. &cPvP activo &7· &aCofres abiertos");
                setFlagSafe(flagsCls, setFlag, region, "FAREWELL_MESSAGE",
                        "&8[&6MONUMENTO&8] &7Has salido de &e" + displayName + "&7.");
            }

            Class<?> regionManagerCls = Class.forName("com.sk89q.worldguard.protection.managers.RegionManager");
            regionManagerCls.getMethod("addRegion", protectedRegionCls).invoke(regionManager, region);
            regionManagerCls.getMethod("saveChanges").invoke(regionManager);
            logger.info("[WorldGuard] Protected monument region '" + regionId + "' in world '" + world.getName() + "'.");
            return true;
        } catch (Throwable t) {
            logger.log(Level.WARNING, "[WorldGuard] Failed to create region " + regionId, t);
            return false;
        }
    }

    public boolean removeRegion(World world, String regionId) {
        if (!available || world == null || regionId == null || regionId.isBlank()) return false;
        try {
            Object regionManager = getRegionManager(world);
            if (regionManager == null) return false;
            Class<?> regionManagerCls = Class.forName("com.sk89q.worldguard.protection.managers.RegionManager");
            Method hasRegion = regionManagerCls.getMethod("hasRegion", String.class);
            if (Boolean.TRUE.equals(hasRegion.invoke(regionManager, regionId))) {
                regionManagerCls.getMethod("removeRegion", String.class).invoke(regionManager, regionId);
                regionManagerCls.getMethod("saveChanges").invoke(regionManager);
                return true;
            }
            return false;
        } catch (Throwable t) {
            logger.log(Level.WARNING, "[WorldGuard] Failed to remove region " + regionId, t);
            return false;
        }
    }

    /**
     * Returns true if the location overlaps any WorldGuard region prefixed with "rc_monument_" or "spawn".
     */
    public boolean isInProtectedMonumentOrSpawn(Location loc) {
        if (!available || loc == null || loc.getWorld() == null) return false;
        try {
            Object regionManager = getRegionManager(loc.getWorld());
            if (regionManager == null) return false;
            Object vec = bv3At.invoke(null, loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
            Object applicable = regionManagerGetApplicable.invoke(regionManager, vec);
            Iterable<?> regions = (Iterable<?>) applicableGetRegions.invoke(applicable);
            for (Object r : regions) {
                String id = (String) regionGetId.invoke(r);
                if (id != null && (id.startsWith("rc_monument_") || id.equalsIgnoreCase("spawn"))) {
                    return true;
                }
            }
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    private Object getRegionManager(World world) throws Exception {
        Object wg = wgGetInstance.invoke(null);
        Object platform = wgGetPlatform.invoke(wg);
        Object container = platformGetRegionContainer.invoke(platform);
        Object weWorld = bukkitAdaptWorld.invoke(null, world);
        return containerGet.invoke(container, weWorld);
    }

    private void setFlagSafe(Class<?> flagsCls, Method setFlag, Object region, String fieldName, Object value) {
        try {
            Object flag = flagsCls.getField(fieldName).get(null);
            if (flag != null) {
                setFlag.invoke(region, flag, value);
            }
        } catch (Throwable ignored) {}
    }
}
