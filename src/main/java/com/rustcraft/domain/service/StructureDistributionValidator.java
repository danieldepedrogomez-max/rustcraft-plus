package com.rustcraft.domain.service;

import com.rustcraft.domain.model.StructureType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class StructureDistributionValidator {

    public record TerrainEval(boolean valid, int baseY, int minY, int maxY, int slope, String reason) {}

    public enum RoadSegmentMode { ROAD, BRIDGE, TUNNEL }

    public record RoadProfilePoint(int x, int z, int groundY, int roadY, RoadSegmentMode mode) {}

    /**
     * Pure longitudinal road profile solver (zero Bukkit dependencies):
     * - Expands and flattens water spans into continuous bridges at max(64, maxWaterY + 2) with zero height gaps.
     * - Smooths terrain elevation with a grade-limited forward/backward pass so highways never climb sheer cliffs.
     * - Marks segments as TUNNEL whenever natural terrain rises >= 4 blocks above the smoothed road grade.
     */
    public static List<RoadProfilePoint> computeRoadElevationProfile(int[] xs, int[] zs, int[] groundYs, boolean[] isWater) {
        int n = xs.length;
        if (n == 0) return List.of();

        int[] targetY = new int[n];
        boolean[] bridgeMask = new boolean[n];

        for (int i = 0; i < n; i++) {
            if (isWater[i]) {
                bridgeMask[i] = true;
                if (i > 0) bridgeMask[i - 1] = true;
                if (i + 1 < n) bridgeMask[i + 1] = true;
            }
        }

        int i = 0;
        while (i < n) {
            if (!bridgeMask[i]) {
                targetY[i] = groundYs[i];
                i++;
                continue;
            }
            int start = i;
            int maxWaterY = 62;
            while (i < n && bridgeMask[i]) {
                if (isWater[i]) {
                    maxWaterY = Math.max(maxWaterY, groundYs[i]);
                }
                i++;
            }
            int end = i - 1;
            int leftShoreY = start > 0 ? groundYs[start - 1] : maxWaterY + 2;
            int rightShoreY = (end + 1 < n) ? groundYs[end + 1] : maxWaterY + 2;
            // Clamp bridge deck to river/sea level (64..68) so it never spikes into a sky viaduct
            int deckY = Math.min(68, Math.max(64, maxWaterY + 2));
            int shoreMin = Math.min(leftShoreY, rightShoreY);
            if (shoreMin > deckY && shoreMin <= 68) {
                deckY = shoreMin;
            }
            for (int k = start; k <= end; k++) {
                targetY[k] = deckY;
            }
        }

        double[] smoothY = new double[n];
        int window = 18;
        for (int k = 0; k < n; k++) {
            if (bridgeMask[k]) {
                smoothY[k] = targetY[k];
                continue;
            }
            int edgeDist = Math.min(k, n - 1 - k);
            if (edgeDist < 6) {
                smoothY[k] = targetY[k];
                continue;
            }
            int w = Math.min(window, edgeDist);
            double sum = 0.0;
            int cnt = 0;
            for (int j = k - w; j <= k + w; j++) {
                sum += targetY[j];
                cnt++;
            }
            smoothY[k] = Math.min(targetY[k], sum / cnt);
        }

        double maxGradePerStep = 0.28;
        double[] graded = new double[n];
        System.arraycopy(smoothY, 0, graded, 0, n);
        for (int k = 1; k < n; k++) {
            if (bridgeMask[k]) continue;
            graded[k] = Math.max(graded[k - 1] - maxGradePerStep, Math.min(graded[k - 1] + maxGradePerStep, graded[k]));
        }
        for (int k = n - 2; k >= 0; k--) {
            if (bridgeMask[k]) continue;
            graded[k] = Math.max(graded[k + 1] - maxGradePerStep, Math.min(graded[k + 1] + maxGradePerStep, graded[k]));
        }

        int[] finalY = new int[n];
        RoadSegmentMode[] modes = new RoadSegmentMode[n];
        for (int k = 0; k < n; k++) {
            finalY[k] = bridgeMask[k] ? targetY[k] : (int) Math.round(graded[k]);
            if (bridgeMask[k]) {
                modes[k] = RoadSegmentMode.BRIDGE;
            } else if (groundYs[k] >= finalY[k] + 4) {
                modes[k] = RoadSegmentMode.TUNNEL;
            } else {
                modes[k] = RoadSegmentMode.ROAD;
            }
        }

        for (int k = 1; k < n - 1; k++) {
            if (modes[k] == RoadSegmentMode.ROAD
                    && modes[k - 1] == RoadSegmentMode.TUNNEL
                    && (modes[k + 1] == RoadSegmentMode.TUNNEL || (k + 2 < n && modes[k + 2] == RoadSegmentMode.TUNNEL))) {
                modes[k] = RoadSegmentMode.TUNNEL;
            }
        }

        List<RoadProfilePoint> profile = new ArrayList<>(n);
        for (int k = 0; k < n; k++) {
            profile.add(new RoadProfilePoint(xs[k], zs[k], groundYs[k], finalY[k], modes[k]));
        }
        return profile;
    }

    /**
     * Validates configured structure probabilities.
     * Returns a list of warning messages if values are invalid or dangerous.
     */
    public static List<String> validateProbabilities(Map<StructureType, Double> chances) {
        List<String> warnings = new ArrayList<>();
        double totalChance = 0.0;

        for (Map.Entry<StructureType, Double> entry : chances.entrySet()) {
            double c = entry.getValue();
            if (c < 0.0) {
                warnings.add("Probabilidad negativa para estructura " + entry.getKey().name() + ": " + c + ". Se ajustará a 0.");
            } else if (c > 1.0) {
                warnings.add("Probabilidad absurdamente alta (> 100%) para estructura " + entry.getKey().name() + ": " + c + ". Se ajustará a 1.0.");
            }
            totalChance += Math.max(0.0, Math.min(1.0, c));
        }

        if (totalChance > 0.5) {
            warnings.add("La suma de probabilidades de estructuras (" + String.format("%.2f", totalChance) + ") es muy alta (> 50%). Puede generar estructuras excesivas y saturar la RAM.");
        }

        return warnings;
    }

    /**
     * Checks if a new chunk (chunkX, chunkZ) is sufficiently separated from existing structure chunks.
     */
    public static boolean isSeparationValid(int newChunkX, int newChunkZ, Iterable<long[]> existingStructureChunks, int minDistanceChunks) {
        for (long[] coords : existingStructureChunks) {
            int cx = (int) coords[0];
            int cz = (int) coords[1];
            int dx = Math.abs(newChunkX - cx);
            int dz = Math.abs(newChunkZ - cz);
            if (dx < minDistanceChunks && dz < minDistanceChunks) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks Euclidean 2D block separation between a candidate (x, z) and existing block coordinates.
     */
    public static boolean isBlockSeparationValid(int x, int z, Iterable<int[]> existingBlockCoords, int minDistanceBlocks) {
        if (minDistanceBlocks <= 0) return true;
        long minSq = (long) minDistanceBlocks * minDistanceBlocks;
        for (int[] coords : existingBlockCoords) {
            long dx = (long) x - coords[0];
            long dz = (long) z - coords[1];
            if (dx * dx + dz * dz < minSq) {
                return false;
            }
        }
        return true;
    }

    /**
     * Computes exact 2D Euclidean distance from point (x, z) to an axis-aligned bounding box [minX..maxX, minZ..maxZ].
     * Returns 0.0 when the point is inside or on the border of the box.
     */
    public static double distanceToBox2D(int x, int z, int minX, int maxX, int minZ, int maxZ) {
        int loX = Math.min(minX, maxX);
        int hiX = Math.max(minX, maxX);
        int loZ = Math.min(minZ, maxZ);
        int hiZ = Math.max(minZ, maxZ);
        double dx = (x < loX) ? (loX - x) : (x > hiX ? (x - hiX) : 0.0);
        double dz = (z < loZ) ? (loZ - z) : (z > hiZ ? (z - hiZ) : 0.0);
        return Math.hypot(dx, dz);
    }

    /**
     * Checks if the 32x32 chunk region (Anvil .mca region) has not exceeded maxStructuresPerRegion.
     */
    public static boolean isWithinRegionLimit(int newChunkX, int newChunkZ, Iterable<long[]> existingStructureChunks, int maxPerRegion) {
        if (maxPerRegion <= 0) return false;
        int targetRegionX = newChunkX >> 5;
        int targetRegionZ = newChunkZ >> 5;
        int count = 0;

        for (long[] coords : existingStructureChunks) {
            int rx = ((int) coords[0]) >> 5;
            int rz = ((int) coords[1]) >> 5;
            if (rx == targetRegionX && rz == targetRegionZ) {
                count++;
                if (count >= maxPerRegion) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Checks whether a block coordinate (blockX, blockZ) is at least exclusionRadiusBlocks
     * away (Euclidean 2D distance) from the spawn center (spawnX, spawnZ).
     */
    public static boolean isOutsideSpawnExclusion(int blockX, int blockZ, int spawnX, int spawnZ, int exclusionRadiusBlocks) {
        if (exclusionRadiusBlocks <= 0) return true;
        long dx = (long) blockX - spawnX;
        long dz = (long) blockZ - spawnZ;
        long r = exclusionRadiusBlocks;
        return (dx * dx + dz * dz) >= (r * r);
    }

    /**
     * Checks that a rectangular footprint centered at (x, z) fits inside the square world border with safety margin.
     */
    public static boolean isWithinWorldBorder(int x, int z, int halfFootprintX, int halfFootprintZ,
                                              int borderCenterX, int borderCenterZ, int borderRadius, int margin) {
        if (borderRadius <= 0) return true;
        int limitX = borderRadius - Math.max(0, halfFootprintX) - Math.max(0, margin);
        int limitZ = borderRadius - Math.max(0, halfFootprintZ) - Math.max(0, margin);
        if (limitX <= 0 || limitZ <= 0) return false;
        return Math.abs(x - borderCenterX) <= limitX && Math.abs(z - borderCenterZ) <= limitZ;
    }

    /**
     * Evaluates sampled terrain surface heights across a structure footprint.
     * Uses the median height as baseY so structures neither float nor sink into slopes.
     */
    public static TerrainEval evaluateTerrainHeights(int[] heights, int maxSlope) {
        if (heights == null || heights.length == 0) {
            return new TerrainEval(false, 64, 64, 64, 999, "empty-samples");
        }
        int[] sorted = Arrays.copyOf(heights, heights.length);
        Arrays.sort(sorted);
        int minY = sorted[0];
        int maxY = sorted[sorted.length - 1];
        int slope = maxY - minY;
        int medianY = sorted[sorted.length / 2];
        if (slope > Math.max(0, maxSlope)) {
            return new TerrainEval(false, medianY, minY, maxY, slope, "slope-too-steep:" + slope);
        }
        return new TerrainEval(true, medianY, minY, maxY, slope, "ok");
    }

    /**
     * Computes radial loot/difficulty multiplier based on 2D distance from spawn.
     * Ring 1 (< ring1Radius): mult1 (e.g. 1.0)
     * Ring 2 (< ring2Radius): mult2 (e.g. 1.25)
     * Ring 3 (>= ring2Radius): mult3 (e.g. 1.50)
     */
    public static double computeDistanceLootMultiplier(int x, int z, int spawnX, int spawnZ,
                                                       int ring1Radius, int ring2Radius,
                                                       double mult1, double mult2, double mult3) {
        double dist = Math.hypot((double) x - spawnX, (double) z - spawnZ);
        if (dist < ring1Radius) return mult1;
        if (dist < ring2Radius) return mult2;
        return mult3;
    }

    /**
     * Resolves loot crate tier from a glazed terracotta marker block name.
     */
    public static com.rustcraft.domain.model.LootCrateTier tierFromMarkerMaterialName(String materialName) {
        if (materialName == null) return null;
        return switch (materialName.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "LIME_GLAZED_TERRACOTTA" -> com.rustcraft.domain.model.LootCrateTier.COMMON;
            case "PINK_GLAZED_TERRACOTTA" -> com.rustcraft.domain.model.LootCrateTier.MEDICAL;
            case "ORANGE_GLAZED_TERRACOTTA" -> com.rustcraft.domain.model.LootCrateTier.MILITARY;
            case "MAGENTA_GLAZED_TERRACOTTA" -> com.rustcraft.domain.model.LootCrateTier.ELITE;
            default -> null;
        };
    }

    /**
     * Parses a loot marker sign line like [LOOT:MILITARY].
     */
    public static com.rustcraft.domain.model.LootCrateTier parseLootSignTag(String rawLine) {
        if (rawLine == null) return null;
        String up = rawLine.trim().toUpperCase(java.util.Locale.ROOT);
        if (!up.startsWith("[LOOT:") || !up.endsWith("]")) return null;
        String tierStr = up.substring(6, up.length() - 1).trim();
        return switch (tierStr) {
            case "COMMON" -> com.rustcraft.domain.model.LootCrateTier.COMMON;
            case "MEDICAL" -> com.rustcraft.domain.model.LootCrateTier.MEDICAL;
            case "MILITARY", "ADVANCED" -> com.rustcraft.domain.model.LootCrateTier.MILITARY;
            case "ELITE" -> com.rustcraft.domain.model.LootCrateTier.ELITE;
            default -> null;
        };
    }

    /**
     * Clockwise 90-degree step rotation around +Y matching WorldEdit AffineTransform.rotateY(-deg).
     */
    public static int[] rotateXZ(int x, int z, int clockwiseDegrees) {
        int m = ((clockwiseDegrees % 360) + 360) % 360;
        int rot = (m >= 315 || m < 45) ? 0 : (m < 135 ? 90 : (m < 225 ? 180 : 270));
        return switch (rot) {
            case 90 -> new int[]{-z, x};
            case 180 -> new int[]{-x, -z};
            case 270 -> new int[]{z, -x};
            default -> new int[]{x, z};
        };
    }

    /**
     * Picks how many barrels in a small structure receive active loot this refill cycle.
     * Weighted so 1-2 crates is most common and 3 is rare, clamped to [1, min(maxActive, poolSize)].
     */
    public static int rollSmallActiveCrateCount(int poolSize, int maxActive,
                                                double w1, double w2, double w3,
                                                java.util.random.RandomGenerator rng) {
        if (poolSize <= 0) return 0;
        int cap = Math.max(1, Math.min(Math.min(3, Math.max(1, maxActive)), poolSize));
        if (cap == 1) return 1;

        double p1 = Math.max(0.0, w1);
        double p2 = Math.max(0.0, w2);
        double p3 = (cap >= 3) ? Math.max(0.0, w3) : 0.0;
        double sum = p1 + p2 + p3;
        if (sum <= 0.0) return 1;

        double r = rng.nextDouble() * sum;
        if (r < p1) return 1;
        if (r < p1 + p2) return 2;
        return 3;
    }

    /**
     * Rolls a random loot tier for an active barrel inside a small structure.
     * Strictly capped at MILITARY (ELITE is NEVER rolled in small structures).
     */
    public static com.rustcraft.domain.model.LootCrateTier rollSmallCrateTier(
            double commonWeight, double medicalWeight, double militaryWeight,
            java.util.random.RandomGenerator rng) {
        double c = Math.max(0.0, commonWeight);
        double m = Math.max(0.0, medicalWeight);
        double mil = Math.max(0.0, militaryWeight);
        double sum = c + m + mil;
        if (sum <= 0.0) return com.rustcraft.domain.model.LootCrateTier.COMMON;

        double r = rng.nextDouble() * sum;
        if (r < c) return com.rustcraft.domain.model.LootCrateTier.COMMON;
        if (r < c + m) return com.rustcraft.domain.model.LootCrateTier.MEDICAL;
        return com.rustcraft.domain.model.LootCrateTier.MILITARY;
    }
}
