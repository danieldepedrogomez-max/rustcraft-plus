package com.rustcraft.ui;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CustomModelIdsTest {

    @Test
    void allModelIdsArePositiveAndUnique() {
        List<Integer> ids = CustomModelIds.allModelIds();
        Set<Integer> unique = new HashSet<>(ids);

        assertThat(ids).hasSize(72);
        assertThat(unique).as("No overlapping CustomModelData IDs allowed").hasSameSizeAs(ids);
        assertThat(ids).allMatch(id -> id > 0);
    }

    @Test
    void specialIdMappingCoversAllFiveSpecialItems() {
        assertThat(CustomModelIds.cmdForSpecialId("C4_EXPLOSIVE")).isEqualTo(CustomModelIds.C4_EXPLOSIVE);
        assertThat(CustomModelIds.cmdForSpecialId("ADVANCED_KEY")).isEqualTo(CustomModelIds.ADVANCED_KEY);
        assertThat(CustomModelIds.cmdForSpecialId("CLAN_BANNER")).isEqualTo(CustomModelIds.CLAN_BANNER);
        assertThat(CustomModelIds.cmdForSpecialId("RELIC_BERSERK")).isEqualTo(CustomModelIds.RELIC_BERSERK);
        assertThat(CustomModelIds.cmdForSpecialId("DRAGON_EGG_CORE")).isEqualTo(CustomModelIds.DRAGON_EGG_CORE);
        assertThat(CustomModelIds.cmdForSpecialId("MEDICAL_SYRINGE")).isEqualTo(CustomModelIds.MEDICAL_SYRINGE);
        assertThat(CustomModelIds.cmdForSpecialId("AIRDROP_FLARE")).isEqualTo(CustomModelIds.AIRDROP_FLARE);
        assertThat(CustomModelIds.cmdForSpecialId("LANDMINE")).isEqualTo(CustomModelIds.LANDMINE);
        assertThat(CustomModelIds.cmdForSpecialId("RAID_RADAR")).isEqualTo(CustomModelIds.RAID_RADAR);
        assertThat(CustomModelIds.cmdForSpecialId("CLAN_HAMMER")).isEqualTo(CustomModelIds.CLAN_HAMMER);
        assertThat(CustomModelIds.cmdForSpecialId("CLAN_LOCK")).isEqualTo(CustomModelIds.CLAN_LOCK);
        assertThat(CustomModelIds.cmdForSpecialId("RUST_CLEAVER")).isEqualTo(CustomModelIds.RUST_CLEAVER);
        assertThat(CustomModelIds.cmdForSpecialId("SCRAP_BLADE")).isEqualTo(CustomModelIds.SCRAP_BLADE);
        assertThat(CustomModelIds.cmdForSpecialId("BOLT_CROSSBOW")).isEqualTo(CustomModelIds.BOLT_CROSSBOW);
        assertThat(CustomModelIds.cmdForSpecialId("FLAMETHROWER")).isEqualTo(CustomModelIds.FLAMETHROWER);
        assertThat(CustomModelIds.cmdForSpecialId("RIOT_SHIELD")).isEqualTo(CustomModelIds.RIOT_SHIELD);
        assertThat(CustomModelIds.cmdForSpecialId("HAZMAT_MASK")).isEqualTo(CustomModelIds.HAZMAT_MASK);
        assertThat(CustomModelIds.cmdForSpecialId("HAZMAT_CHESTPLATE")).isEqualTo(CustomModelIds.HAZMAT_CHESTPLATE);
        assertThat(CustomModelIds.cmdForSpecialId("HAZMAT_LEGGINGS")).isEqualTo(CustomModelIds.HAZMAT_LEGGINGS);
        assertThat(CustomModelIds.cmdForSpecialId("HAZMAT_BOOTS")).isEqualTo(CustomModelIds.HAZMAT_BOOTS);
        assertThat(CustomModelIds.cmdForSpecialId("SCRAP_HELMET")).isEqualTo(CustomModelIds.SCRAP_HELMET);
        assertThat(CustomModelIds.cmdForSpecialId("SCRAP_CHESTPLATE")).isEqualTo(CustomModelIds.SCRAP_CHESTPLATE);
        assertThat(CustomModelIds.cmdForSpecialId("SCRAP_LEGGINGS")).isEqualTo(CustomModelIds.SCRAP_LEGGINGS);
        assertThat(CustomModelIds.cmdForSpecialId("SCRAP_BOOTS")).isEqualTo(CustomModelIds.SCRAP_BOOTS);
        assertThat(CustomModelIds.cmdForSpecialId("POWER_T60_HELMET")).isEqualTo(CustomModelIds.POWER_T60_HELMET);
        assertThat(CustomModelIds.cmdForSpecialId("POWER_T60_CHESTPLATE")).isEqualTo(CustomModelIds.POWER_T60_CHESTPLATE);
        assertThat(CustomModelIds.cmdForSpecialId("POWER_T60_LEGGINGS")).isEqualTo(CustomModelIds.POWER_T60_LEGGINGS);
        assertThat(CustomModelIds.cmdForSpecialId("POWER_T60_BOOTS")).isEqualTo(CustomModelIds.POWER_T60_BOOTS);
        assertThat(CustomModelIds.cmdForSpecialId("VAULT_VISOR")).isEqualTo(CustomModelIds.VAULT_VISOR);
        assertThat(CustomModelIds.cmdForSpecialId("VAULT_CHESTPLATE")).isEqualTo(CustomModelIds.VAULT_CHESTPLATE);
        assertThat(CustomModelIds.cmdForSpecialId("VAULT_LEGGINGS")).isEqualTo(CustomModelIds.VAULT_LEGGINGS);
        assertThat(CustomModelIds.cmdForSpecialId("VAULT_BOOTS")).isEqualTo(CustomModelIds.VAULT_BOOTS);
        assertThat(CustomModelIds.cmdForSpecialId("OUTLAW_HAT")).isEqualTo(CustomModelIds.OUTLAW_HAT);
        assertThat(CustomModelIds.cmdForSpecialId("OUTLAW_CHESTPLATE")).isEqualTo(CustomModelIds.OUTLAW_CHESTPLATE);
        assertThat(CustomModelIds.cmdForSpecialId("OUTLAW_LEGGINGS")).isEqualTo(CustomModelIds.OUTLAW_LEGGINGS);
        assertThat(CustomModelIds.cmdForSpecialId("OUTLAW_BOOTS")).isEqualTo(CustomModelIds.OUTLAW_BOOTS);
        assertThat(CustomModelIds.cmdForSpecialId("ARCTIC_HOOD")).isEqualTo(CustomModelIds.ARCTIC_HOOD);
        assertThat(CustomModelIds.cmdForSpecialId("ARCTIC_CHESTPLATE")).isEqualTo(CustomModelIds.ARCTIC_CHESTPLATE);
        assertThat(CustomModelIds.cmdForSpecialId("ARCTIC_LEGGINGS")).isEqualTo(CustomModelIds.ARCTIC_LEGGINGS);
        assertThat(CustomModelIds.cmdForSpecialId("ARCTIC_BOOTS")).isEqualTo(CustomModelIds.ARCTIC_BOOTS);
        assertThat(CustomModelIds.cmdForSpecialId("ROADSIGN_HELMET")).isEqualTo(CustomModelIds.ROADSIGN_HELMET);
        assertThat(CustomModelIds.cmdForSpecialId("ROADSIGN_CHESTPLATE")).isEqualTo(CustomModelIds.ROADSIGN_CHESTPLATE);
        assertThat(CustomModelIds.cmdForSpecialId("ROADSIGN_LEGGINGS")).isEqualTo(CustomModelIds.ROADSIGN_LEGGINGS);
        assertThat(CustomModelIds.cmdForSpecialId("ROADSIGN_BOOTS")).isEqualTo(CustomModelIds.ROADSIGN_BOOTS);
        assertThat(CustomModelIds.cmdForSpecialId("ROCKET_LAUNCHER")).isEqualTo(CustomModelIds.ROCKET_LAUNCHER);
        assertThat(CustomModelIds.cmdForSpecialId("ROCKET_AMMO")).isEqualTo(CustomModelIds.ROCKET_AMMO);
        assertThat(CustomModelIds.cmdForSpecialId("UNKNOWN")).isNull();
        assertThat(CustomModelIds.cmdForSpecialId(null)).isNull();
    }

    @Test
    void iconMiniSwitchesBetweenCustomFontAndVanillaFallback() {
        String custom = CustomModelIds.iconMini(CustomModelIds.ICON_WAR, "⚔", true);
        String vanilla = CustomModelIds.iconMini(CustomModelIds.ICON_WAR, "⚔", false);

        assertThat(custom).contains("<font:rustcraft:icons>").contains(CustomModelIds.ICON_WAR).contains("<white>");
        assertThat(vanilla).isEqualTo("⚔");
    }

    @Test
    void sha1ValidatorAcceptsValidHexAndRejectsInvalid() {
        assertThat(CustomModelIds.isValidSha1("0123456789abcdef0123456789abcdef01234567")).isTrue();
        assertThat(CustomModelIds.isValidSha1("ABCDEF0123456789ABCDEF0123456789ABCDEF01")).isTrue();
        assertThat(CustomModelIds.isValidSha1("")).isFalse();
        assertThat(CustomModelIds.isValidSha1("12345")).isFalse();
        assertThat(CustomModelIds.isValidSha1("zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz")).isFalse();
    }
}
