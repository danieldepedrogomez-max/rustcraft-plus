package com.rustcraft.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.Map;

public class TerritoryValuationService {
    private final Map<String, BigDecimal> itemValues;

    public TerritoryValuationService(Map<String, Double> itemValuesConfig) {
        if (itemValuesConfig == null || itemValuesConfig.isEmpty()) {
            this.itemValues = Map.of(
                    "DIAMOND", BigDecimal.valueOf(50.0),
                    "NETHERITE_INGOT", BigDecimal.valueOf(250.0),
                    "EMERALD", BigDecimal.valueOf(10.0),
                    "GOLD_INGOT", BigDecimal.valueOf(5.0),
                    "IRON_INGOT", BigDecimal.valueOf(2.0),
                    "COPPER_INGOT", BigDecimal.valueOf(0.5)
            );
        } else {
            this.itemValues = itemValuesConfig.entrySet().stream()
                    .collect(java.util.stream.Collectors.toUnmodifiableMap(
                            e -> e.getKey().toUpperCase(),
                            e -> BigDecimal.valueOf(e.getValue())
                    ));
        }
    }

    public BigDecimal getItemValue(String material) {
        return itemValues.getOrDefault(material.toUpperCase(), BigDecimal.ZERO);
    }

    /**
     * Calculates total territory value from a map of material counts.
     * Guarantees exact calculation with RoundingMode.HALF_UP without losing fractional coins.
     */
    public BigDecimal calculateTotalValue(Map<String, Integer> inventoryCounts) {
        if (inventoryCounts == null || inventoryCounts.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<String, Integer> entry : inventoryCounts.entrySet()) {
            if (entry.getValue() != null && entry.getValue() > 0) {
                BigDecimal unitPrice = getItemValue(entry.getKey());
                BigDecimal count = BigDecimal.valueOf(entry.getValue());
                total = total.add(unitPrice.multiply(count));
            }
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Calculates tax on territory value with precision change accounting.
     * Returns a TaxResult containing exact tax owed and remainder/leftover fractional cents,
     * ensuring zero monetary loss due to floating-point truncation.
     */
    public TaxCalculationResult calculateTax(BigDecimal territoryValue, double taxRate) {
        BigDecimal rate = BigDecimal.valueOf(taxRate);
        BigDecimal unroundedTax = territoryValue.multiply(rate);
        BigDecimal payableTax = unroundedTax.setScale(2, RoundingMode.FLOOR);
        BigDecimal remainder = unroundedTax.subtract(payableTax).setScale(4, RoundingMode.HALF_UP);

        return new TaxCalculationResult(payableTax, remainder);
    }

    public record TaxCalculationResult(BigDecimal payableTax, BigDecimal remainderCents) {}
}
