package com.rustcraft.ui;

import java.util.List;
import java.util.Locale;

/**
 * Centralized CustomModelData IDs, custom font icon codepoints, and custom sound keys
 * shared between the plugin and the RustCraft+ Resource Pack (v0.9.0-SNAPSHOT).
 * Pure Java with zero Bukkit dependencies for unit testing.
 */
public final class CustomModelIds {
    private CustomModelIds() {}

    // 11 Special Items (dispatched on clean vanilla base materials)
    public static final int C4_EXPLOSIVE    = 1001; // Material.TNT
    public static final int ADVANCED_KEY    = 1002; // Material.TRIPWIRE_HOOK
    public static final int CLAN_BANNER     = 1003; // Material.RED_BANNER
    public static final int RELIC_BERSERK   = 1004; // Material.ECHO_SHARD
    public static final int DRAGON_EGG_CORE = 1005; // Material.HEART_OF_THE_SEA
    public static final int MEDICAL_SYRINGE = 1006; // Material.AMETHYST_SHARD
    public static final int AIRDROP_FLARE   = 1007; // Material.BLAZE_ROD
    public static final int LANDMINE        = 1008; // Material.HEAVY_WEIGHTED_PRESSURE_PLATE
    public static final int RAID_RADAR      = 1009; // Material.RECOVERY_COMPASS
    public static final int CLAN_HAMMER     = 1010; // Material.BRICK (handheld 3D)
    public static final int CLAN_LOCK       = 1011; // Material.IRON_NUGGET

    // Phase 5 Special Weapons & Combat Gear (dispatched on vanilla items with fallback)
    public static final int RUST_CLEAVER    = 1012; // Material.IRON_AXE
    public static final int SCRAP_BLADE     = 1013; // Material.IRON_SWORD
    public static final int BOLT_CROSSBOW   = 1014; // Material.CROSSBOW
    public static final int FLAMETHROWER    = 1015; // Material.BLAZE_POWDER
    public static final int RIOT_SHIELD     = 1016; // Material.SHIELD
    public static final int HAZMAT_MASK     = 1017; // Material.CHAINMAIL_HELMET

    // Custom Armor Sets (equippable asset_id -> assets/rustcraft/equipment/*.json)
    public static final int HAZMAT_CHESTPLATE = 1018; // Material.CHAINMAIL_CHESTPLATE
    public static final int HAZMAT_LEGGINGS   = 1019; // Material.CHAINMAIL_LEGGINGS
    public static final int HAZMAT_BOOTS      = 1020; // Material.CHAINMAIL_BOOTS
    public static final int SCRAP_HELMET      = 1021; // Material.IRON_HELMET
    public static final int SCRAP_CHESTPLATE  = 1022; // Material.IRON_CHESTPLATE
    public static final int SCRAP_LEGGINGS    = 1023; // Material.IRON_LEGGINGS
    public static final int SCRAP_BOOTS       = 1024; // Material.IRON_BOOTS

    // 10 3D World Block Visuals (dispatched on Material.PAPER inside per-player ItemDisplays)
    public static final int CLAN_CHEST_PROTECTED = 2001;
    public static final int CLAN_CHEST_EXPIRED   = 2002;
    public static final int CLAN_CHEST_DRAGON    = 2003;
    public static final int LOOT_CRATE_MILITARY  = 2004;
    public static final int LOOT_CRATE_COMMON    = 2005;
    public static final int C4_PLANTED           = 2006;
    public static final int PADLOCK_3D           = 2007;
    public static final int LANDMINE_3D          = 2008;
    public static final int LOOT_CRATE_MEDICAL   = 2009;
    public static final int LOOT_CRATE_ELITE     = 2010;

    // Unified Industrial UI Icons (dispatched on semantic vanilla materials for 100% Bedrock fallback)
    public static final int UI_NAV_BACK          = 9131; // Material.ARROW
    public static final int UI_NAV_HOME          = 9132; // Material.OAK_DOOR
    public static final int UI_NAV_CLOSE         = 9133; // Material.BARRIER
    public static final int UI_NAV_PREV          = 9134; // Material.SPECTRAL_ARROW
    public static final int UI_NAV_NEXT          = 9135; // Material.SPECTRAL_ARROW
    public static final int UI_NAV_REFRESH       = 9136; // Material.NETHER_STAR

    public static final int UI_CLAN_INFO         = 9141; // Material.WRITABLE_BOOK
    public static final int UI_CLAN_ROLES        = 9142; // Material.NAME_TAG
    public static final int UI_CLAN_UPKEEP       = 9143; // Material.BARREL
    public static final int UI_CLAN_TREASURY     = 9144; // Material.GOLD_INGOT
    public static final int UI_CLAN_MARKET       = 9145; // Material.EMERALD
    public static final int UI_CLAN_UPGRADES     = 9146; // Material.NETHER_STAR
    public static final int UI_CLAN_WAR          = 9147; // Material.NETHERITE_SWORD
    public static final int UI_CLAN_TASKS        = 9148; // Material.BOOK
    public static final int UI_CLAN_BOARD        = 9149; // Material.OAK_SIGN
    public static final int UI_CLAN_SETTINGS     = 9150; // Material.COMPARATOR

    // Custom bitmap font icons (assets/rustcraft/font/icons.json)
    public static final String FONT_KEY    = "rustcraft:icons";
    public static final String ICON_RAD    = "\uE001";
    public static final String ICON_WAR    = "\uE002";
    public static final String ICON_SHIELD = "\uE003";
    public static final String ICON_ALERT  = "\uE004";
    public static final String ICON_DRAGON = "\uE005";
    public static final String ICON_COIN   = "\uE006";

    // Custom sound event keys (assets/rustcraft/sounds.json)
    public static final String SOUND_RAID_SIREN     = "rustcraft:raid.siren";
    public static final String SOUND_C4_BEEP        = "rustcraft:c4.beep";
    public static final String SOUND_C4_PLANT       = "rustcraft:c4.plant";
    public static final String SOUND_KEYCARD_UNLOCK = "rustcraft:keycard.unlock";
    public static final String SOUND_RADAR_PING     = "rustcraft:radar.ping";
    public static final String SOUND_LOCK_CLICK     = "rustcraft:lock.click";

    public static List<Integer> allModelIds() {
        return List.of(
                C4_EXPLOSIVE, ADVANCED_KEY, CLAN_BANNER, RELIC_BERSERK, DRAGON_EGG_CORE,
                MEDICAL_SYRINGE, AIRDROP_FLARE, LANDMINE, RAID_RADAR, CLAN_HAMMER, CLAN_LOCK,
                RUST_CLEAVER, SCRAP_BLADE, BOLT_CROSSBOW, FLAMETHROWER, RIOT_SHIELD, HAZMAT_MASK,
                HAZMAT_CHESTPLATE, HAZMAT_LEGGINGS, HAZMAT_BOOTS,
                SCRAP_HELMET, SCRAP_CHESTPLATE, SCRAP_LEGGINGS, SCRAP_BOOTS,
                CLAN_CHEST_PROTECTED, CLAN_CHEST_EXPIRED, CLAN_CHEST_DRAGON,
                LOOT_CRATE_MILITARY, LOOT_CRATE_COMMON, C4_PLANTED, PADLOCK_3D, LANDMINE_3D,
                LOOT_CRATE_MEDICAL, LOOT_CRATE_ELITE,
                UI_NAV_BACK, UI_NAV_HOME, UI_NAV_CLOSE, UI_NAV_PREV, UI_NAV_NEXT, UI_NAV_REFRESH,
                UI_CLAN_INFO, UI_CLAN_ROLES, UI_CLAN_UPKEEP, UI_CLAN_TREASURY, UI_CLAN_MARKET,
                UI_CLAN_UPGRADES, UI_CLAN_WAR, UI_CLAN_TASKS, UI_CLAN_BOARD, UI_CLAN_SETTINGS
        );
    }

    public static Integer cmdForSpecialId(String specialId) {
        if (specialId == null) return null;
        return switch (specialId.toUpperCase(Locale.ROOT)) {
            case "C4", "C4_EXPLOSIVE" -> C4_EXPLOSIVE;
            case "KEY", "ADVANCED_KEY" -> ADVANCED_KEY;
            case "BANNER", "CLAN_BANNER" -> CLAN_BANNER;
            case "BERSERK", "RELIC_BERSERK" -> RELIC_BERSERK;
            case "CORE", "DRAGON_EGG_CORE" -> DRAGON_EGG_CORE;
            case "SYRINGE", "MEDICAL_SYRINGE" -> MEDICAL_SYRINGE;
            case "FLARE", "AIRDROP_FLARE" -> AIRDROP_FLARE;
            case "LANDMINE", "MINE" -> LANDMINE;
            case "RADAR", "RAID_RADAR" -> RAID_RADAR;
            case "HAMMER", "CLAN_HAMMER" -> CLAN_HAMMER;
            case "LOCK", "CLAN_LOCK", "PADLOCK" -> CLAN_LOCK;
            case "CLEAVER", "RUST_CLEAVER" -> RUST_CLEAVER;
            case "BLADE", "SCRAP_BLADE" -> SCRAP_BLADE;
            case "CROSSBOW", "BOLT_CROSSBOW" -> BOLT_CROSSBOW;
            case "FLAMETHROWER", "TORCH" -> FLAMETHROWER;
            case "SHIELD", "RIOT_SHIELD" -> RIOT_SHIELD;
            case "HAZMAT", "HAZMAT_MASK" -> HAZMAT_MASK;
            case "HAZMAT_CHEST", "HAZMAT_CHESTPLATE" -> HAZMAT_CHESTPLATE;
            case "HAZMAT_LEGS", "HAZMAT_LEGGINGS" -> HAZMAT_LEGGINGS;
            case "HAZMAT_BOOTS" -> HAZMAT_BOOTS;
            case "SCRAP_HELMET" -> SCRAP_HELMET;
            case "SCRAP_CHEST", "SCRAP_CHESTPLATE" -> SCRAP_CHESTPLATE;
            case "SCRAP_LEGS", "SCRAP_LEGGINGS" -> SCRAP_LEGGINGS;
            case "SCRAP_BOOTS" -> SCRAP_BOOTS;
            default -> null;
        };
    }

    public static String iconMini(String codepoint, String vanillaFallback, boolean useCustomFont) {
        if (useCustomFont && codepoint != null && !codepoint.isEmpty()) {
            return "<white><font:" + FONT_KEY + ">" + codepoint + "</font></white>";
        }
        return vanillaFallback != null ? vanillaFallback : "";
    }

    public static boolean isValidSha1(String sha1) {
        return sha1 != null && sha1.trim().matches("^[0-9a-fA-F]{40}$");
    }
}
