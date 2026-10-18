package com.rustcraft.domain.model;

import java.util.*;
import java.util.random.RandomGenerator;

public class LootTable {
    private final String name;
    private final List<LootEntry> entries;
    private final int minRolls;
    private final int maxRolls;

    public LootTable(String name, List<LootEntry> entries, int minRolls, int maxRolls) {
        this.name = Objects.requireNonNull(name, "name cannot be null");
        this.entries = entries != null ? new ArrayList<>(entries) : new ArrayList<>();
        this.minRolls = Math.max(1, minRolls);
        this.maxRolls = Math.max(this.minRolls, maxRolls);
    }

    public String getName() {
        return name;
    }

    public List<LootEntry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    /**
     * Generates a randomized list of items based on configured entries and chances.
     */
    public Map<String, Integer> generateLoot(RandomGenerator random) {
        Map<String, Integer> result = new LinkedHashMap<>();
        int rolls = minRolls == maxRolls ? minRolls : minRolls + random.nextInt(maxRolls - minRolls + 1);

        List<LootEntry> pool = new ArrayList<>(entries);
        Collections.shuffle(pool);

        int granted = 0;
        for (LootEntry entry : pool) {
            if (granted >= rolls) break;
            if (random.nextDouble() <= entry.getChance()) {
                int count = entry.rollAmount(random);
                result.put(entry.getMaterial(), count);
                granted++;
            }
        }
        return result;
    }
}
