package com.rustcraft.domain.service;

/**
 * Progressive, increasingly demanding XP curve for clan leveling (1 -> 10).
 * Level 1 -> 2 is achievable quickly (100 XP, ~1 war win), while higher levels
 * require steep cumulative XP (350, 900, 1900, 3600, 6200...).
 * Pure Java for deterministic unit testing.
 */
public final class ClanLevelCurve {
    public static final int MAX_LEVEL = 10;

    // Cumulative XP thresholds to reach each level (index = level - 1)
    private static final long[] CUMULATIVE_XP = {
            0L,      // Level 1
            100L,    // Level 2  (+100 — fast first level-up)
            350L,    // Level 3  (+250)
            900L,    // Level 4  (+550)
            1900L,   // Level 5  (+1000)
            3600L,   // Level 6  (+1700)
            6200L,   // Level 7  (+2600)
            10000L,  // Level 8  (+3800)
            15500L,  // Level 9  (+5500)
            23000L   // Level 10 (+7500)
    };

    private ClanLevelCurve() {}

    public static long xpRequiredForLevel(int level) {
        int clamped = Math.max(1, Math.min(MAX_LEVEL, level));
        return CUMULATIVE_XP[clamped - 1];
    }

    public static int levelForXp(long totalXp) {
        long safe = Math.max(0L, totalXp);
        int level = 1;
        for (int i = 1; i < CUMULATIVE_XP.length; i++) {
            if (safe >= CUMULATIVE_XP[i]) {
                level = i + 1;
            } else {
                break;
            }
        }
        return level;
    }

    public static long xpIntoCurrentLevel(long totalXp) {
        int lvl = levelForXp(totalXp);
        return Math.max(0L, totalXp - xpRequiredForLevel(lvl));
    }

    public static long xpSpanForCurrentLevel(long totalXp) {
        int lvl = levelForXp(totalXp);
        if (lvl >= MAX_LEVEL) return 0L;
        return xpRequiredForLevel(lvl + 1) - xpRequiredForLevel(lvl);
    }

    public static double progressToNextLevel(long totalXp) {
        int lvl = levelForXp(totalXp);
        if (lvl >= MAX_LEVEL) return 1.0;
        long span = xpSpanForCurrentLevel(totalXp);
        if (span <= 0) return 1.0;
        return Math.max(0.0, Math.min(1.0, (double) xpIntoCurrentLevel(totalXp) / span));
    }

    /**
     * Clan skill points granted when reaching a new level.
     */
    public static int pointsRewardForLevel(int newLevel) {
        if (newLevel <= 1) return 0;
        return newLevel >= 5 ? 3 : 2;
    }
}
