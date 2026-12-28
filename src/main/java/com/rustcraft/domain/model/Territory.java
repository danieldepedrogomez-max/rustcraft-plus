package com.rustcraft.domain.model;

import java.util.Objects;
import java.util.UUID;

public class Territory {
    private final UUID clanId;
    private String world;
    private int centerX;
    private int centerY;
    private int centerZ;
    private int radius;

    public Territory(UUID clanId, String world, int centerX, int centerY, int centerZ, int radius) {
        this.clanId = Objects.requireNonNull(clanId, "clanId cannot be null");
        this.world = Objects.requireNonNull(world, "world cannot be null");
        this.centerX = centerX;
        this.centerY = centerY;
        this.centerZ = centerZ;
        this.radius = Math.max(1, radius);
    }

    public UUID getClanId() {
        return clanId;
    }

    public String getWorld() {
        return world;
    }

    public void setWorld(String world) {
        this.world = Objects.requireNonNull(world, "world cannot be null");
    }

    public int getCenterX() {
        return centerX;
    }

    public int getCenterY() {
        return centerY;
    }

    public int getCenterZ() {
        return centerZ;
    }

    public void setCenter(String world, int centerX, int centerY, int centerZ) {
        this.world = Objects.requireNonNull(world, "world cannot be null");
        this.centerX = centerX;
        this.centerY = centerY;
        this.centerZ = centerZ;
    }

    public int getRadius() {
        return radius;
    }

    public void setRadius(int radius) {
        this.radius = Math.max(1, radius);
    }

    /**
     * Checks if coordinates fall within the cylindrical/square boundary of the territory.
     * Horizontal (X/Z) distance check using Chebyshev (square) or Euclidean distance.
     * A square claim boundary (max(|dx|, |dz|) <= radius) is standard and intuitive for Minecraft grids.
     */
    public boolean contains(String targetWorld, int x, int y, int z) {
        if (!this.world.equalsIgnoreCase(targetWorld)) {
            return false;
        }
        int dx = Math.abs(this.centerX - x);
        int dz = Math.abs(this.centerZ - z);
        return dx <= this.radius && dz <= this.radius;
    }

    /**
     * Checks if this territory overlaps with another territory.
     */
    public boolean overlapsWith(Territory other) {
        if (other == null || !this.world.equalsIgnoreCase(other.world)) {
            return false;
        }
        int minDistanceX = this.radius + other.radius;
        int minDistanceZ = this.radius + other.radius;
        int actualDistanceX = Math.abs(this.centerX - other.centerX);
        int actualDistanceZ = Math.abs(this.centerZ - other.centerZ);
        return actualDistanceX <= minDistanceX && actualDistanceZ <= minDistanceZ;
    }

    /**
     * Checks if given center and radius would overlap with this territory.
     */
    public boolean wouldOverlap(String targetWorld, int targetX, int targetZ, int targetRadius) {
        if (!this.world.equalsIgnoreCase(targetWorld)) {
            return false;
        }
        int minDistance = this.radius + targetRadius;
        return Math.abs(this.centerX - targetX) <= minDistance && Math.abs(this.centerZ - targetZ) <= minDistance;
    }

    /**
     * Computes the maximum radius this territory can expand to without overlapping {@code other}
     * (keeping at least {@code minGap} blocks strictly between borders).
     * Returns {@link Integer#MAX_VALUE} if {@code other} is null or in another world.
     */
    public int maxRadiusWithoutOverlapping(Territory other, int minGap) {
        if (other == null || !this.world.equalsIgnoreCase(other.world)) {
            return Integer.MAX_VALUE;
        }
        int chebyshevDistance = Math.max(
                Math.abs(this.centerX - other.centerX),
                Math.abs(this.centerZ - other.centerZ)
        );
        return chebyshevDistance - other.radius - Math.max(0, minGap) - 1;
    }

    /**
     * Computes the maximum square radius this territory can expand to without touching
     * an axis-aligned bounding box [boxMinX..boxMaxX, boxMinZ..boxMaxZ] plus {@code minGap} blocks.
     * Returns {@link Integer#MAX_VALUE} if in a different world.
     */
    public int maxRadiusWithoutOverlappingBox(String targetWorld, int boxMinX, int boxMaxX,
                                              int boxMinZ, int boxMaxZ, int minGap) {
        if (targetWorld == null || !this.world.equalsIgnoreCase(targetWorld)) {
            return Integer.MAX_VALUE;
        }
        int pad = Math.max(0, minGap);
        int loX = Math.min(boxMinX, boxMaxX) - pad;
        int hiX = Math.max(boxMinX, boxMaxX) + pad;
        int loZ = Math.min(boxMinZ, boxMaxZ) - pad;
        int hiZ = Math.max(boxMinZ, boxMaxZ) + pad;

        int dx = (this.centerX < loX) ? (loX - this.centerX)
                : (this.centerX > hiX ? (this.centerX - hiX) : 0);
        int dz = (this.centerZ < loZ) ? (loZ - this.centerZ)
                : (this.centerZ > hiZ ? (this.centerZ - hiZ) : 0);
        return Math.max(dx, dz) - 1;
    }

    public boolean isChestLocation(String targetWorld, int x, int y, int z) {
        return this.world.equalsIgnoreCase(targetWorld)
                && this.centerX == x
                && this.centerY == y
                && this.centerZ == z;
    }
}
