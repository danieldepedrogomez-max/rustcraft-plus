package com.rustcraft.ui;

import com.rustcraft.domain.model.Territory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spatial chunk-bucket index for O(1) territory lookups on PlayerMoveEvent and protection checks.
 * Thread-safe for concurrent reads and synchronized rebuilds/mutations.
 */
public class TerritoryIndex {
    // worldLower -> chunkKey -> list of territories overlapping that chunk
    private final Map<String, Map<Long, List<Territory>>> index = new ConcurrentHashMap<>();

    public static long chunkKey(int chunkX, int chunkZ) {
        return (((long) chunkX) << 32) | (chunkZ & 0xFFFFFFFFL);
    }

    public synchronized void clear() {
        index.clear();
    }

    public synchronized void rebuild(Collection<Territory> territories) {
        index.clear();
        if (territories == null) return;
        for (Territory t : territories) {
            add(t);
        }
    }

    public synchronized void add(Territory territory) {
        if (territory == null) return;
        String worldKey = territory.getWorld().toLowerCase(Locale.ROOT);
        Map<Long, List<Territory>> worldMap = index.computeIfAbsent(worldKey, k -> new ConcurrentHashMap<>());

        int minChunkX = Math.floorDiv(territory.getCenterX() - territory.getRadius(), 16);
        int maxChunkX = Math.floorDiv(territory.getCenterX() + territory.getRadius(), 16);
        int minChunkZ = Math.floorDiv(territory.getCenterZ() - territory.getRadius(), 16);
        int maxChunkZ = Math.floorDiv(territory.getCenterZ() + territory.getRadius(), 16);

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                long key = chunkKey(cx, cz);
                worldMap.compute(key, (k, existing) -> {
                    List<Territory> next = (existing == null) ? new ArrayList<>(1) : new ArrayList<>(existing);
                    next.removeIf(old -> old.getClanId().equals(territory.getClanId()));
                    next.add(territory);
                    return Collections.unmodifiableList(next);
                });
            }
        }
    }

    public synchronized void removeByClanId(UUID clanId) {
        if (clanId == null) return;
        for (Map<Long, List<Territory>> worldMap : index.values()) {
            Iterator<Map.Entry<Long, List<Territory>>> it = worldMap.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Long, List<Territory>> entry = it.next();
                List<Territory> list = entry.getValue();
                boolean found = false;
                for (Territory t : list) {
                    if (t.getClanId().equals(clanId)) {
                        found = true;
                        break;
                    }
                }
                if (found) {
                    List<Territory> remaining = new ArrayList<>(list.size());
                    for (Territory t : list) {
                        if (!t.getClanId().equals(clanId)) {
                            remaining.add(t);
                        }
                    }
                    if (remaining.isEmpty()) {
                        it.remove();
                    } else {
                        entry.setValue(Collections.unmodifiableList(remaining));
                    }
                }
            }
        }
    }

    public Territory findAt(String world, int blockX, int blockY, int blockZ) {
        if (world == null) return null;
        Map<Long, List<Territory>> worldMap = index.get(world.toLowerCase(Locale.ROOT));
        if (worldMap == null) return null;

        long key = chunkKey(Math.floorDiv(blockX, 16), Math.floorDiv(blockZ, 16));
        List<Territory> candidates = worldMap.get(key);
        if (candidates == null || candidates.isEmpty()) return null;

        Territory best = null;
        int bestDist = Integer.MAX_VALUE;
        for (Territory t : candidates) {
            if (!t.contains(world, blockX, blockY, blockZ)) continue;
            int dist = Math.max(Math.abs(t.getCenterX() - blockX), Math.abs(t.getCenterZ() - blockZ));
            if (best == null
                    || dist < bestDist
                    || (dist == bestDist && t.getClanId().compareTo(best.getClanId()) < 0)) {
                best = t;
                bestDist = dist;
            }
        }
        return best;
    }
}
