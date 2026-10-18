package com.rustcraft.domain.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ValuationAndResupplyTest {

    @Test
    @DisplayName("Territory valuation exact calculation and fractional coin change remainder")
    void testTerritoryValuationAndTaxWithRemainder() {
        TerritoryValuationService valuationService = new TerritoryValuationService(Map.of(
                "DIAMOND", 50.0,
                "IRON_INGOT", 2.33,
                "GOLD_INGOT", 5.75,
                "COPPER_INGOT", 0.3333
        ));

        // 3 Diamonds (150.0) + 7 Iron Ingots (16.31) + 1 Gold Ingot (5.75) + 10 Copper (3.333)
        Map<String, Integer> inventory = Map.of(
                "DIAMOND", 3,
                "IRON_INGOT", 7,
                "GOLD_INGOT", 1,
                "COPPER_INGOT", 10
        );

        BigDecimal totalValue = valuationService.calculateTotalValue(inventory);
        // 150.0 + 16.31 + 5.75 + 3.33 = 175.39
        assertThat(totalValue).isEqualByComparingTo(BigDecimal.valueOf(175.39));

        // Tax rate: 3.5% (0.035) -> 175.39 * 0.035 = 6.13865
        TerritoryValuationService.TaxCalculationResult taxResult = valuationService.calculateTax(totalValue, 0.035);

        // Payable tax must be exact cents: 6.13
        assertThat(taxResult.payableTax()).isEqualByComparingTo(BigDecimal.valueOf(6.13));

        // Leftover remainder cents must NOT be discarded: 0.0087
        assertThat(taxResult.remainderCents()).isEqualByComparingTo(BigDecimal.valueOf(0.0087));

        // Invariant: payableTax + remainderCents == unrounded tax (within 4 decimal places)
        BigDecimal reconstituted = taxResult.payableTax().add(taxResult.remainderCents());
        assertThat(reconstituted).isEqualByComparingTo(BigDecimal.valueOf(6.1387));
    }

    @Test
    @DisplayName("Resupply cycle extends protection when resources are present")
    void testResupplyCycleSuccess() {
        Map<String, Integer> required = Map.of(
                "IRON_INGOT", 5,
                "OAK_LOG", 16,
                "BREAD", 8
        );
        long cycleDurationSeconds = 1200L; // 20 minutes
        ResupplyManager resupplyManager = new ResupplyManager(required, cycleDurationSeconds, true);

        Clan clan = new Clan(UUID.randomUUID(), "Spartans", "SPAR", 1, System.currentTimeMillis());
        ClanMember member = new ClanMember(UUID.randomUUID(), "Leonidas", clan.getId(), ClanRole.LEADER, System.currentTimeMillis(), System.currentTimeMillis());
        clan.addMember(member);

        long now = 1000000L;
        // Member active 100 seconds ago (well within 1200s cycle)
        member.setLastSeen(now - 100000L);

        Map<String, Integer> chest = Map.of(
                "IRON_INGOT", 10,
                "OAK_LOG", 64,
                "BREAD", 8
        );

        ResupplyManager.ResupplyCycleResult result = resupplyManager.processCycle(clan, chest, now);
        assertThat(result.status()).isEqualTo(ResupplyManager.ResupplyStatus.EXTENDED);
        assertThat(clan.getResupplyExpiresAt()).isEqualTo(now + (cycleDurationSeconds * 1000L));
    }

    @Test
    @DisplayName("Resupply cycle exempts inactive clans from resource drain")
    void testResupplyExemptWhenInactive() {
        Map<String, Integer> required = Map.of("IRON_INGOT", 5);
        long cycleSeconds = 1200L;
        ResupplyManager resupplyManager = new ResupplyManager(required, cycleSeconds, true);

        Clan clan = new Clan(UUID.randomUUID(), "GhostClan", "GHO", 1, System.currentTimeMillis());
        ClanMember member = new ClanMember(UUID.randomUUID(), "Casper", clan.getId(), ClanRole.LEADER, System.currentTimeMillis(), System.currentTimeMillis());
        clan.addMember(member);

        long now = 50000000L;
        // Member last logged in 2 hours ago (> 1200s cycle)
        member.setLastSeen(now - (7200L * 1000L));

        // Empty chest
        Map<String, Integer> emptyChest = Map.of();

        ResupplyManager.ResupplyCycleResult result = resupplyManager.processCycle(clan, emptyChest, now);
        assertThat(result.status()).isEqualTo(ResupplyManager.ResupplyStatus.EXEMPT_INACTIVE);
    }

    @Test
    @DisplayName("Resupply cycle marks expired and lists exact missing items")
    void testResupplyMissingItemsDetail() {
        Map<String, Integer> required = Map.of(
                "IRON_INGOT", 5,
                "OAK_LOG", 16,
                "BREAD", 8
        );
        ResupplyManager resupplyManager = new ResupplyManager(required, 1200L, true);

        Clan clan = new Clan(UUID.randomUUID(), "ActiveClan", "ACT", 1, System.currentTimeMillis());
        ClanMember member = new ClanMember(UUID.randomUUID(), "Dani", clan.getId(), ClanRole.LEADER, System.currentTimeMillis(), System.currentTimeMillis());
        clan.addMember(member);

        long now = 1000000L;
        member.setLastSeen(now);

        // Chest has some iron and oak, but 0 bread
        Map<String, Integer> partialChest = Map.of(
                "IRON_INGOT", 2,
                "OAK_LOG", 10
        );

        ResupplyManager.ResupplyCycleResult result = resupplyManager.processCycle(clan, partialChest, now);
        assertThat(result.status()).isEqualTo(ResupplyManager.ResupplyStatus.EXPIRED);
        assertThat(clan.getResupplyExpiresAt()).isEqualTo(now);

        Map<String, Integer> missing = result.itemsDetail();
        assertThat(missing).containsEntry("IRON_INGOT", 3);
        assertThat(missing).containsEntry("OAK_LOG", 6);
        assertThat(missing).containsEntry("BREAD", 8);
    }
}
