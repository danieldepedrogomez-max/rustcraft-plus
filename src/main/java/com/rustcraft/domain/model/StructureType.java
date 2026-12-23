package com.rustcraft.domain.model;

public enum StructureType {
    WATCHTOWER("Torre de Vigilancia", 0.015, 7, 14, 7),
    BUNKER("Búnker Subterráneo", 0.008, 9, 10, 9),
    ABANDONED_CAMP("Campamento Abandonado", 0.020, 11, 5, 11),
    RADTOWN_OUTPOST("Puesto Radtown", 0.010, 11, 7, 11),
    SUPPLY_DEPOT("Almacén de Suministros", 0.012, 13, 7, 11),
    CRASHED_HELI("Helicóptero Estrellado", 0.006, 13, 6, 11),
    GAS_STATION("Gasolinera Oxum", 0.011, 13, 7, 11),
    RADAR_DOME("Cúpula de Radar", 0.005, 13, 15, 13),
    MISSILE_SILO("Silo de Misiles", 0.004, 11, 16, 11),
    CONVOY_WRECK("Convoy Militar", 0.009, 15, 5, 9);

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
