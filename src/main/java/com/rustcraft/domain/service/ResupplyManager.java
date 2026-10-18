package com.rustcraft.domain.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;

import java.util.*;

public class ResupplyManager {
    private final Map<String, Integer> requiredItems;
    private final long cycleDurationMillis;
    private final boolean requireActivityPreviousCycle;

    public ResupplyManager(Map<String, Integer> requiredItems, long cycleDurationSeconds, boolean requireActivityPreviousCycle) {
        this.requiredItems = requiredItems != null ? Collections.unmodifiableMap(requiredItems) : Collections.emptyMap();
        this.cycleDurationMillis = cycleDurationSeconds * 1000L;
        this.requireActivityPreviousCycle = requireActivityPreviousCycle;
    }

    public Map<String, Integer> getRequiredItems() {
        return requiredItems;
    }

    public long getCycleDurationMillis() {
        return cycleDurationMillis;
    }

    /**
     * Checks if any clan member was active during the previous cycle.
     */
    public boolean wasAnyMemberActiveInPreviousCycle(Clan clan, long currentTimeMillis) {
        if (!requireActivityPreviousCycle) {
            return true;
        }
        long threshold = currentTimeMillis - cycleDurationMillis;
        for (ClanMember member : clan.getMembers().values()) {
            if (member.getLastSeen() >= threshold) {
                return true;
            }
        }
        return false;
    }

    /**
     * Calculates the missing items given current contents.
     * Returns a map of MaterialName -> MissingCount.
     */
    public Map<String, Integer> calculateMissingItems(Map<String, Integer> currentItems) {
        Map<String, Integer> missing = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : requiredItems.entrySet()) {
            String mat = entry.getKey();
            int required = entry.getValue();
            int available = currentItems.getOrDefault(mat, 0);
            int diff = Math.max(0, required - available);
            if (diff > 0) {
                missing.put(mat, diff);
            }
        }
        return missing;
    }

    public boolean hasSufficientResources(Map<String, Integer> currentItems) {
        return calculateMissingItems(currentItems).isEmpty();
    }

    /**
     * Processes a cycle tick for a clan:
     * - Returns ResupplyStatus: EXTENDED, EXEMPT_INACTIVE, or EXPIRED.
     */
    public ResupplyCycleResult processCycle(Clan clan, Map<String, Integer> chestContents, long currentTimeMillis) {
        boolean active = wasAnyMemberActiveInPreviousCycle(clan, currentTimeMillis);

        if (!active) {
            // Clan was completely inactive during the previous cycle -> exempt from resource drain
            return new ResupplyCycleResult(ResupplyStatus.EXEMPT_INACTIVE, Collections.emptyMap());
        }

        if (hasSufficientResources(chestContents)) {
            long newExpiry = Math.max(currentTimeMillis, clan.getResupplyExpiresAt()) + cycleDurationMillis;
            clan.setResupplyExpiresAt(newExpiry);
            return new ResupplyCycleResult(ResupplyStatus.EXTENDED, requiredItems);
        } else {
            // Missing supplies -> protection expires
            Map<String, Integer> missing = calculateMissingItems(chestContents);
            clan.setResupplyExpiresAt(currentTimeMillis);
            return new ResupplyCycleResult(ResupplyStatus.EXPIRED, missing);
        }
    }

    public enum ResupplyStatus {
        EXTENDED,
        EXEMPT_INACTIVE,
        EXPIRED
    }

    public record ResupplyCycleResult(ResupplyStatus status, Map<String, Integer> itemsDetail) {}
}
