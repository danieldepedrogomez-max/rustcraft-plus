package com.rustcraft.domain.model;

/**
 * Persisted placed structure instance (small or monument) stored in SQLite (rc_structure_instances).
 */
public record StructureInstance(
        long id,
        String world,
        StructureCategory category,
        String type,
        String variant,
        int x,
        int y,
        int z,
        int chunkX,
        int chunkZ,
        int rotation,
        int minX,
        int minY,
        int minZ,
        int maxX,
        int maxY,
        int maxZ,
        String wgRegion,
        String undoFile,
        long createdAt
) {
    public boolean containsHorizontal(String worldName, int bx, int bz, int margin) {
        if (worldName == null || !worldName.equalsIgnoreCase(world)) return false;
        return bx >= (minX - margin) && bx <= (maxX + margin)
                && bz >= (minZ - margin) && bz <= (maxZ + margin);
    }

    public boolean contains(String worldName, int bx, int by, int bz, int margin) {
        if (!containsHorizontal(worldName, bx, bz, margin)) return false;
        return by >= (minY - margin) && by <= (maxY + margin);
    }

    public StructureInstance withId(long newId) {
        return new StructureInstance(newId, world, category, type, variant,
                x, y, z, chunkX, chunkZ, rotation,
                minX, minY, minZ, maxX, maxY, maxZ,
                wgRegion, undoFile, createdAt);
    }

    public StructureInstance withWgRegion(String newRegion) {
        return new StructureInstance(id, world, category, type, variant,
                x, y, z, chunkX, chunkZ, rotation,
                minX, minY, minZ, maxX, maxY, maxZ,
                newRegion, undoFile, createdAt);
    }
}
