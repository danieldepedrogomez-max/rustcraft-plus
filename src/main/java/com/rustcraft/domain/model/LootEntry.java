package com.rustcraft.domain.model;

import java.util.Objects;

public class LootEntry {
    private final String material;
    private final int minAmount;
    private final int maxAmount;
    private final double chance; // 0.0 to 1.0

    public LootEntry(String material, int minAmount, int maxAmount, double chance) {
        this.material = Objects.requireNonNull(material, "material cannot be null").toUpperCase();
        this.minAmount = Math.max(1, minAmount);
        this.maxAmount = Math.max(this.minAmount, maxAmount);
        this.chance = Math.max(0.0, Math.min(1.0, chance));
    }

    public String getMaterial() {
        return material;
    }

    public int getMinAmount() {
        return minAmount;
    }

    public int getMaxAmount() {
        return maxAmount;
    }

    public double getChance() {
        return chance;
    }

    public int rollAmount(java.util.random.RandomGenerator random) {
        if (minAmount == maxAmount) return minAmount;
        return minAmount + random.nextInt(maxAmount - minAmount + 1);
    }
}
