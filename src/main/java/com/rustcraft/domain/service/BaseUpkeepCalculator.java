package com.rustcraft.domain.service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Rust-style dynamic base upkeep calculator:
 * 1. Computes per-cycle material requirements based on actual built blocks (wood, stone, reinforced metal)
 *    and containers inside the clan territory, applying the clan's UPKEEP_EFFICIENCY discount.
 * 2. Calculates the FULL remaining protection duration covered by ALL materials currently stored
 *    inside the Clan Barrel (not just the next single cycle).
 *
 * Pure Java with zero Bukkit dependencies for deterministic unit testing.
 */
public final class BaseUpkeepCalculator {

    public record BaseFootprint(
            int woodBlocks,
            int stoneBlocks,
            int metalBlocks,
            int containers
    ) {
        public int totalBuildingBlocks() {
            return woodBlocks + stoneBlocks + metalBlocks;
        }
    }

    public record UpkeepCoverage(
            Map<String, Integer> costPerCycle,
            int fullCyclesCovered,
            long totalCoveredMillis,
            String limitingMaterial,
            Map<String, Integer> missingForOneCycle
    ) {}

    private BaseUpkeepCalculator() {}

    /**
     * Calculates per-cycle resource cost combining base minimum items + footprint scaling:
     * - Every 60 wood blocks -> +2 OAK_LOG
     * - Every 50 stone/brick blocks -> +2 COBBLESTONE
     * - Every 25 iron/metal/obsidian/fortified blocks -> +1 IRON_INGOT
     * - Every 4 containers (chests/barrels/shulkers) -> +1 IRON_INGOT and +2 OAK_LOG
     * Discount from UPKEEP_EFFICIENCY (0.0 .. 0.30) is applied while preserving a floor of 1.
     */
    public static Map<String, Integer> calculateCostPerCycle(
            Map<String, Integer> baseMinimums,
            BaseFootprint footprint,
            double discountRate
    ) {
        Map<String, Integer> raw = new LinkedHashMap<>();
        if (baseMinimums != null) {
            for (Map.Entry<String, Integer> e : baseMinimums.entrySet()) {
                if (e.getValue() > 0) {
                    raw.put(e.getKey().toUpperCase(), e.getValue());
                }
            }
        }
        if (raw.isEmpty()) {
            raw.put("IRON_INGOT", 5);
            raw.put("OAK_LOG", 16);
            raw.put("COBBLESTONE", 16);
        }

        if (footprint != null) {
            int extraWood = (footprint.woodBlocks() / 60) * 2 + (footprint.containers() / 4) * 2;
            int extraStone = (footprint.stoneBlocks() / 50) * 2;
            int extraIron = (footprint.metalBlocks() / 25) + (footprint.containers() / 4);

            if (extraWood > 0) raw.merge("OAK_LOG", extraWood, Integer::sum);
            if (extraStone > 0) raw.merge("COBBLESTONE", extraStone, Integer::sum);
            if (extraIron > 0) raw.merge("IRON_INGOT", extraIron, Integer::sum);
        }

        double safeDiscount = Math.max(0.0, Math.min(0.50, discountRate));
        Map<String, Integer> finalCosts = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : raw.entrySet()) {
            int discounted = (int) Math.ceil(e.getValue() * (1.0 - safeDiscount));
            finalCosts.put(e.getKey(), Math.max(1, discounted));
        }
        return Collections.unmodifiableMap(finalCosts);
    }

    /**
     * Calculates total continuous protection time covered by ALL materials currently in the Clan Barrel.
     * Supports fractional cycles beyond whole cycles (using the minimum ratio across required materials)
     * so adding more resources immediately increases the displayed protection duration smoothly.
     */
    public static UpkeepCoverage calculateCoverage(
            Map<String, Integer> costPerCycle,
            Map<String, Integer> barrelContents,
            long cycleSeconds
    ) {
        if (costPerCycle == null || costPerCycle.isEmpty()) {
            return new UpkeepCoverage(Collections.emptyMap(), 0, 0L, null, Collections.emptyMap());
        }

        Map<String, Integer> contents = barrelContents != null ? barrelContents : Collections.emptyMap();
        Map<String, Integer> missingForOne = new LinkedHashMap<>();

        double minCyclesRatio = Double.POSITIVE_INFINITY;
        int minFullCycles = Integer.MAX_VALUE;
        String limiting = null;

        for (Map.Entry<String, Integer> entry : costPerCycle.entrySet()) {
            String mat = entry.getKey();
            int cost = Math.max(1, entry.getValue());
            int have = Math.max(0, contents.getOrDefault(mat, 0));

            if (have < cost) {
                missingForOne.put(mat, cost - have);
            }

            int full = have / cost;
            double ratio = (double) have / cost;
            if (ratio < minCyclesRatio) {
                minCyclesRatio = ratio;
                limiting = mat;
            }
            if (full < minFullCycles) {
                minFullCycles = full;
            }
        }

        if (!Double.isFinite(minCyclesRatio) || minCyclesRatio <= 0.0) {
            minCyclesRatio = 0.0;
        }
        if (minFullCycles == Integer.MAX_VALUE) {
            minFullCycles = 0;
        }

        long totalCoveredMillis = Math.round(minCyclesRatio * cycleSeconds * 1000.0);
        return new UpkeepCoverage(
                costPerCycle,
                minFullCycles,
                Math.max(0L, totalCoveredMillis),
                limiting,
                Collections.unmodifiableMap(missingForOne)
        );
    }
}
