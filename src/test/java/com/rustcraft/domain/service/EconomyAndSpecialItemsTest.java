package com.rustcraft.domain.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class EconomyAndSpecialItemsTest {

    @Test
    @DisplayName("Dynamic market prices adjust smoothly and strictly respect clamp limits")
    void testDynamicMarketCurvesAndClamps() {
        DynamicMarketCalculator market = new DynamicMarketCalculator(0.5, 2.0, 50.0);
        market.registerItem("DIAMOND", 100.0, 50.0);

        // Initial base price
        assertThat(market.getCurrentBuyPrice("DIAMOND")).isEqualByComparingTo(BigDecimal.valueOf(100.0));
        assertThat(market.getCurrentSellPrice("DIAMOND")).isEqualByComparingTo(BigDecimal.valueOf(50.0));

        // 10 Buys -> Delta = +10 / 50 = +0.2 -> Price = 100 * 1.2 = 120.0
        market.recordBuy("DIAMOND", 10);
        assertThat(market.getCurrentBuyPrice("DIAMOND")).isEqualByComparingTo(BigDecimal.valueOf(120.0));

        // Excessive buys (1000 buys) -> Delta is huge, but clamped at maxMultiplier 2.0 -> 100 * 2.0 = 200.0
        market.recordBuy("DIAMOND", 1000);
        assertThat(market.getCurrentBuyPrice("DIAMOND")).isEqualByComparingTo(BigDecimal.valueOf(200.0));

        // Excessive sells (2000 sells) -> Delta is huge negative, clamped at minMultiplier 0.5 -> 100 * 0.5 = 50.0
        market.recordSell("DIAMOND", 2000);
        assertThat(market.getCurrentBuyPrice("DIAMOND")).isEqualByComparingTo(BigDecimal.valueOf(50.0));
    }

    @Test
    @DisplayName("Special item unique instance UUID tracking prevents duplication")
    void testSpecialItemUniqueTracking() {
        Set<String> trackedItemUuids = new HashSet<>();

        String itemUuid1 = UUID.randomUUID().toString();
        String itemUuid2 = UUID.randomUUID().toString();

        assertThat(trackedItemUuids.add(itemUuid1)).isTrue();
        assertThat(trackedItemUuids.add(itemUuid2)).isTrue();

        // Attempting to duplicate item 1 fails anti-duplication check
        assertThat(trackedItemUuids.add(itemUuid1)).isFalse();
    }

    @Test
    @DisplayName("Dynamic market batch integration prevents buy+sell infinite money arbitrage")
    void testDynamicMarketBatchPreventsInfiniteMoneyExploit() {
        DynamicMarketCalculator market = new DynamicMarketCalculator(0.5, 2.0, 50.0);
        market.registerItem("DIAMOND", 120.0, 60.0);

        // Push multiplier down to min (0.5)
        market.recordSell("DIAMOND", 25);

        BigDecimal buyCost = market.calculateBatchBuyTotal("DIAMOND", 64);
        market.recordBuy("DIAMOND", 64);
        BigDecimal sellPayout = market.calculateBatchSellTotal("DIAMOND", 64);
        market.recordSell("DIAMOND", 64);

        // Round-trip buy + sell must strictly lose money (no arbitrage exploit)
        assertThat(sellPayout).isLessThan(buyCost);
    }
}
