package com.rustcraft.service;

import com.rustcraft.domain.service.StructureDistributionValidator;
import com.rustcraft.hook.WorldEditHook;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.Set;

/**
 * Terrain validation, 26-neighbor whole-tree clearing (zero floating leaves),
 * and wavy multi-octave organic biome terrain blending for PipirodMC structures.
 */
public class TerrainValidator {

    public record ValidationResult(boolean valid, int baseY, int minY, int maxY, String reason) {}

    /**
     * Finds the true natural ground Y at (x, z), skipping trees, leaves, vines, tall grass, snow & flowers.
     */
    public static int findNaturalGroundY(World world, int x, int z) {
        int y = world.getHighestBlockYAt(x, z);
        int minY = world.getMinHeight() + 4;
        while (y > minY) {
            Block b = world.getBlockAt(x, y, z);
            Material m = b.getType();
            if (!isVegetationOrAir(m)) {
                return y;
            }
            y--;
        }
        return y;
    }

    public static boolean isTreeBlock(Material m) {
        if (m == null) return false;
        String name = m.name();
        return name.endsWith("_LOG") || name.endsWith("_LEAVES") || name.endsWith("_WOOD")
                || m == Material.MANGROVE_ROOTS || m == Material.MUDDY_MANGROVE_ROOTS
                || m == Material.BROWN_MUSHROOM_BLOCK || m == Material.RED_MUSHROOM_BLOCK
                || m == Material.MUSHROOM_STEM || m == Material.VINE || m == Material.COCOA
                || m == Material.BEE_NEST || m == Material.BAMBOO;
    }

    public static boolean isLeafOrVine(Material m) {
        if (m == null) return false;
        String name = m.name();
        return name.endsWith("_LEAVES") || m == Material.VINE || m == Material.COCOA
                || m == Material.BROWN_MUSHROOM_BLOCK || m == Material.RED_MUSHROOM_BLOCK;
    }

    public static boolean isLogBlock(Material m) {
        if (m == null) return false;
        String name = m.name();
        return name.endsWith("_LOG") || name.endsWith("_WOOD") || m == Material.MUSHROOM_STEM;
    }

    public static boolean isVanillaStructureBlock(Material m) {
        if (m == null) return false;
        return m == Material.OBSIDIAN || m == Material.CRYING_OBSIDIAN || m == Material.NETHERRACK
                || m == Material.DARK_OAK_PLANKS || m == Material.OAK_PLANKS || m == Material.SPRUCE_PLANKS
                || m == Material.COBBLESTONE || m == Material.MOSSY_COBBLESTONE || m == Material.COBBLESTONE_WALL
                || m == Material.WHITE_WOOL || m == Material.HAY_BLOCK || m == Material.CARVED_PUMPKIN
                || m == Material.BELL || m == Material.BOOKSHELF || m == Material.CHEST
                || m == Material.STONE_BRICKS || m == Material.CRACKED_STONE_BRICKS || m == Material.SANDSTONE_STAIRS;
    }

    public static boolean isRoadBlock(Material m) {
        if (m == null) return false;
        return m == Material.GRAY_CONCRETE || m == Material.YELLOW_TERRACOTTA
                || m == Material.DEEPSLATE_BRICKS || m == Material.POLISHED_DEEPSLATE;
    }

    /**
     * Rejects small structure placement if a highway or vanilla structure overlaps the footprint + margin.
     */
    public static boolean hasNearbyRoadOrVanillaStructure(World world, int minX, int maxX, int minZ, int maxZ, int margin) {
        if (world == null) return false;
        int x0 = minX - margin;
        int x1 = maxX + margin;
        int z0 = minZ - margin;
        int z1 = maxZ + margin;
        for (int x = x0; x <= x1; x += 3) {
            for (int z = z0; z <= z1; z += 3) {
                int gy = findNaturalGroundY(world, x, z);
                Material surf = world.getBlockAt(x, gy, z).getType();
                if (isRoadBlock(surf) || isVanillaStructureBlock(surf)) {
                    return true;
                }
                int topY = world.getHighestBlockYAt(x, z);
                int minCheck = Math.max(world.getMinHeight() + 4, topY - 10);
                for (int y = topY; y >= minCheck; y -= 2) {
                    if (isVanillaStructureBlock(world.getBlockAt(x, y, z).getType())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean isVegetationOrAir(Material m) {
        if (m == null || m.isAir()) return true;
        String name = m.name();
        if (name.endsWith("_LEAVES") || name.endsWith("_LOG") || name.endsWith("_WOOD")
                || name.endsWith("_SAPLING") || name.endsWith("_FLOWER") || name.endsWith("_TULIP")
                || name.endsWith("_GRASS") || name.endsWith("_FERN") || name.endsWith("_BUSH")
                || name.endsWith("_MUSHROOM") || name.endsWith("_CARPET") || name.endsWith("_VINES")) {
            return true;
        }
        return m == Material.SNOW || m == Material.VINE || m == Material.COCOA || m == Material.LEAF_LITTER
                || m == Material.DEAD_BUSH || m == Material.FERN || m == Material.LARGE_FERN
                || m == Material.SHORT_GRASS || m == Material.TALL_GRASS || m == Material.DANDELION
                || m == Material.POPPY || m == Material.SUNFLOWER || m == Material.ROSE_BUSH
                || m == Material.PEONY || m == Material.LILAC || m == Material.BAMBOO
                || m == Material.SUGAR_CANE || m == Material.CACTUS || m == Material.BROWN_MUSHROOM_BLOCK
                || m == Material.RED_MUSHROOM_BLOCK || m == Material.MUSHROOM_STEM || m == Material.MOSS_CARPET;
    }

    public static boolean isLiquidOrForbiddenSurface(Block surface) {
        if (surface == null) return true;
        Material m = surface.getType();
        if (surface.isLiquid() || m == Material.WATER || m == Material.LAVA
                || m == Material.KELP || m == Material.SEAGRASS || m == Material.TALL_SEAGRASS
                || m == Material.MAGMA_BLOCK || m == Material.POWDER_SNOW) {
            return true;
        }
        if (m == Material.ICE || m == Material.FROSTED_ICE || m == Material.BLUE_ICE || m == Material.PACKED_ICE) {
            Material below = surface.getRelative(0, -1, 0).getType();
            if (below == Material.WATER) return true;
        }
        return false;
    }

    public static boolean isWaterBiome(Biome biome) {
        if (biome == null) return false;
        String key = biome.getKey().getKey().toLowerCase(Locale.ROOT);
        return key.contains("ocean") || key.contains("river") || key.contains("swamp") || key.contains("beach");
    }

    /**
     * Validates a rotated schematic footprint on real terrain (supports forests, hills & mountain plateaus
     * cleanly while rejecting water, steep cliffs and vertical walls).
     */
    public static ValidationResult validateFootprint(World world, int centerX, int centerZ,
                                                     WorldEditHook.RotatedFootprint fp, int maxSlope) {
        int minX = centerX + fp.minOffX();
        int maxX = centerX + fp.maxOffX();
        int minZ = centerZ + fp.minOffZ();
        int maxZ = centerZ + fp.maxOffZ();

        int stepX = Math.max(2, (maxX - minX) / 5);
        int stepZ = Math.max(2, (maxZ - minZ) / 5);

        List<Integer> samples = new ArrayList<>();
        int[] checkXs = buildSampleAxis(minX, maxX, stepX, centerX);
        int[] checkZs = buildSampleAxis(minZ, maxZ, stepZ, centerZ);

        int minAllowedY = Math.max(world.getMinHeight() + 16, 60);
        int maxAllowedY = Math.min(world.getMaxHeight() - 28, 175);

        for (int sx : checkXs) {
            for (int sz : checkZs) {
                int gy = findNaturalGroundY(world, sx, sz);
                if (gy < minAllowedY || gy > maxAllowedY) {
                    return new ValidationResult(false, gy, gy, gy, "height-out-of-bounds:" + gy);
                }
                Block surface = world.getBlockAt(sx, gy, sz);
                if (isLiquidOrForbiddenSurface(surface)) {
                    return new ValidationResult(false, gy, gy, gy, "liquid-surface:" + surface.getType().name());
                }
                if (isWaterBiome(world.getBiome(sx, gy, sz))) {
                    return new ValidationResult(false, gy, gy, gy, "water-biome");
                }
                samples.add(gy);
            }
        }

        int[] arr = samples.stream().mapToInt(Integer::intValue).toArray();
        StructureDistributionValidator.TerrainEval eval = StructureDistributionValidator.evaluateTerrainHeights(arr, maxSlope);
        if (!eval.valid()) {
            return new ValidationResult(false, eval.baseY(), eval.minY(), eval.maxY(), eval.reason());
        }

        // Seat structure near median-low height so hillside cut/fill stays balanced and natural
        int seatedBaseY = Math.min(eval.baseY(), eval.minY() + Math.max(0, (eval.maxY() - eval.minY()) / 2));

        // Outer buffer (+5 blocks) only rejects sheer cliffs (> maxSlope + 5) or water
        int margin = 5;
        int maxOuterDelta = Math.max(7, maxSlope + 5);
        int[][] outerPts = {
                {minX - margin, minZ - margin}, {centerX, minZ - margin}, {maxX + margin, minZ - margin},
                {minX - margin, centerZ},                                  {maxX + margin, centerZ},
                {minX - margin, maxZ + margin}, {centerX, maxZ + margin}, {maxX + margin, maxZ + margin}
        };
        for (int[] p : outerPts) {
            int ogy = findNaturalGroundY(world, p[0], p[1]);
            Block os = world.getBlockAt(p[0], ogy, p[1]);
            if (isLiquidOrForbiddenSurface(os)) {
                return new ValidationResult(false, seatedBaseY, eval.minY(), eval.maxY(), "outer-ring-liquid");
            }
            if (Math.abs(ogy - seatedBaseY) > maxOuterDelta) {
                return new ValidationResult(false, seatedBaseY, eval.minY(), eval.maxY(), "adjacent-cliff:" + Math.abs(ogy - seatedBaseY));
            }
        }

        return new ValidationResult(true, seatedBaseY, eval.minY(), eval.maxY(), "ok");
    }

    private static int[] buildSampleAxis(int min, int max, int step, int center) {
        List<Integer> pts = new ArrayList<>();
        for (int v = min; v <= max; v += step) {
            pts.add(v);
        }
        if (pts.isEmpty() || pts.get(pts.size() - 1) != max) pts.add(max);
        if (!pts.contains(center)) pts.add(center);
        return pts.stream().mapToInt(Integer::intValue).toArray();
    }

    public static int clearWholeTrees(World world, int minX, int maxX, int minZ, int maxZ, int baseY, int margin) {
        return clearWholeTrees(world, minX, maxX, minZ, maxZ, baseY, margin, null);
    }

    /**
     * Removes ENTIRE trees (trunks, branches, diagonal canopies, vines, mega-jungle trees)
     * overlapping [minX - margin .. maxX + margin, minZ - margin .. maxZ + margin] using
     * 26-neighbor 3D connectivity, then sweeps any remaining orphaned floating leaves.
     * When structureService is provided, NEVER deletes logs/blocks inside any protected structure
     * (prevents roads from accidentally eating wooden watchtower pillars!).
     */
    public static int clearWholeTrees(World world, int minX, int maxX, int minZ, int maxZ, int baseY, int margin,
                                      StructureService structureService) {
        if (world == null) return 0;
        int removed = 0;
        int scanMinX = minX - margin;
        int scanMaxX = maxX + margin;
        int scanMinZ = minZ - margin;
        int scanMaxZ = maxZ + margin;
        int yLo = Math.max(world.getMinHeight() + 4, baseY - 4);
        int yHi = Math.min(world.getMaxHeight() - 2, baseY + 42);

        Set<Long> visited = new HashSet<>();
        for (int x = scanMinX; x <= scanMaxX; x++) {
            for (int z = scanMinZ; z <= scanMaxZ; z++) {
                if (structureService != null && structureService.isInsideProtectedStructure(
                        world.getBlockAt(x, baseY, z).getLocation(), 2)) {
                    continue;
                }
                for (int y = yLo; y <= yHi; y++) {
                    Block b = world.getBlockAt(x, y, z);
                    if (!isTreeBlock(b.getType())) continue;
                    removed += removeConnectedTree26(world, b, visited, x, z, 14, 900, structureService);
                }
            }
        }

        // Second pass: sweep any orphaned floating leaves/vines in the outer ring with no trunk within 4 blocks
        removed += sweepOrphanedLeaves(world, minX - margin - 6, maxX + margin + 6,
                minZ - margin - 6, maxZ + margin + 6, yLo, yHi, structureService);
        return removed;
    }

    private static int removeConnectedTree26(World world, Block start, Set<Long> globalVisited,
                                             int seedX, int seedZ, int maxHorizRadius, int maxBlocks,
                                             StructureService structureService) {
        Queue<Block> q = new ArrayDeque<>();
        long startKey = packBlockPos(start.getX(), start.getY(), start.getZ());
        if (!globalVisited.add(startKey)) return 0;
        q.add(start);
        int count = 0;
        while (!q.isEmpty() && count < maxBlocks) {
            Block cur = q.poll();
            if (structureService != null && structureService.isInsideProtectedStructure(cur.getLocation(), 2)) {
                continue;
            }
            cur.setType(Material.AIR, false);
            count++;
            int cx = cur.getX(), cy = cur.getY(), cz = cur.getZ();
            for (int dx = -1; dx <= 1; dx++) {
                int nx = cx + dx;
                if (Math.abs(nx - seedX) > maxHorizRadius) continue;
                for (int dz = -1; dz <= 1; dz++) {
                    int nz = cz + dz;
                    if (Math.abs(nz - seedZ) > maxHorizRadius) continue;
                    for (int dy = -1; dy <= 1; dy++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        int ny = cy + dy;
                        if (ny < world.getMinHeight() + 2 || ny >= world.getMaxHeight() - 1) continue;
                        long key = packBlockPos(nx, ny, nz);
                        if (globalVisited.contains(key)) continue;
                        Block nb = world.getBlockAt(nx, ny, nz);
                        if (isTreeBlock(nb.getType())) {
                            globalVisited.add(key);
                            q.add(nb);
                        }
                    }
                }
            }
        }
        return count;
    }

    /**
     * Removes any floating leaves/vines in the given box that have no log block within 4 blocks.
     */
    public static int sweepOrphanedLeaves(World world, int minX, int maxX, int minZ, int maxZ, int yLo, int yHi) {
        return sweepOrphanedLeaves(world, minX, maxX, minZ, maxZ, yLo, yHi, null);
    }

    public static int sweepOrphanedLeaves(World world, int minX, int maxX, int minZ, int maxZ, int yLo, int yHi,
                                          StructureService structureService) {
        int swept = 0;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (structureService != null && structureService.isInsideProtectedStructure(
                        world.getBlockAt(x, yLo, z).getLocation(), 2)) {
                    continue;
                }
                for (int y = yLo; y <= yHi; y++) {
                    Block b = world.getBlockAt(x, y, z);
                    if (!isLeafOrVine(b.getType())) continue;
                    if (!hasNearbyLog(world, x, y, z, 4)) {
                        b.setType(Material.AIR, false);
                        swept++;
                    }
                }
            }
        }
        return swept;
    }

    private static boolean hasNearbyLog(World world, int x, int y, int z, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius + 1) continue;
                for (int dy = -radius; dy <= radius; dy++) {
                    int ny = y + dy;
                    if (ny < world.getMinHeight() + 2 || ny >= world.getMaxHeight() - 1) continue;
                    if (isLogBlock(world.getBlockAt(x + dx, ny, z + dz).getType())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static long packBlockPos(int x, int y, int z) {
        return (((long) x & 0x3FFFFFFL) << 38) | (((long) z & 0x3FFFFFFL) << 12) | ((long) y & 0xFFFL);
    }

    /**
     * Extends subtle natural soil/stone foundations directly beneath SMALL structures,
     * then blends a wide 7-block organic wavy biome-matched skirt around the outer perimeter
     * so small structures sit naturally in forests, hills and plains with zero square pedestals.
     */
    public static int adaptFoundation(World world, WorldEditHook.PasteBounds bounds, int baseY, int maxDepth) {
        if (world == null || bounds == null || maxDepth <= 0) return 0;
        int filled = 0;
        int minAllowed = world.getMinHeight() + 1;

        for (int bx = bounds.minX(); bx <= bounds.maxX(); bx++) {
            for (int bz = bounds.minZ(); bz <= bounds.maxZ(); bz++) {
                Block floor = world.getBlockAt(bx, baseY, bz);
                if (!floor.getType().isSolid() || isVegetationOrAir(floor.getType())) {
                    continue;
                }
                for (int dy = 1; dy <= maxDepth; dy++) {
                    int ty = baseY - dy;
                    if (ty <= minAllowed) break;
                    Block below = world.getBlockAt(bx, ty, bz);
                    Material bm = below.getType();
                    if (bm.isSolid() && !isVegetationOrAir(bm) && !below.isLiquid()) {
                        break;
                    }
                    Material fillMat = (dy == 1) ? Material.COBBLED_DEEPSLATE : Material.DIRT;
                    below.setType(fillMat, false);
                    filled++;
                }
            }
        }
        filled += blendTerrainSkirt(world, bounds, baseY, 7);
        return filled;
    }

    public static int blendTerrainSkirt(World world, WorldEditHook.PasteBounds bounds, int baseY, int skirtRadius) {
        return blendTerrainSkirt(world, bounds, baseY, skirtRadius, null);
    }

    /**
     * Builds a wide, multi-octave wavy biome-matched sloped terrain skirt around [bounds.minX..maxX, bounds.minZ..maxZ]
     * seamlessly merging the structure's baseY into surrounding hills/valleys without any straight square edge,
     * while skipping any neighbor structure interiors (e.g. modular Ruined City quadrants).
     */
    public static int blendTerrainSkirt(World world, WorldEditHook.PasteBounds bounds, int baseY,
                                        int skirtRadius, StructureService structureService) {
        if (world == null || bounds == null || skirtRadius <= 0) return 0;
        int changed = 0;
        int minX = bounds.minX();
        int maxX = bounds.maxX();
        int minZ = bounds.minZ();
        int maxZ = bounds.maxZ();
        int minAllowed = world.getMinHeight() + 4;
        int maxScan = skirtRadius + 4;

        // First clear whole trees inside the skirt band (only outside any protected structures)
        for (int tx = minX - skirtRadius; tx <= maxX + skirtRadius; tx += 3) {
            for (int tz = minZ - skirtRadius; tz <= maxZ + skirtRadius; tz += 3) {
                if (tx >= minX && tx <= maxX && tz >= minZ && tz <= maxZ) continue;
                if (structureService != null && structureService.isInsideProtectedStructure(
                        world.getBlockAt(tx, baseY, tz).getLocation(), 0)) continue;
                clearWholeTrees(world, tx - 2, tx + 2, tz - 2, tz + 2, baseY, 1, structureService);
            }
        }

        for (int x = minX - maxScan; x <= maxX + maxScan; x++) {
            for (int z = minZ - maxScan; z <= maxZ + maxScan; z++) {
                if (x >= minX && x <= maxX && z >= minZ && z <= maxZ) continue;
                if (structureService != null && structureService.isInsideProtectedStructure(
                        world.getBlockAt(x, baseY, z).getLocation(), 0)) continue;
                int dx = x < minX ? (minX - x) : (x > maxX ? (x - maxX) : 0);
                int dz = z < minZ ? (minZ - z) : (z > maxZ ? (z - maxZ) : 0);
                double dist = Math.hypot(dx, dz);

                // Multi-frequency organic wavy contour so corners and edges never form a box
                double waveScale = Math.max(1.0, skirtRadius / 10.0);
                double wobble = (2.8 * Math.sin(x * 0.08 + z * 0.06)
                        + 1.8 * Math.cos(x * 0.17 - z * 0.13)
                        + 0.9 * Math.sin(x * 0.31 + z * 0.27)) * waveScale;
                double effectiveRadius = Math.max(3.5, skirtRadius + wobble);
                if (dist > effectiveRadius) continue;

                int natY = findNaturalGroundY(world, x, z);
                Block natSurface = world.getBlockAt(x, natY, z);
                if (isLiquidOrForbiddenSurface(natSurface)) continue;

                // Keep first 2.5 blocks strictly flush with baseY so there is NEVER a 1-block trench/step around the perimeter!
                double t = (dist <= 2.5) ? 0.0 : Math.max(0.0, Math.min(1.0, (dist - 2.5) / Math.max(1.0, effectiveRadius - 2.5)));
                // Smooth quintic falloff: ultra-gradual transition at both structure edge & terrain edge
                double smooth = t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
                int targetY = (int) Math.round(baseY + (natY - baseY) * smooth);

                Material topMat = resolveBiomeTopMaterial(natSurface.getType(), x, z, t);
                Material subMat = (topMat == Material.SAND || topMat == Material.RED_SAND)
                        ? Material.SANDSTONE
                        : (topMat == Material.TERRACOTTA || topMat == Material.RED_TERRACOTTA
                        ? Material.TERRACOTTA : Material.DIRT);

                if (targetY > natY) {
                    for (int y = natY; y <= targetY; y++) {
                        if (y <= minAllowed) continue;
                        world.getBlockAt(x, y, z).setType(y == targetY ? topMat : subMat, false);
                        changed++;
                    }
                    for (int y = targetY + 1; y <= targetY + 4; y++) {
                        Block above = world.getBlockAt(x, y, z);
                        if (isVegetationOrAir(above.getType()) && !above.getType().isAir()) {
                            above.setType(Material.AIR, false);
                        }
                    }
                } else if (targetY < natY) {
                    for (int y = natY; y > targetY; y--) {
                        world.getBlockAt(x, y, z).setType(Material.AIR, false);
                        changed++;
                    }
                    for (int y = natY + 1; y <= natY + 4; y++) {
                        Block above = world.getBlockAt(x, y, z);
                        if (isVegetationOrAir(above.getType()) && !above.getType().isAir()) {
                            above.setType(Material.AIR, false);
                        }
                    }
                    world.getBlockAt(x, targetY, z).setType(topMat, false);
                    changed++;
                } else if (dist <= 3.0 && wobble > 0.0 && ((x * 37 + z * 13) & 3) == 0) {
                    // Feather subtle coarse dirt / gravel transition right around structure perimeter
                    world.getBlockAt(x, natY, z).setType(Material.COARSE_DIRT, false);
                    changed++;
                }
            }
        }
        return changed;
    }

    /**
     * Dissolves the square outer footprint of a large urban monument (like the 120x120 Ruined City)
     * into the surrounding biome:
     * 1) Inward organic feathering on empty outer perimeter/corners (NEVER touching buildings,
     *    barrels, or the 4 main cardinal avenues N/S/E/W).
     * 2) Wide multi-octave wavy exterior terrain skirt with biome-matched ground & light foliage
     *    so the city blends seamlessly into forest/plains with zero square silhouette.
     */
    public static int blendCityPerimeter(World world, WorldEditHook.PasteBounds bounds, int baseY,
                                         int outerRadius, StructureService structureService) {
        if (world == null || bounds == null) return 0;
        int changed = 0;
        int minX = bounds.minX();
        int maxX = bounds.maxX();
        int minZ = bounds.minZ();
        int maxZ = bounds.maxZ();
        double cx = (minX + maxX) * 0.5;
        double cz = (minZ + maxZ) * 0.5;
        double halfX = Math.max(1.0, (maxX - minX) * 0.5);
        double halfZ = Math.max(1.0, (maxZ - minZ) * 0.5);

        // Detect dominant natural biome top block just outside the city
        Material biomeTop = Material.GRASS_BLOCK;
        int[][] probePts = {
                {minX - 18, (int) cz}, {maxX + 18, (int) cz},
                {(int) cx, minZ - 18}, {(int) cx, maxZ + 18}
        };
        for (int[] p : probePts) {
            int gy = findNaturalGroundY(world, p[0], p[1]);
            Block b = world.getBlockAt(p[0], gy, p[1]);
            if (!isLiquidOrForbiddenSurface(b)) {
                biomeTop = resolveBiomeTopMaterial(b.getType(), p[0], p[1], 0.8);
                break;
            }
        }
        Material subMat = (biomeTop == Material.SAND || biomeTop == Material.RED_SAND)
                ? Material.SANDSTONE
                : (biomeTop.name().endsWith("TERRACOTTA") ? biomeTop : Material.DIRT);

        // Pass 1: Inward organic dissolution on outer empty ground & sharp corners (preserving buildings & 4 main avenues)
        // Also ensure flush floor at baseY right along the outer 2-block rim so there is ZERO 1-block ditch/step!
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int edgeDist = Math.min(Math.min(x - minX, maxX - x), Math.min(z - minZ, maxZ - z));

                // Fill any missing/recessed blocks on the outer 2-block rim (like the schematic's edge cutout) flush at baseY
                if (edgeDist <= 2 && !hasStructureAboveGround(world, x, z, baseY)) {
                    Block rimFloor = world.getBlockAt(x, baseY, z);
                    if (rimFloor.getType().isAir() || isVegetationOrAir(rimFloor.getType())) {
                        rimFloor.setType(biomeTop, false);
                        world.getBlockAt(x, baseY - 1, z).setType(subMat, false);
                        changed++;
                    }
                    // Clear any 1-block lip sitting above baseY right on the rim
                    for (int y = baseY + 1; y <= baseY + 3; y++) {
                        Block above = world.getBlockAt(x, y, z);
                        if (above.getType() == Material.GRASS_BLOCK || above.getType() == Material.DIRT || above.getType() == Material.COARSE_DIRT) {
                            above.setType(Material.AIR, false);
                            changed++;
                        }
                    }
                }

                // Keep the 4 main avenue gateways (N/S/E/W) completely crisp for road connections
                if (Math.abs(x - cx) <= 10.5 || Math.abs(z - cz) <= 10.5) continue;

                // Superelliptical normalized radius: corners reach ~1.41 while flat edges are 1.0
                double nx = (x - cx) / halfX;
                double nz = (z - cz) / halfZ;
                double radial = Math.hypot(nx, nz);

                // Only consider outer 14-block border or rounded corners
                if (edgeDist > 14 && radial < 0.88) continue;

                // Multi-octave irregular noise pushes nature organically inward
                double noise = 0.085 * Math.sin(x * 0.09 + z * 0.07)
                        + 0.055 * Math.cos(x * 0.19 - z * 0.16)
                        + 0.030 * Math.sin(x * 0.37 + z * 0.29);
                double threshold = 0.96 + noise;
                boolean dissolve = (radial > threshold) || (edgeDist < 5.5 + noise * 45.0);
                if (!dissolve) continue;

                // Safety check: NEVER touch any column with building blocks, walls, lamps, cars or loot crates above baseY
                if (hasStructureAboveGround(world, x, z, baseY)) continue;

                Block floor = world.getBlockAt(x, baseY, z);
                if (floor.getType() == Material.BARREL || floor.getType() == Material.CHEST) continue;

                // Replace flat artificial border ground with organic biome transition
                int hash = Math.abs(x * 73856093 ^ z * 19349663) % 100;
                Material naturalMat;
                if (radial > threshold + 0.06 || edgeDist <= 2) {
                    naturalMat = (hash < 18 && biomeTop == Material.GRASS_BLOCK) ? Material.MOSS_BLOCK
                            : (hash < 32 && biomeTop == Material.GRASS_BLOCK ? Material.COARSE_DIRT : biomeTop);
                } else {
                    naturalMat = (hash < 45) ? biomeTop
                            : (hash < 72 ? Material.COARSE_DIRT : (hash < 88 ? Material.ROOTED_DIRT : Material.GRAVEL));
                }
                floor.setType(naturalMat, false);
                Block below1 = world.getBlockAt(x, baseY - 1, z);
                if (below1.getType() == Material.TUFF || below1.getType() == Material.COBBLED_DEEPSLATE) {
                    below1.setType(subMat, false);
                }
                changed++;

                // Light natural overgrowth on reclaimed grass/moss patches
                if ((naturalMat == Material.GRASS_BLOCK || naturalMat == Material.MOSS_BLOCK)
                        && world.getBlockAt(x, baseY + 1, z).getType().isAir()) {
                    if (hash < 22) {
                        world.getBlockAt(x, baseY + 1, z).setType(Material.SHORT_GRASS, false);
                    } else if (hash < 28) {
                        world.getBlockAt(x, baseY + 1, z).setType(Material.FERN, false);
                    } else if (hash == 29) {
                        world.getBlockAt(x, baseY + 1, z).setType(Material.MOSS_CARPET, false);
                    }
                }
            }
        }

        // Pass 2: Wide wavy exterior terrain skirt around the city.
        // Pass null for structureService here because [minX..maxX, minZ..maxZ] is already skipped inside
        // blendTerrainSkirt; passing structureService would skip WorldGuard's 2-block outer padding and
        // leave a raised square dirt rim around the city!
        changed += blendTerrainSkirt(world, bounds, baseY, Math.max(22, outerRadius), null);
        return changed;
    }

    private static boolean hasStructureAboveGround(World world, int x, int z, int baseY) {
        int maxCheck = Math.min(world.getMaxHeight() - 1, baseY + 28);
        for (int y = baseY + 1; y <= maxCheck; y++) {
            Material m = world.getBlockAt(x, y, z).getType();
            if (!m.isAir() && !isVegetationOrAir(m)) {
                return true;
            }
        }
        return false;
    }

    private static Material resolveBiomeTopMaterial(Material naturalSurface, int x, int z, double t) {
        if (naturalSurface == Material.SAND || naturalSurface == Material.SANDSTONE) return Material.SAND;
        if (naturalSurface == Material.RED_SAND) return Material.RED_SAND;
        if (naturalSurface.name().endsWith("TERRACOTTA")) return naturalSurface;
        if (naturalSurface == Material.SNOW_BLOCK || naturalSurface == Material.POWDER_SNOW) return Material.SNOW_BLOCK;
        if (naturalSurface == Material.PODZOL) return Material.PODZOL;
        if (naturalSurface == Material.MYCELIUM) return Material.MYCELIUM;
        if (t < 0.30 && ((x * 31 + z * 17) & 3) == 0) {
            return Material.COARSE_DIRT;
        }
        return Material.GRASS_BLOCK;
    }
}
