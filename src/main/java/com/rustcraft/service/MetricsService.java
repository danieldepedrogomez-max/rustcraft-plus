package com.rustcraft.service;

import com.rustcraft.RustCraftPlugin;
import com.rustcraft.domain.model.Clan;

/**
 * Local runtime diagnostics & server health stats for RustCraft+ (/rustcraft stats).
 * Zero external network calls (honest local telemetry suited for Debian VM & Raspberry Pi 4).
 */
public class MetricsService {
    public record RuntimeStats(
            long uptimeSeconds,
            int clanCount,
            int totalMembers,
            int activeWars,
            int locksCount,
            int landminesCount,
            int bountiesCount,
            int structuresCount,
            int worldEditSchematics,
            long usedMemoryMb,
            long maxMemoryMb
    ) {}

    private final RustCraftPlugin plugin;
    private final boolean enabled;
    private final long startedAtMillis = System.currentTimeMillis();

    public MetricsService(RustCraftPlugin plugin, ConfigService configService) {
        this.plugin = plugin;
        this.enabled = plugin.getConfig().getBoolean("metrics.enabled", false);
    }

    public void start() {
        if (enabled) {
            RuntimeStats snap = captureSnapshot();
            plugin.getLogger().info("[Diagnostics] Local stats enabled — Clans: " + snap.clanCount()
                    + ", Locks: " + snap.locksCount() + ", Landmines: " + snap.landminesCount()
                    + ", Structures: " + snap.structuresCount() + ", RAM: " + snap.usedMemoryMb() + "/" + snap.maxMemoryMb() + " MB.");
        }
    }

    public RuntimeStats captureSnapshot() {
        int clans = 0;
        int members = 0;
        if (plugin.getClanService() != null) {
            for (Clan c : plugin.getClanService().getAllClans()) {
                clans++;
                members += c.getMemberCount();
            }
        }
        int wars = plugin.getWarService() != null ? plugin.getWarService().getActiveWars().size() : 0;
        int locks = plugin.getLockService() != null ? plugin.getLockService().getAllLocks().size() : 0;
        int mines = plugin.getLandmineService() != null ? plugin.getLandmineService().getActiveMines().size() : 0;
        int bounties = plugin.getEconomyService() != null ? plugin.getEconomyService().getActiveBountyCount() : 0;
        int structs = plugin.getStructureService() != null ? plugin.getStructureService().getGeneratedStructureRecords().size() : 0;
        int schems = plugin.getWorldEditHook() != null ? plugin.getWorldEditHook().countInstalledSchematics() : 0;

        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        long maxMb = rt.maxMemory() / (1024L * 1024L);
        long uptimeSec = Math.max(0L, (System.currentTimeMillis() - startedAtMillis) / 1000L);

        return new RuntimeStats(uptimeSec, clans, members, wars, locks, mines, bounties, structs, schems, usedMb, maxMb);
    }

    public boolean isEnabled() {
        return enabled;
    }
}
