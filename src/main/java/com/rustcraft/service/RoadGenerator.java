package com.rustcraft.service;

import com.rustcraft.domain.service.StructureDistributionValidator;
import com.rustcraft.domain.service.StructureDistributionValidator.RoadProfilePoint;
import com.rustcraft.domain.service.StructureDistributionValidator.RoadSegmentMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Generates realistic winding post-apocalyptic broken highways connecting the Spawn Outpost
 * and the 5 unique Block 2 monuments, plus a strict inland monument site finder that avoids
 * oceans, beaches, steep mountains, AND vanilla Minecraft structures (Pillager Outposts,
 * Villages, Ruined Portals, etc.).
 */
public class RoadGenerator {

    public record SiteCandidate(int x, int y, int z, int slope, double distFromSpawn, String biomeName) {}

    /**
     * Scans around (targetX, targetZ) within searchRadius (step 16) to find the flattest,
     * driest INLAND site for a monument, strictly rejecting:
     * - Water/ocean/river/beach/swamp within footprint + 24 block margin (no hanging over coast!)
     * - Vanilla structures (Pillager Outposts, Ruined Portals, Villages) within footprint + 32 blocks
     * - Steep cliffs or other monuments within minMonumentSep
     */
    public static SiteCandidate findBestMonumentSite(World world, int targetX, int targetZ,
                                                     int searchRadius, int halfX, int halfZ,
                                                     int spawnX, int spawnZ, int borderRadius,
                                                     List<int[]> existingMonuments, int minMonumentSep) {
        SiteCandidate best = null;
        int bestScore = Integer.MAX_VALUE;
        int step = 16;

        for (int cx = targetX - searchRadius; cx <= targetX + searchRadius; cx += step) {
            for (int cz = targetZ - searchRadius; cz <= targetZ + searchRadius; cz += step) {
                if (Math.abs(cx) > borderRadius - halfX - 48 || Math.abs(cz) > borderRadius - halfZ - 48) {
                    continue;
                }
                double distSpawn = Math.hypot(cx - spawnX, cz - spawnZ);
                if (distSpawn < 280) continue;

                boolean tooClose = false;
                if (existingMonuments != null) {
                    for (int[] ex : existingMonuments) {
                        if (Math.hypot(cx - ex[0], cz - ex[1]) < minMonumentSep) {
                            tooClose = true;
                            break;
                        }
                    }
                }
                if (tooClose) continue;

                world.getChunkAt(Math.floorDiv(cx, 16), Math.floorDiv(cz, 16));
                int centerY = TerrainValidator.findNaturalGroundY(world, cx, cz);
                if (centerY < 63 || centerY > 115) continue;
                Block centerBlock = world.getBlockAt(cx, centerY, cz);
                if (TerrainValidator.isLiquidOrForbiddenSurface(centerBlock)) continue;
                if (TerrainValidator.isWaterBiome(world.getBiome(cx, centerY, cz))) continue;

                // Sample 5x5 grid across footprint + 20-block dry inland safety margin
                int minY = centerY, maxY = centerY;
                boolean rejected = false;
                int sumY = 0, cnt = 0;
                int checkHalfX = halfX + 20;
                int checkHalfZ = halfZ + 20;
                for (int ix = -2; ix <= 2 && !rejected; ix++) {
                    for (int iz = -2; iz <= 2; iz++) {
                        int sx = cx + (ix * checkHalfX) / 2;
                        int sz = cz + (iz * checkHalfZ) / 2;
                        int gy = TerrainValidator.findNaturalGroundY(world, sx, sz);
                        Block sb = world.getBlockAt(sx, gy, sz);
                        if (TerrainValidator.isLiquidOrForbiddenSurface(sb)
                                || TerrainValidator.isWaterBiome(world.getBiome(sx, gy, sz))) {
                            rejected = true;
                            break;
                        }
                        if (Math.abs(ix) <= 1 && Math.abs(iz) <= 1) {
                            if (gy < minY) minY = gy;
                            if (gy > maxY) maxY = gy;
                            sumY += gy;
                            cnt++;
                        }
                    }
                }
                if (rejected || cnt == 0) continue;

                // Check for vanilla Minecraft structures (Pillager Outpost, Ruined Portal, Village) within +32 blocks
                if (hasNearbyVanillaStructure(world, cx, cz, halfX + 32, halfZ + 32)) {
                    continue;
                }

                int slope = maxY - minY;
                int avgY = Math.round((float) sumY / cnt);
                String bName = world.getBiome(cx, avgY, cz).getKey().getKey();
                // Prefer open plains / savanna / badlands / desert over dense jungle for cleaner visuals
                int biomePenalty = bName.contains("jungle") ? 60 : (bName.contains("plains") || bName.contains("savanna") || bName.contains("badlands") ? -15 : 0);
                int distPenalty = (int) (Math.hypot(cx - targetX, cz - targetZ) / 32.0);
                int score = slope * 25 + distPenalty + biomePenalty;
                if (score < bestScore) {
                    bestScore = score;
                    best = new SiteCandidate(cx, avgY, cz, slope, distSpawn, bName);
                }
            }
        }
        return best;
    }

    private static boolean hasNearbyVanillaStructure(World world, int cx, int cz, int rx, int rz) {
        int step = 6;
        for (int x = cx - rx; x <= cx + rx; x += step) {
            for (int z = cz - rz; z <= cz + rz; z += step) {
                int topY = world.getHighestBlockYAt(x, z);
                int minCheck = Math.max(world.getMinHeight() + 4, topY - 12);
                for (int y = topY; y >= minCheck; y -= 2) {
                    if (TerrainValidator.isVanillaStructureBlock(world.getBlockAt(x, y, z).getType())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static List<RoadProfilePoint> computeElevationProfile(int[] xs, int[] zs, int[] groundYs, boolean[] isWater) {
        return StructureDistributionValidator.computeRoadElevationProfile(xs, zs, groundYs, isWater);
    }

    /**
     * Builds a realistic winding 5-block-wide broken highway from (x1, z1) to (x2, z2) using:
     * - Sweeping natural Bezier/sinusoidal curves with straight aligned gate approaches on both ends
     * - Dense sub-block cross-section rasterization (zero 1-block gaps on diagonal bridges or curves!)
     * - Grade-limited elevation profile: seamless bridges over water AND vaulted tunnels through mountains
     * - 26-neighbor whole-tree clearing (zero floating leaves)
     */
    public static void buildBrokenRoad(Plugin plugin, StructureService structureService, World world,
                                       int x1, int z1, int x2, int z2, Consumer<Integer> onComplete) {
        double totalDist = Math.hypot(x2 - x1, z2 - z1);
        // Oversample at ~2 points per block so diagonal steps NEVER leave 1-block gaps on bridges or tunnels
        int steps = Math.max(8, (int) Math.ceil(totalDist * 2.0));
        double dirX = (x2 - x1) / Math.max(1.0, totalDist);
        double dirZ = (z2 - z1) / Math.max(1.0, totalDist);
        double perpX = -dirZ;
        double perpZ = dirX;

        long seed = (long) x1 * 341873128712L + (long) z1 * 132897987541L + (long) x2 * 42317861L + z2;
        double sign = ((seed & 1L) == 0L) ? 1.0 : -1.0;
        double phase = ((Math.abs(seed >> 3) % 100) / 100.0) * Math.PI * 2.0;
        double primaryAmp = Math.min(95.0, Math.max(28.0, totalDist * 0.14)) * sign;
        double secondaryAmp = Math.min(36.0, Math.max(12.0, totalDist * 0.055));

        List<double[]> rawPts = new ArrayList<>(steps + 1);
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double s = Math.sin(t * Math.PI);
            double envelope = s * s;
            double wobble = envelope * (
                    primaryAmp * Math.sin(t * Math.PI * 1.5 + phase * 0.25)
                            + secondaryAmp * Math.sin(t * Math.PI * 3.5 + phase)
            );
            double px = x1 + (x2 - x1) * t + perpX * wobble;
            double pz = z1 + (z2 - z1) * t + perpZ * wobble;
            rawPts.add(new double[]{px, pz});
        }

        // Deduplicate to 1-block centerline steps (keeping floating coords for smooth normals)
        List<double[]> centerPts = new ArrayList<>();
        int lastPx = Integer.MIN_VALUE, lastPz = Integer.MIN_VALUE;
        for (double[] p : rawPts) {
            int ix = (int) Math.round(p[0]);
            int iz = (int) Math.round(p[1]);
            if (ix != lastPx || iz != lastPz) {
                centerPts.add(new double[]{p[0], p[1]});
                lastPx = ix;
                lastPz = iz;
            }
        }

        final int n = centerPts.size();
        final int[] xs = new int[n];
        final int[] zs = new int[n];
        final int[] groundYs = new int[n];
        final boolean[] isWater = new boolean[n];

        // Phase 1: sample terrain asynchronously-sliced across ticks, then compute profile & build
        final int samplePerTick = 80;
        new BukkitRunnable() {
            int sampleIdx = 0;
            boolean builtProfile = false;
            List<RoadProfilePoint> profile;
            int buildIdx = 0;
            int placedBlocks = 0;
            final java.util.Set<Long> clearedTreeCells = new java.util.HashSet<>();

            @Override
            public void run() {
                if (!builtProfile) {
                    int done = 0;
                    while (sampleIdx < n && done < samplePerTick) {
                        int cx = (int) Math.round(centerPts.get(sampleIdx)[0]);
                        int cz = (int) Math.round(centerPts.get(sampleIdx)[1]);
                        world.getChunkAt(Math.floorDiv(cx, 16), Math.floorDiv(cz, 16));
                        int gy = TerrainValidator.findNaturalGroundY(world, cx, cz);
                        Block surf = world.getBlockAt(cx, gy, cz);
                        // Only treat sea/river-level water (gy <= 66) as a bridge crossing!
                        // Never build sky-high viaducts over mountain waterfalls (gy > 66)!
                        boolean water = gy <= 66 && TerrainValidator.isLiquidOrForbiddenSurface(surf);
                        // Also check 2 blocks on either side so partial river edges trigger continuous bridge deck
                        if (!water && gy <= 66 && sampleIdx > 0 && sampleIdx + 1 < n) {
                            double ldx = centerPts.get(sampleIdx + 1)[0] - centerPts.get(sampleIdx - 1)[0];
                            double ldz = centerPts.get(sampleIdx + 1)[1] - centerPts.get(sampleIdx - 1)[1];
                            double llen = Math.max(1.0, Math.hypot(ldx, ldz));
                            double px = -ldz / llen, pz = ldx / llen;
                            for (int side : new int[]{-2, 2}) {
                                int sx = (int) Math.round(cx + px * side);
                                int sz = (int) Math.round(cz + pz * side);
                                int sgy = TerrainValidator.findNaturalGroundY(world, sx, sz);
                                if (sgy <= 66 && TerrainValidator.isLiquidOrForbiddenSurface(world.getBlockAt(sx, sgy, sz))) {
                                    water = true;
                                    gy = Math.max(gy, sgy);
                                    break;
                                }
                            }
                        }
                        xs[sampleIdx] = cx;
                        zs[sampleIdx] = cz;
                        groundYs[sampleIdx] = gy;
                        isWater[sampleIdx] = water;
                        sampleIdx++;
                        done++;
                    }
                    if (sampleIdx >= n) {
                        profile = computeElevationProfile(xs, zs, groundYs, isWater);
                        builtProfile = true;
                    }
                    return;
                }

                // Phase 2: build road, continuous bridges, and mountain tunnels sliced across ticks
                final int columnsPerTick = 20;
                int processed = 0;
                while (buildIdx < n && processed < columnsPerTick) {
                    RoadProfilePoint pt = profile.get(buildIdx);
                    int stepIdx = buildIdx;
                    double fx = centerPts.get(stepIdx)[0];
                    double fz = centerPts.get(stepIdx)[1];

                    double[] prev = centerPts.get(Math.max(0, stepIdx - 3));
                    double[] next = centerPts.get(Math.min(n - 1, stepIdx + 3));
                    double ldx = next[0] - prev[0];
                    double ldz = next[1] - prev[1];
                    double llen = Math.max(1.0, Math.hypot(ldx, ldz));
                    double lPerpX = -ldz / llen;
                    double lPerpZ = ldx / llen;

                    buildIdx++;
                    processed++;

                    // Keep spawn core intact (radius 52 around 0, 32)
                    if (Math.hypot(pt.x() - 0, pt.z() - 32) < 52) continue;

                    world.getChunkAt(Math.floorDiv(pt.x(), 16), Math.floorDiv(pt.z(), 16));

                    // Clear whole trees only on open ROAD / BRIDGE (never destroy forest above a mountain TUNNEL
                    // and NEVER eat wooden pillars of nearby protected structures like Watchtowers!)
                    if (pt.mode() != RoadSegmentMode.TUNNEL && stepIdx % 5 == 0) {
                        long cellKey = (((long) (pt.x() >> 2)) << 32) | ((pt.z() >> 2) & 0xFFFFFFFFL);
                        if (clearedTreeCells.add(cellKey)) {
                            TerrainValidator.clearWholeTrees(world, pt.x() - 4, pt.x() + 4, pt.z() - 4, pt.z() + 4,
                                    pt.roadY(), 2, structureService);
                        }
                    }

                    boolean isTunnelPortal = pt.mode() == RoadSegmentMode.TUNNEL
                            && ((stepIdx > 0 && profile.get(stepIdx - 1).mode() != RoadSegmentMode.TUNNEL)
                            || (stepIdx + 1 < n && profile.get(stepIdx + 1).mode() != RoadSegmentMode.TUNNEL));
                    boolean isRib = (stepIdx % 6 == 0) || isTunnelPortal;
                    boolean isLampRib = (stepIdx % 12 == 0);

                    // Sub-block cross-section sweep (-3.25 .. +3.25 in 0.5 increments) -> ZERO 1-block gaps in diagonals!
                    double maxOff = (pt.mode() == RoadSegmentMode.TUNNEL) ? 3.25 : 2.35;
                    java.util.Set<Long> visitedCols = new java.util.HashSet<>();

                    // Interpolate along segment [stepIdx -> stepIdx+1] at 0.0 and 0.5 for airtight diagonal fill
                    double nextFx = (stepIdx + 1 < n) ? centerPts.get(stepIdx + 1)[0] : fx;
                    double nextFz = (stepIdx + 1 < n) ? centerPts.get(stepIdx + 1)[1] : fz;

                    for (int sub = 0; sub <= 1; sub++) {
                        double sxBase = (sub == 0) ? fx : (fx + nextFx) * 0.5;
                        double szBase = (sub == 0) ? fz : (fz + nextFz) * 0.5;

                        for (double off = -maxOff; off <= maxOff + 0.01; off += 0.5) {
                            int rx = (int) Math.round(sxBase + lPerpX * off);
                            int rz = (int) Math.round(szBase + lPerpZ * off);
                            long colKey = (((long) rx) << 32) | (rz & 0xFFFFFFFFL);
                            if (!visitedCols.add(colKey)) continue;

                            // Recompute exact perpendicular distance from centerline for crisp railings & center line
                            double perpDist = Math.abs((rx - sxBase) * lPerpX + (rz - szBase) * lPerpZ);
                            int gy = pt.roadY();

                            if (structureService != null && structureService.isInsideProtectedStructure(
                                    world.getBlockAt(rx, gy, rz).getLocation(), 1)) {
                                continue;
                            }

                            if (pt.mode() == RoadSegmentMode.BRIDGE) {
                                placedBlocks += paintBridgeColumn(world, rx, rz, gy, perpDist, stepIdx);
                            } else if (pt.mode() == RoadSegmentMode.TUNNEL) {
                                placedBlocks += paintTunnelColumn(world, rx, rz, gy, perpDist, stepIdx, isRib, isLampRib, isTunnelPortal);
                            } else {
                                placedBlocks += paintSurfaceRoadColumn(world, rx, rz, gy, perpDist, stepIdx);
                            }
                        }
                    }
                }

                if (buildIdx >= n) {
                    cancel();
                    if (onComplete != null) onComplete.accept(placedBlocks);
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private static int paintBridgeColumn(World world, int rx, int rz, int bridgeY, double perpDist, int stepIdx) {
        int placed = 0;
        boolean isEdge = perpDist >= 1.75;
        Material deck = isEdge ? Material.DEEPSLATE_BRICKS
                : (((rx + rz) & 3) == 0 ? Material.SPRUCE_PLANKS : Material.COBBLED_DEEPSLATE);
        world.getBlockAt(rx, bridgeY, rz).setType(deck, false);
        // Solid sub-deck slab/beam so bridge never looks paper-thin
        if (isEdge) {
            world.getBlockAt(rx, bridgeY - 1, rz).setType(Material.POLISHED_DEEPSLATE, false);
        }
        placed++;

        if (isEdge) {
            Block rail = world.getBlockAt(rx, bridgeY + 1, rz);
            if (rail.getType().isAir() || TerrainValidator.isVegetationOrAir(rail.getType())) {
                rail.setType(Material.IRON_BARS, false);
            }
            for (int ay = 2; ay <= 5; ay++) {
                Block ab = world.getBlockAt(rx, bridgeY + ay, rz);
                if (!ab.getType().isAir() && !ab.isLiquid()) ab.setType(Material.AIR, false);
            }
            if (stepIdx % 6 == 0) {
                for (int py = bridgeY - 2; py >= world.getMinHeight() + 4; py--) {
                    Block pb = world.getBlockAt(rx, py, rz);
                    if (pb.getType().isSolid() && !pb.isLiquid() && !TerrainValidator.isVegetationOrAir(pb.getType())) {
                        break;
                    }
                    pb.setType(Material.DEEPSLATE_BRICKS, false);
                    placed++;
                }
            }
        } else {
            // Never overwrite existing railing from adjacent sub-step with AIR unless inside the roadway
            for (int ay = 1; ay <= 5; ay++) {
                world.getBlockAt(rx, bridgeY + ay, rz).setType(Material.AIR, false);
            }
        }
        return placed;
    }

    private static int paintTunnelColumn(World world, int rx, int rz, int roadY, double perpDist,
                                         int stepIdx, boolean isRib, boolean isLampRib, boolean isPortal) {
        int placed = 0;
        int hash = Math.abs(rx * 73856093 ^ rz * 19349663) % 100;

        if (perpDist >= 2.45) {
            // Outer structural tunnel walls (height 0..4)
            Material wallMat = isRib ? Material.POLISHED_DEEPSLATE
                    : (hash < 40 ? Material.DEEPSLATE_BRICKS : (hash < 75 ? Material.COBBLED_DEEPSLATE : Material.TUFF_BRICKS));
            for (int dy = 0; dy <= 4; dy++) {
                world.getBlockAt(rx, roadY + dy, rz).setType(wallMat, false);
                placed++;
            }
            return placed;
        }

        // Roadway floor inside tunnel
        Material floorMat = resolveAsphaltMaterial(rx, rz, perpDist, stepIdx, hash);
        world.getBlockAt(rx, roadY, rz).setType(floorMat, false);
        // Solid sub-floor so caves underneath never leave holes in tunnel floor
        Block sub = world.getBlockAt(rx, roadY - 1, rz);
        if (!sub.getType().isSolid() || sub.isLiquid()) {
            sub.setType(Material.COBBLED_DEEPSLATE, false);
        }
        placed++;

        // Vaulted ceiling height: 5 blocks in center, 4 blocks near walls
        int clearHeight = (perpDist < 1.35) ? 5 : 4;
        for (int ay = 1; ay <= clearHeight; ay++) {
            world.getBlockAt(rx, roadY + ay, rz).setType(Material.AIR, false);
        }

        // Vaulted ceiling lining + structural ribs + dim industrial lighting
        int roofY = roadY + clearHeight + 1;
        Material roofMat = isRib ? Material.POLISHED_DEEPSLATE
                : (hash < 45 ? Material.DEEPSLATE_BRICKS : Material.COBBLED_DEEPSLATE);
        world.getBlockAt(rx, roofY, rz).setType(roofMat, false);
        if (isPortal) {
            world.getBlockAt(rx, roofY + 1, rz).setType(Material.DEEPSLATE_BRICKS, false);
        }
        placed++;

        // Recessed industrial light at crown of tunnel every 12 blocks
        if (isLampRib && perpDist < 0.65) {
            world.getBlockAt(rx, roofY, rz).setType(Material.COPPER_BULB, false);
            Block lampBlock = world.getBlockAt(rx, roofY, rz);
            if (lampBlock.getBlockData() instanceof org.bukkit.block.data.Lightable lightable) {
                lightable.setLit(true);
                lampBlock.setBlockData(lightable, false);
            }
        }
        return placed;
    }

    private static int paintSurfaceRoadColumn(World world, int rx, int rz, int targetRoadY, double perpDist, int stepIdx) {
        int placed = 0;
        int natY = TerrainValidator.findNaturalGroundY(world, rx, rz);
        Block natSurf = world.getBlockAt(rx, natY, rz);
        // If column hits river/sea-level edge water (<= 66), elevate gently onto bridge deck (never on mountain waterfalls!)
        if (natY <= 66 && TerrainValidator.isLiquidOrForbiddenSurface(natSurf)) {
            return paintBridgeColumn(world, rx, rz, Math.min(68, Math.max(64, Math.max(targetRoadY, natY + 1))), perpDist, stepIdx);
        }

        // Follow the smooth graded elevation profile directly (prevents jagged checkerboard steps on shores!)
        int gy = targetRoadY;
        int hash = Math.abs(rx * 73856093 ^ rz * 19349663) % 100;
        Material roadMat = resolveAsphaltMaterial(rx, rz, perpDist, stepIdx, hash);

        world.getBlockAt(rx, gy, rz).setType(roadMat, false);
        placed++;

        // Embankment fill underneath if road sits above local dip (capped at 14 blocks to reach solid ground cleanly)
        for (int py = gy - 1; py >= Math.max(world.getMinHeight() + 4, gy - 14); py--) {
            Block below = world.getBlockAt(rx, py, rz);
            if (below.getType().isSolid() && !below.isLiquid() && !TerrainValidator.isVegetationOrAir(below.getType())) {
                break;
            }
            below.setType((py == gy - 1) ? Material.COBBLED_DEEPSLATE : Material.DIRT, false);
            placed++;
        }

        // Clear headroom above road (and trim small hillside cut up to 5 blocks)
        int clearTop = Math.max(gy + 5, natY + 2);
        for (int ay = gy + 1; ay <= clearTop; ay++) {
            Block ab = world.getBlockAt(rx, ay, rz);
            if (!ab.getType().isAir() && !ab.isLiquid()) {
                ab.setType(Material.AIR, false);
            }
        }
        return placed;
    }

    private static Material resolveAsphaltMaterial(int rx, int rz, double perpDist, int stepIdx, int hash) {
        if (perpDist < 0.55 && (stepIdx % 5 == 0 || stepIdx % 5 == 1) && hash > 22) {
            return Material.YELLOW_TERRACOTTA;
        }
        if (perpDist >= 1.65) {
            if (hash < 35) return Material.COARSE_DIRT;
            if (hash < 68) return Material.GRAVEL;
            return Material.TUFF;
        }
        if (hash < 12) return Material.COARSE_DIRT;
        if (hash < 28) return Material.GRAVEL;
        if (hash < 50) return Material.COBBLED_DEEPSLATE;
        if (hash < 70) return Material.TUFF;
        return Material.GRAY_CONCRETE;
    }
}
