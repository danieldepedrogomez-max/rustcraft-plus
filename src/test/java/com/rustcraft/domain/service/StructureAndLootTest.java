package com.rustcraft.domain.service;

import com.rustcraft.domain.model.LootCrateTier;
import com.rustcraft.domain.model.LootEntry;
import com.rustcraft.domain.model.LootTable;
import com.rustcraft.domain.model.StructureType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;

class StructureAndLootTest {

    @Test
    @DisplayName("Structure probability validation identifies absurd and negative chances")
    void testValidateProbabilities() {
        Map<StructureType, Double> invalidChances = Map.of(
                StructureType.WATCHTOWER, 1.5, // > 1.0 absurd
                StructureType.BUNKER, -0.2, // negative
                StructureType.ABANDONED_CAMP, 0.4 // high sum
        );

        List<String> warnings = StructureDistributionValidator.validateProbabilities(invalidChances);
        assertThat(warnings).isNotEmpty();
        assertThat(warnings.stream().anyMatch(w -> w.contains("Probabilidad absurdamente alta"))).isTrue();
        assertThat(warnings.stream().anyMatch(w -> w.contains("Probabilidad negativa"))).isTrue();
    }

    @Test
    @DisplayName("Chunk separation ensures minimum spacing between generated structures")
    void testChunkSeparation() {
        int minDistance = 16;
        List<long[]> existingStructures = List.of(
                new long[]{0, 0},
                new long[]{50, 50}
        );

        // Chunk (5, 5) is too close to (0, 0) -> invalid
        assertThat(StructureDistributionValidator.isSeparationValid(5, 5, existingStructures, minDistance)).isFalse();

        // Chunk (15, 0) is dx = 15 < 16 -> invalid
        assertThat(StructureDistributionValidator.isSeparationValid(15, 0, existingStructures, minDistance)).isFalse();

        // Chunk (20, 20) is dx = 20 >= 16, dz = 20 >= 16 from (0,0) and dx=30, dz=30 from (50,50) -> valid
        assertThat(StructureDistributionValidator.isSeparationValid(20, 20, existingStructures, minDistance)).isTrue();
    }

    @Test
    @DisplayName("LootTable generates correct items within bounds")
    void testLootTableRolls() {
        LootTable table = new LootTable("AdvancedLoot", List.of(
                new LootEntry("DIAMOND", 1, 3, 1.0), // 100% chance
                new LootEntry("IRON_INGOT", 4, 8, 1.0) // 100% chance
        ), 2, 2);

        RandomGenerator rng = RandomGenerator.getDefault();
        Map<String, Integer> loot = table.generateLoot(rng);

        assertThat(loot).containsKey("DIAMOND");
        assertThat(loot.get("DIAMOND")).isBetween(1, 3);

        assertThat(loot).containsKey("IRON_INGOT");
        assertThat(loot.get("IRON_INGOT")).isBetween(4, 8);
    }

    @Test
    @DisplayName("Region limit enforces maximum structures per 32x32 chunk region including negative coordinates")
    void testRegionLimit() {
        List<long[]> existing = List.of(
                new long[]{0, 0},
                new long[]{15, 31},
                new long[]{-1, -1},   // Region (-1, -1) covers chunks -32..-1
                new long[]{-32, -32}  // Also in region (-1, -1)
        );

        // Region (0, 0) has 2 structures; maxPerRegion=2 -> false, maxPerRegion=3 -> true
        assertThat(StructureDistributionValidator.isWithinRegionLimit(31, 31, existing, 2)).isFalse();
        assertThat(StructureDistributionValidator.isWithinRegionLimit(31, 31, existing, 3)).isTrue();

        // Region (1, 0) starts at chunkX = 32 -> 0 structures -> true
        assertThat(StructureDistributionValidator.isWithinRegionLimit(32, 0, existing, 2)).isTrue();

        // Region (-1, -1) already has 2 structures -> false for maxPerRegion=2
        assertThat(StructureDistributionValidator.isWithinRegionLimit(-10, -20, existing, 2)).isFalse();

        // Region (-2, -1) starts at chunkX = -33 -> 0 structures -> true
        assertThat(StructureDistributionValidator.isWithinRegionLimit(-33, -1, existing, 2)).isTrue();
    }

    @Test
    @DisplayName("All 10 monument types and 4 loot crate tiers resolve cleanly including legacy ADVANCED mapping")
    void testMonumentsAndCrateTiers() {
        assertThat(StructureType.values()).hasSize(10);
        assertThat(LootCrateTier.values()).hasSize(4);
        assertThat(LootCrateTier.fromString("ADVANCED")).isEqualTo(LootCrateTier.MILITARY);
        assertThat(LootCrateTier.fromString("ELITE")).isEqualTo(LootCrateTier.ELITE);
        assertThat(LootCrateTier.fromString("MEDICAL")).isEqualTo(LootCrateTier.MEDICAL);
        assertThat(LootCrateTier.COMMON.requiresKeycard()).isFalse();
        assertThat(LootCrateTier.MEDICAL.requiresKeycard()).isFalse();
        assertThat(LootCrateTier.MILITARY.requiresKeycard()).isTrue();
        assertThat(LootCrateTier.ELITE.requiresKeycard()).isTrue();
    }
}
