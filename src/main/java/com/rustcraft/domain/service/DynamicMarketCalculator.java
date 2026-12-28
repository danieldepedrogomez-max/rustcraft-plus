package com.rustcraft.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class DynamicMarketCalculator {
    private final Map<String, MarketItemState> itemStates = new ConcurrentHashMap<>();
    private final double minMultiplier;
    private final double maxMultiplier;
    private final double sensitivity;

    public DynamicMarketCalculator(double minMultiplier, double maxMultiplier, double sensitivity) {
        this.minMultiplier = minMultiplier;
        this.maxMultiplier = maxMultiplier;
        this.sensitivity = sensitivity > 0 ? sensitivity : 50.0;
    }

    public void registerItem(String material, double baseBuyPrice, double baseSellPrice) {
        String key = material.toUpperCase();
        MarketItemState prev = itemStates.get(key);
        MarketItemState fresh = new MarketItemState(baseBuyPrice, baseSellPrice);
        if (prev != null) {
            fresh.buys = prev.buys;
            fresh.sells = prev.sells;
        }
        itemStates.put(key, fresh);
    }

    public void clearItems() {
        itemStates.clear();
    }

    public void restoreCounts(String material, int buys, int sells) {
        MarketItemState state = itemStates.get(material.toUpperCase());
        if (state != null) {
            state.buys = Math.max(0, buys);
            state.sells = Math.max(0, sells);
        }
    }

    public MarketItemState getState(String material) {
        return itemStates.get(material.toUpperCase());
    }

    public java.util.Set<String> getRegisteredItems() {
        return java.util.Collections.unmodifiableSet(itemStates.keySet());
    }

    public double getCurrentMultiplier(String material) {
        MarketItemState state = itemStates.get(material.toUpperCase());
        if (state == null) return 1.0;
        double delta = (state.buys - state.sells) / sensitivity;
        return Math.clamp(1.0 + delta, minMultiplier, maxMultiplier);
    }

    public BigDecimal getCurrentBuyPrice(String material) {
        MarketItemState state = itemStates.get(material.toUpperCase());
        if (state == null) return BigDecimal.ZERO;

        double delta = (state.buys - state.sells) / sensitivity;
        double multiplier = Math.clamp(1.0 + delta, minMultiplier, maxMultiplier);

        return BigDecimal.valueOf(state.baseBuyPrice * multiplier).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getCurrentSellPrice(String material) {
        MarketItemState state = itemStates.get(material.toUpperCase());
        if (state == null) return BigDecimal.ZERO;

        double delta = (state.buys - state.sells) / sensitivity;
        double multiplier = Math.clamp(1.0 + delta, minMultiplier, maxMultiplier);

        return BigDecimal.valueOf(state.baseSellPrice * multiplier).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Integrates buy price unit-by-unit across the batch so large buy+sell round trips
     * can never exploit price impact to generate infinite money.
     */
    public BigDecimal calculateBatchBuyTotal(String material, int amount) {
        MarketItemState state = itemStates.get(material.toUpperCase());
        if (state == null || amount <= 0 || state.baseBuyPrice <= 0) return BigDecimal.ZERO;
        double total = 0.0;
        int net = state.buys - state.sells;
        for (int i = 0; i < amount; i++) {
            double multiplier = Math.clamp(1.0 + ((net + i) / sensitivity), minMultiplier, maxMultiplier);
            total += state.baseBuyPrice * multiplier;
        }
        return BigDecimal.valueOf(total).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Integrates sell price unit-by-unit across the batch (decreasing net demand per unit).
     */
    public BigDecimal calculateBatchSellTotal(String material, int amount) {
        MarketItemState state = itemStates.get(material.toUpperCase());
        if (state == null || amount <= 0 || state.baseSellPrice <= 0) return BigDecimal.ZERO;
        double total = 0.0;
        int net = state.buys - state.sells;
        for (int i = 0; i < amount; i++) {
            double multiplier = Math.clamp(1.0 + ((net - i) / sensitivity), minMultiplier, maxMultiplier);
            total += state.baseSellPrice * multiplier;
        }
        return BigDecimal.valueOf(total).setScale(2, RoundingMode.HALF_UP);
    }

    public void recordBuy(String material, int amount) {
        MarketItemState state = itemStates.get(material.toUpperCase());
        if (state != null && amount > 0) {
            state.buys += amount;
        }
    }

    public void recordSell(String material, int amount) {
        MarketItemState state = itemStates.get(material.toUpperCase());
        if (state != null && amount > 0) {
            state.sells += amount;
        }
    }

    public static class MarketItemState {
        public final double baseBuyPrice;
        public final double baseSellPrice;
        public int buys = 0;
        public int sells = 0;

        public MarketItemState(double baseBuyPrice, double baseSellPrice) {
            this.baseBuyPrice = baseBuyPrice;
            this.baseSellPrice = baseSellPrice;
        }
    }
}
