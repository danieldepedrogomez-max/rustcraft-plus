package com.rustcraft.domain.model;

import java.util.Locale;

/**
 * 4-tier Rust-inspired loot crate hierarchy for procedural & WorldEdit monuments.
 */
public enum LootCrateTier {
    COMMON("Caja de Chatarra", "Scrap Crate", false, 10800L, 5L),
    MEDICAL("Botiquín Táctico", "Medical Crate", false, 10800L, 10L),
    MILITARY("Caja Militar", "Military Crate", true, 10800L, 25L),
    ELITE("Caja Élite Blindada", "Armored Elite Crate", true, 10800L, 50L);

    private final String nameEs;
    private final String nameEn;
    private final boolean requiresKeycard;
    private final long defaultRespawnSeconds;
    private final long clanXpReward;

    LootCrateTier(String nameEs, String nameEn, boolean requiresKeycard, long defaultRespawnSeconds, long clanXpReward) {
        this.nameEs = nameEs;
        this.nameEn = nameEn;
        this.requiresKeycard = requiresKeycard;
        this.defaultRespawnSeconds = defaultRespawnSeconds;
        this.clanXpReward = clanXpReward;
    }

    public String getDisplayName(boolean spanish) {
        return spanish ? nameEs : nameEn;
    }

    public boolean requiresKeycard() {
        return requiresKeycard;
    }

    public long getDefaultRespawnSeconds() {
        return defaultRespawnSeconds;
    }

    public long getClanXpReward() {
        return clanXpReward;
    }

    public static LootCrateTier fromString(String raw) {
        if (raw == null || raw.isBlank()) return COMMON;
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if ("ADVANCED".equals(upper)) return MILITARY;
        try {
            return LootCrateTier.valueOf(upper);
        } catch (IllegalArgumentException e) {
            return COMMON;
        }
    }
}
