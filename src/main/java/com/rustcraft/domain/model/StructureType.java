package com.rustcraft.domain.model;

public enum StructureType {
    WATCHTOWER("Torre de Vigilancia", 0.08, 5, 12, 5),
    BUNKER("Búnker Subterráneo", 0.04, 7, 5, 7),
    ABANDONED_CAMP("Campamento Abandonado", 0.12, 6, 4, 6),
    RADTOWN_OUTPOST("Puesto Radtown", 0.05, 8, 6, 8),
    SUPPLY_DEPOT("Almacén de Suministros", 0.06, 9, 5, 9),
    CRASHED_HELI("Sitio de Impacto", 0.03, 7, 4, 7);

    private final String displayName;
    private final double defaultChance;
    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;

    StructureType(String displayName, double defaultChance, int sizeX, int sizeY, int sizeZ) {
        this.displayName = displayName;
        this.defaultChance = defaultChance;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
    }

    public String getDisplayName() {
        return displayName;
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
}
