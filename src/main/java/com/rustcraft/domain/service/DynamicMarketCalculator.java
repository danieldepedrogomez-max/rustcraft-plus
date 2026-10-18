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
        itemStates.put(material.toUpperCase(), new MarketItemState(baseBuyPrice, baseSellPrice));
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
