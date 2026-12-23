package com.rustcraft.domain.service;

import com.rustcraft.domain.model.*;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ProgressionAndUpkeepTest {

    @Test
    void levelCurveIsEasyAtLevelOneAndSteepAfterwards() {
        assertThat(ClanLevelCurve.levelForXp(0)).isEqualTo(1);
        assertThat(ClanLevelCurve.levelForXp(99)).isEqualTo(1);
        assertThat(ClanLevelCurve.levelForXp(100)).isEqualTo(2);
        assertThat(ClanLevelCurve.levelForXp(349)).isEqualTo(2);
        assertThat(ClanLevelCurve.levelForXp(350)).isEqualTo(3);
        assertThat(ClanLevelCurve.levelForXp(900)).isEqualTo(4);
        assertThat(ClanLevelCurve.levelForXp(25000)).isEqualTo(ClanLevelCurve.MAX_LEVEL);

        // Span grows strictly harder at each level
        long span1 = ClanLevelCurve.xpRequiredForLevel(2) - ClanLevelCurve.xpRequiredForLevel(1);
        long span2 = ClanLevelCurve.xpRequiredForLevel(3) - ClanLevelCurve.xpRequiredForLevel(2);
        long span3 = ClanLevelCurve.xpRequiredForLevel(4) - ClanLevelCurve.xpRequiredForLevel(3);
        assertThat(span1).isEqualTo(100L);
        assertThat(span2).isGreaterThan(span1);
        assertThat(span3).isGreaterThan(span2);
    }

    @Test
    void baseUpkeepScalesWithFootprintAndCalculatesFullBarrelCoverage() {
        Map<String, Integer> base = Map.of("IRON_INGOT", 5, "OAK_LOG", 16, "COBBLESTONE", 16);
        BaseUpkeepCalculator.BaseFootprint bigBase = new BaseUpkeepCalculator.BaseFootprint(
                180, // +6 OAK_LOG
                150, // +6 COBBLESTONE
                50,  // +2 IRON_INGOT
                8    // +2 IRON_INGOT, +4 OAK_LOG
        );

        Map<String, Integer> costNoDiscount = BaseUpkeepCalculator.calculateCostPerCycle(base, bigBase, 0.0);
        assertThat(costNoDiscount.get("IRON_INGOT")).isEqualTo(9);     // 5 + 2 + 2
        assertThat(costNoDiscount.get("OAK_LOG")).isEqualTo(26);       // 16 + 6 + 4
        assertThat(costNoDiscount.get("COBBLESTONE")).isEqualTo(22);   // 16 + 6

        // 20% discount from UPKEEP_EFFICIENCY Lv2
        Map<String, Integer> discounted = BaseUpkeepCalculator.calculateCostPerCycle(base, bigBase, 0.20);
        assertThat(discounted.get("IRON_INGOT")).isLessThan(costNoDiscount.get("IRON_INGOT"));

        // Full multi-cycle coverage from ALL items in Clan Barrel (10 cycles of wood/stone, 5 cycles of iron)
        Map<String, Integer> barrelStock = Map.of("IRON_INGOT", 45, "OAK_LOG", 260, "COBBLESTONE", 220);
        BaseUpkeepCalculator.UpkeepCoverage cov = BaseUpkeepCalculator.calculateCoverage(costNoDiscount, barrelStock, 1200L);

        assertThat(cov.fullCyclesCovered()).isEqualTo(5);
        assertThat(cov.totalCoveredMillis()).isEqualTo(5L * 1200L * 1000L);
        assertThat(cov.limitingMaterial()).isEqualTo("IRON_INGOT");
        assertThat(cov.missingForOneCycle()).isEmpty();
    }

    @Test
    void customRolesEnforceGranularPermissionsWhileLeaderAlwaysHasAll() {
        UUID clanId = UUID.randomUUID();
        Clan clan = new Clan(clanId, "RustVets", "RV", 1, System.currentTimeMillis());

        UUID leaderId = UUID.randomUUID();
        UUID builderId = UUID.randomUUID();
        clan.addMember(new ClanMember(leaderId, "Leader", clanId, ClanRole.LEADER, 0L, 0L));

        CustomClanRole builderRole = new CustomClanRole(
                UUID.randomUUID(), clanId, "Constructor", "#9BE15D", 40,
                EnumSet.of(ClanPermission.PLACE_LOCKS, ClanPermission.OPEN_LOCKED_CHESTS, ClanPermission.MANAGE_TASKS)
        );
        clan.putCustomRole(builderRole);
        clan.addMember(new ClanMember(builderId, "Builder", clanId, ClanRole.MEMBER, builderRole.getId(), 0L, 0L));

        assertThat(clan.hasPermission(leaderId, ClanPermission.DECLARE_WAR)).isTrue();
        assertThat(clan.hasPermission(builderId, ClanPermission.PLACE_LOCKS)).isTrue();
        assertThat(clan.hasPermission(builderId, ClanPermission.MANAGE_TASKS)).isTrue();
        assertThat(clan.hasPermission(builderId, ClanPermission.DECLARE_WAR)).isFalse();
        assertThat(clan.hasPermission(builderId, ClanPermission.WITHDRAW)).isFalse();
    }
}
