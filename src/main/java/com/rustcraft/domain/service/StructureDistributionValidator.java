package com.rustcraft.domain.service;

import com.rustcraft.domain.model.StructureType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class StructureDistributionValidator {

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
}
