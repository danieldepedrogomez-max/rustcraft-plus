package com.rustcraft.domain.model;

/**
 * Unlockable clan skill-tree upgrades purchased with Clan Points earned through progression & wars.
 */
public enum ClanUpgradeType {
    TERRITORY_EXPANSION(
            "Expansión Territorial", "Territory Expansion",
            "Amplía el radio del territorio (+10/+20/+35 bloques)", "Expands territory radius (+10/+20/+35 blocks)",
            3, new int[]{1, 2, 4}, null, 0
    ),
    UPKEEP_EFFICIENCY(
            "Eficiencia de Mantenimiento", "Upkeep Efficiency",
            "Reduce el coste de mantenimiento (-10%/-20%/-30%)", "Reduces upkeep resource cost (-10%/-20%/-30%)",
            3, new int[]{1, 2, 3}, TERRITORY_EXPANSION, 1
    ),
    FORTIFIED_WALLS(
            "Muros Fortificados", "Fortified Walls",
            "Más fatiga minera enemiga y mecha de TNT (+20/+40/+60 ticks)", "Stronger enemy mining fatigue & longer TNT fuse (+20/+40/+60t)",
            3, new int[]{1, 2, 4}, null, 0
    ),
    WAR_VETERANS(
            "Veteranos de Guerra", "War Veterans",
            "+15%/+30% XP y recompensa por bajas en guerra", "+15%/+30% war XP & kill money bonus",
            2, new int[]{2, 4}, FORTIFIED_WALLS, 1
    ),
    CLAN_CAPACITY(
            "Cuarteles Ampliados", "Expanded Barracks",
            "Aumenta el máximo de miembros (+2/+4/+6)", "Increases maximum clan member cap (+2/+4/+6)",
            3, new int[]{1, 2, 3}, null, 0
    ),
    FAST_TELEPORT(
            "Baliza de Teletransporte", "Fast Teleport Beacon",
            "Reduce la espera de /clan tp (-2s/-4s)", "Reduces /clan tp warmup time (-2s/-4s)",
            2, new int[]{1, 3}, CLAN_CAPACITY, 1
    ),
    TAX_BREAK(
            "Exención Fiscal", "Tax Break",
            "Reduce el impuesto territorial (-25%/-50%)", "Reduces territory cycle tax (-25%/-50%)",
            2, new int[]{2, 3}, UPKEEP_EFFICIENCY, 1
    );

    private final String nameEs;
    private final String nameEn;
    private final String descEs;
    private final String descEn;
    private final int maxLevel;
    private final int[] costsPerLevel;
    private final ClanUpgradeType prerequisite;
    private final int prerequisiteLevel;

    ClanUpgradeType(String nameEs, String nameEn, String descEs, String descEn,
                    int maxLevel, int[] costsPerLevel, ClanUpgradeType prerequisite, int prerequisiteLevel) {
        this.nameEs = nameEs;
        this.nameEn = nameEn;
        this.descEs = descEs;
        this.descEn = descEn;
        this.maxLevel = maxLevel;
        this.costsPerLevel = costsPerLevel;
        this.prerequisite = prerequisite;
        this.prerequisiteLevel = prerequisiteLevel;
    }

    public String getName(boolean es) { return es ? nameEs : nameEn; }
    public String getDescription(boolean es) { return es ? descEs : descEn; }
    public int getMaxLevel() { return maxLevel; }
    public ClanUpgradeType getPrerequisite() { return prerequisite; }
    public int getPrerequisiteLevel() { return prerequisiteLevel; }

    public int getCostForNextLevel(int currentLevel) {
        if (currentLevel < 0 || currentLevel >= maxLevel) return -1;
        return costsPerLevel[currentLevel];
    }

    public int bonusRadius(int level) {
        if (this != TERRITORY_EXPANSION || level <= 0) return 0;
        return switch (Math.min(level, 3)) {
            case 1 -> 10;
            case 2 -> 20;
            default -> 35;
        };
    }

    public double upkeepDiscount(int level) {
        if (this != UPKEEP_EFFICIENCY || level <= 0) return 0.0;
        return Math.min(0.30, level * 0.10);
    }

    public int extraTntFuseTicks(int level) {
        if (this != FORTIFIED_WALLS || level <= 0) return 0;
        return Math.min(3, level) * 20;
    }

    public int extraMiningFatigue(int level) {
        if (this != FORTIFIED_WALLS || level <= 0) return 0;
        return Math.min(3, level);
    }

    public double warBonusMultiplier(int level) {
        if (this != WAR_VETERANS || level <= 0) return 1.0;
        return 1.0 + Math.min(2, level) * 0.15;
    }

    public int extraMembers(int level) {
        if (this != CLAN_CAPACITY || level <= 0) return 0;
        return Math.min(3, level) * 2;
    }

    public int tpReductionSeconds(int level) {
        if (this != FAST_TELEPORT || level <= 0) return 0;
        return Math.min(2, level) * 2;
    }

    public double taxDiscount(int level) {
        if (this != TAX_BREAK || level <= 0) return 0.0;
        return Math.min(0.50, level * 0.25);
    }
}
