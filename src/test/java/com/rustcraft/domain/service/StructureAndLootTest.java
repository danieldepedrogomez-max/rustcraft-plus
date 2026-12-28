package com.rustcraft.domain.service;

import com.rustcraft.domain.model.LootCrateTier;
import com.rustcraft.domain.model.LootEntry;
import com.rustcraft.domain.model.LootTable;
import com.rustcraft.domain.model.StructureCategory;
import com.rustcraft.domain.model.StructureType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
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
                StructureType.GAS_STATION, -0.2, // negative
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

        assertThat(StructureDistributionValidator.isSeparationValid(5, 5, existingStructures, minDistance)).isFalse();
        assertThat(StructureDistributionValidator.isSeparationValid(15, 0, existingStructures, minDistance)).isFalse();
        assertThat(StructureDistributionValidator.isSeparationValid(20, 20, existingStructures, minDistance)).isTrue();
    }

    @Test
    @DisplayName("Euclidean block separation and world border validation work for radius 2000")
    void testBlockSeparationAndWorldBorder() {
        List<int[]> monuments = List.of(new int[]{800, 0}, new int[]{-700, 900});
        assertThat(StructureDistributionValidator.isBlockSeparationValid(500, 0, monuments, 600)).isFalse();
        assertThat(StructureDistributionValidator.isBlockSeparationValid(1400, 0, monuments, 600)).isTrue();

        assertThat(StructureDistributionValidator.isWithinWorldBorder(1850, 0, 40, 40, 0, 0, 2000, 20)).isTrue();
        assertThat(StructureDistributionValidator.isWithinWorldBorder(1960, 0, 40, 40, 0, 0, 2000, 20)).isFalse();
    }

    @Test
    @DisplayName("Terrain height evaluator computes median baseY and rejects steep slopes")
    void testTerrainHeightEvaluation() {
        var flat = StructureDistributionValidator.evaluateTerrainHeights(new int[]{64, 65, 64, 66, 65, 64, 65}, 4);
        assertThat(flat.valid()).isTrue();
        assertThat(flat.baseY()).isEqualTo(65);
        assertThat(flat.slope()).isEqualTo(2);

        var cliff = StructureDistributionValidator.evaluateTerrainHeights(new int[]{64, 65, 66, 72, 73}, 4);
        assertThat(cliff.valid()).isFalse();
        assertThat(cliff.slope()).isEqualTo(9);
    }

    @Test
    @DisplayName("Distance loot multiplier scales across radial rings from spawn")
    void testDistanceLootMultiplier() {
        assertThat(StructureDistributionValidator.computeDistanceLootMultiplier(400, 0, 0, 0, 850, 1400, 1.0, 1.25, 1.50))
                .isEqualTo(1.0);
        assertThat(StructureDistributionValidator.computeDistanceLootMultiplier(1000, 0, 0, 0, 850, 1400, 1.0, 1.25, 1.50))
                .isEqualTo(1.25);
        assertThat(StructureDistributionValidator.computeDistanceLootMultiplier(1600, 200, 0, 0, 850, 1400, 1.0, 1.25, 1.50))
                .isEqualTo(1.50);
    }

    @Test
    @DisplayName("LootTable generates correct items within bounds")
    void testLootTableRolls() {
        LootTable table = new LootTable("AdvancedLoot", List.of(
                new LootEntry("DIAMOND", 1, 3, 1.0),
                new LootEntry("IRON_INGOT", 4, 8, 1.0)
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
                new long[]{-1, -1},
                new long[]{-32, -32}
        );

        assertThat(StructureDistributionValidator.isWithinRegionLimit(31, 31, existing, 2)).isFalse();
        assertThat(StructureDistributionValidator.isWithinRegionLimit(31, 31, existing, 3)).isTrue();
        assertThat(StructureDistributionValidator.isWithinRegionLimit(32, 0, existing, 2)).isTrue();
        assertThat(StructureDistributionValidator.isWithinRegionLimit(-10, -20, existing, 2)).isFalse();
        assertThat(StructureDistributionValidator.isWithinRegionLimit(-33, -1, existing, 2)).isTrue();
    }

    @Test
    @DisplayName("6 small structures + 5 monuments, legacy aliases, rotation math & loot markers resolve cleanly")
    void testCatalogAndMarkers() {
        long smallCount = Arrays.stream(StructureType.values()).filter(t -> t.getCategory() == StructureCategory.SMALL).count();
        long monumentCount = Arrays.stream(StructureType.values()).filter(t -> t.getCategory() == StructureCategory.MONUMENT).count();
        assertThat(smallCount).isEqualTo(6);
        assertThat(monumentCount).isEqualTo(5);

        // Legacy aliases
        assertThat(StructureType.parse("convoy_wreck")).isEqualTo(StructureType.CONVOY_TRUCK);
        assertThat(StructureType.parse("bunker")).isEqualTo(StructureType.UNDERGROUND_BUNKER);
        assertThat(StructureType.parse("missile_silo")).isEqualTo(StructureType.MILITARY_BASE);
        assertThat(StructureType.parse("gas_station")).isEqualTo(StructureType.GAS_STATION);

        // Rotation math consistency
        assertThat(StructureDistributionValidator.rotateXZ(3, 1, 90)).containsExactly(-1, 3);
        assertThat(StructureDistributionValidator.rotateXZ(3, 1, 180)).containsExactly(-3, -1);
        assertThat(StructureDistributionValidator.rotateXZ(3, 1, 270)).containsExactly(1, -3);

        // Loot markers (glazed terracotta + signs)
        assertThat(StructureDistributionValidator.tierFromMarkerMaterialName("LIME_GLAZED_TERRACOTTA")).isEqualTo(LootCrateTier.COMMON);
        assertThat(StructureDistributionValidator.tierFromMarkerMaterialName("PINK_GLAZED_TERRACOTTA")).isEqualTo(LootCrateTier.MEDICAL);
        assertThat(StructureDistributionValidator.tierFromMarkerMaterialName("ORANGE_GLAZED_TERRACOTTA")).isEqualTo(LootCrateTier.MILITARY);
        assertThat(StructureDistributionValidator.tierFromMarkerMaterialName("MAGENTA_GLAZED_TERRACOTTA")).isEqualTo(LootCrateTier.ELITE);
        assertThat(StructureDistributionValidator.parseLootSignTag("[LOOT:MILITARY]")).isEqualTo(LootCrateTier.MILITARY);
        assertThat(StructureDistributionValidator.parseLootSignTag("[LOOT:ELITE]")).isEqualTo(LootCrateTier.ELITE);
        assertThat(StructureDistributionValidator.parseLootSignTag("normal text")).isNull();

        assertThat(LootCrateTier.values()).hasSize(4);
        assertThat(LootCrateTier.fromString("ADVANCED")).isEqualTo(LootCrateTier.MILITARY);
        assertThat(LootCrateTier.COMMON.requiresKeycard()).isFalse();
        assertThat(LootCrateTier.MEDICAL.requiresKeycard()).isFalse();
        assertThat(LootCrateTier.MILITARY.requiresKeycard()).isTrue();
        assertThat(LootCrateTier.ELITE.requiresKeycard()).isTrue();
    }

    @Test
    @DisplayName("Spawn exclusion radius blocks structures within 250 blocks of spawn")
    void testSpawnExclusionRadius() {
        assertThat(StructureDistributionValidator.isOutsideSpawnExclusion(0, 0, 0, 0, 250)).isFalse();
        assertThat(StructureDistributionValidator.isOutsideSpawnExclusion(100, 100, 0, 0, 250)).isFalse();
        assertThat(StructureDistributionValidator.isOutsideSpawnExclusion(249, 0, 0, 0, 250)).isFalse();
        assertThat(StructureDistributionValidator.isOutsideSpawnExclusion(-176, 176, 0, 0, 250)).isFalse();

        assertThat(StructureDistributionValidator.isOutsideSpawnExclusion(250, 0, 0, 0, 250)).isTrue();
        assertThat(StructureDistributionValidator.isOutsideSpawnExclusion(0, -250, 0, 0, 250)).isTrue();
        assertThat(StructureDistributionValidator.isOutsideSpawnExclusion(180, 180, 0, 0, 250)).isTrue();

        assertThat(StructureDistributionValidator.isOutsideSpawnExclusion(50, 50, 100, 100, 250)).isFalse();
        assertThat(StructureDistributionValidator.isOutsideSpawnExclusion(400, 100, 100, 100, 250)).isTrue();
        assertThat(StructureDistributionValidator.isOutsideSpawnExclusion(0, 0, 0, 0, 0)).isTrue();
    }

    @Test
    @DisplayName("Small structure rotating barrel pool caps at 3 (mostly 1-2) and never rolls ELITE")
    void testSmallLootRotationRules() {
        RandomGenerator rng = new java.util.Random(42L);
        int c1 = 0, c2 = 0, c3 = 0;
        for (int i = 0; i < 1000; i++) {
            int n = StructureDistributionValidator.rollSmallActiveCrateCount(4, 3, 0.45, 0.40, 0.15, rng);
            assertThat(n).isBetween(1, 3);
            if (n == 1) c1++;
            else if (n == 2) c2++;
            else c3++;
        }
        assertThat(c1 + c2).isGreaterThan(c3 * 3); // 1-2 crates clearly dominate over 3

        int common = 0, medical = 0, military = 0;
        for (int i = 0; i < 2000; i++) {
            LootCrateTier tier = StructureDistributionValidator.rollSmallCrateTier(0.68, 0.22, 0.10, rng);
            assertThat(tier).isNotEqualTo(LootCrateTier.ELITE);
            if (tier == LootCrateTier.COMMON) common++;
            else if (tier == LootCrateTier.MEDICAL) medical++;
            else if (tier == LootCrateTier.MILITARY) military++;
        }
        assertThat(common).isGreaterThan(medical);
        assertThat(medical).isGreaterThan(military);
        assertThat(military).isBetween(140, 260); // ~10% rare military roll
    }

    @Test
    @DisplayName("Bounding-box 2D distance keeps small structures clear of monument edges")
    void testMonumentBoundingBoxDistance() {
        // Simulated 120x120 Ruined City bounding box centered at (1030, 1020): [970..1090, 960..1080]
        assertThat(StructureDistributionValidator.distanceToBox2D(1030, 1020, 970, 1090, 960, 1080)).isEqualTo(0.0);
        assertThat(StructureDistributionValidator.distanceToBox2D(1150, 1020, 970, 1090, 960, 1080)).isEqualTo(60.0);
        assertThat(StructureDistributionValidator.distanceToBox2D(1270, 1020, 970, 1090, 960, 1080)).isEqualTo(180.0);
        // Diagonal outside corner (1090, 1080) by (+30, +40) -> 50.0
        assertThat(StructureDistributionValidator.distanceToBox2D(1120, 1120, 970, 1090, 960, 1080)).isEqualTo(50.0);
    }

    @Test
    @DisplayName("Road elevation profile builds continuous flat bridges over water and tunnels through mountains")
    void testRoadBridgeAndMountainTunnelProfile() {
        int n = 90;
        int[] xs = new int[n];
        int[] zs = new int[n];
        int[] groundYs = new int[n];
        boolean[] isWater = new boolean[n];

        for (int i = 0; i < n; i++) {
            xs[i] = i;
            zs[i] = i; // diagonal path
            if (i >= 15 && i <= 25) {
                // River crossing
                groundYs[i] = 62;
                isWater[i] = true;
            } else if (i >= 45 && i <= 65) {
                // Steep mountain peak rising +22 blocks above surrounding plains
                int distFromPeak = Math.abs(i - 55);
                groundYs[i] = 68 + Math.max(0, 22 - distFromPeak * 2);
                isWater[i] = false;
            } else {
                groundYs[i] = 68;
                isWater[i] = false;
            }
        }

        var profile = StructureDistributionValidator.computeRoadElevationProfile(xs, zs, groundYs, isWater);
        assertThat(profile).hasSize(n);

        // 1. Bridge span [14..26] is continuous and completely flat (zero height gaps!)
        int expectedDeckY = profile.get(15).roadY();
        for (int i = 14; i <= 26; i++) {
            assertThat(profile.get(i).mode()).isEqualTo(StructureDistributionValidator.RoadSegmentMode.BRIDGE);
            assertThat(profile.get(i).roadY()).isEqualTo(expectedDeckY);
        }

        // 2. Mountain core becomes a TUNNEL instead of climbing to Y=90
        long tunnelCount = profile.stream()
                .filter(p -> p.mode() == StructureDistributionValidator.RoadSegmentMode.TUNNEL)
                .count();
        assertThat(tunnelCount).isGreaterThanOrEqualTo(10);
        assertThat(profile.get(55).mode()).isEqualTo(StructureDistributionValidator.RoadSegmentMode.TUNNEL);
        assertThat(profile.get(55).roadY()).isLessThan(76);

        // 3. Adjacent non-bridge steps never jump more than 1 block vertically
        for (int i = 1; i < n; i++) {
            assertThat(Math.abs(profile.get(i).roadY() - profile.get(i - 1).roadY())).isLessThanOrEqualTo(2);
        }
    }

    @Test
    @DisplayName("Clan territory expansion caps cleanly before touching a monument or Spawn Safe Zone")
    void testTerritoryExpansionCapAgainstMonumentAndSpawn() {
        var t = new com.rustcraft.domain.model.Territory(java.util.UUID.randomUUID(), "world", 1150, 70, 1020, 20);
        // Monument Ruined City [970..1089, 960..1079] with 12-block gap -> padded box ends at X=1101
        // Clan center at 1150 -> max radius = (1150 - 1101) - 1 = 48 (clan border lands at 1102, leaving 12 blocks clear)
        assertThat(t.maxRadiusWithoutOverlappingBox("world", 970, 1089, 960, 1079, 12)).isEqualTo(48);
        assertThat(t.maxRadiusWithoutOverlappingBox("world_nether", 970, 1089, 960, 1079, 12)).isEqualTo(Integer.MAX_VALUE);

        // Clan near Spawn Safe Zone [-72..72, -40..104] with 10-block gap -> padded X ends at 82
        var nearSpawn = new com.rustcraft.domain.model.Territory(java.util.UUID.randomUUID(), "world", 160, 70, 32, 20);
        assertThat(nearSpawn.maxRadiusWithoutOverlappingBox("world", -72, 72, -40, 104, 10)).isEqualTo(77);
    }
}
