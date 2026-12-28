package com.rustcraft.domain.model;

import java.util.Locale;

/**
 * Post-apocalyptic structure catalog for PipirodMC:
 * - Block 1 (SMALL): 6 random worldgen structures (<= 20x20, 3 variants each, random rotation)
 * - Block 2 (MONUMENT): 5 unique fixed-coordinate monuments protected by WorldGuard
 */
public enum StructureType {
    // ==================== BLOCK 1: SMALL (Random generation, max ~20x20) ====================
    GAS_STATION("Gasolinera", StructureCategory.SMALL, 0.012, 18, 10, 18),
    CONVOY_TRUCK("Camión de Convoy", StructureCategory.SMALL, 0.010, 18, 8, 12),
    CRASHED_HELI("Helicóptero Estrellado", StructureCategory.SMALL, 0.008, 18, 9, 16),
    ABANDONED_CAMP("Campamento Abandonado", StructureCategory.SMALL, 0.018, 16, 8, 16),
    WATCHTOWER("Torre de Vigilancia", StructureCategory.SMALL, 0.014, 14, 16, 14),
    SUPPLY_DEPOT("Depósito de Suministros", StructureCategory.SMALL, 0.012, 18, 10, 16),

    // ==================== BLOCK 2: MONUMENTS (Unique fixed coordinates) ====================
    MILITARY_BASE("Base Militar", StructureCategory.MONUMENT, 0.0, 80, 32, 80),
    HOSPITAL("Hospital", StructureCategory.MONUMENT, 0.0, 50, 24, 40),
    ABANDONED_MINE("Mina Abandonada", StructureCategory.MONUMENT, 0.0, 36, 36, 36),
    RUINED_CITY("Ciudad en Ruinas", StructureCategory.MONUMENT, 0.0, 120, 30, 120),
    UNDERGROUND_BUNKER("Búnker Subterráneo", StructureCategory.MONUMENT, 0.0, 40, 28, 40);

    private final String displayName;
    private final StructureCategory category;
    private final double defaultChance;
    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;

    StructureType(String displayName, StructureCategory category, double defaultChance, int sizeX, int sizeY, int sizeZ) {
        this.displayName = displayName;
        this.category = category;
        this.defaultChance = defaultChance;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
    }

    public String getDisplayName() {
        return displayName;
    }

    public StructureCategory getCategory() {
        return category;
    }

    public boolean isSmall() {
        return category == StructureCategory.SMALL;
    }

    public boolean isMonument() {
        return category == StructureCategory.MONUMENT;
    }

    public double getDefaultChance() {
        return defaultChance;
    }

    public int getSizeX() {
        return sizeX;
    }

    public int getSizeY() {
        return sizeY;
    }

    public int getSizeZ() {
        return sizeZ;
    }

    public String getKey() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Parses a structure type name with backward-compatible aliases for legacy DB rows and commands.
     */
    public static StructureType parse(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String norm = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        return switch (norm) {
            case "CONVOY_WRECK", "CONVOY" -> CONVOY_TRUCK;
            case "BUNKER" -> UNDERGROUND_BUNKER;
            case "RADAR_DOME", "MISSILE_SILO", "MILITARY" -> MILITARY_BASE;
            case "RADTOWN_OUTPOST", "CAMP" -> ABANDONED_CAMP;
            case "MINE" -> ABANDONED_MINE;
            case "CITY" -> RUINED_CITY;
            case "HELI" -> CRASHED_HELI;
            case "GAS" -> GAS_STATION;
            case "DEPOT" -> SUPPLY_DEPOT;
            case "TOWER" -> WATCHTOWER;
            default -> {
                try {
                    yield StructureType.valueOf(norm);
                } catch (IllegalArgumentException e) {
                    yield null;
                }
            }
        };
    }
}
