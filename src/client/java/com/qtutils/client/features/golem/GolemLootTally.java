package com.qtutils.client.features.golem;

import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

/**
 * How many of each golem drop the player has found, kept between sessions. No game code.
 */
public final class GolemLootTally {

    private final Map<GolemLootItem, Long> counts = new EnumMap<>(GolemLootItem.class);

    /**
     * Adds found items.
     *
     * @param item  what was found
     * @param count how many, ignored if not above 0
     */
    public void add(GolemLootItem item, int count) {
        if (item == null || count <= 0) return;
        counts.merge(item, (long) count, Long::sum);
    }

    /**
     * Sets how many of an item were found.
     *
     * @param item  the item
     * @param count the count, 0 or more
     */
    public void set(GolemLootItem item, long count) {
        if (item == null) return;
        if (count <= 0) counts.remove(item);
        else counts.put(item, count);
    }

    /**
     * Returns how many of an item were found.
     *
     * @param item the item
     * @return the count
     */
    public long count(GolemLootItem item) {
        return counts.getOrDefault(item, 0L);
    }

    /**
     * Puts every count back to zero.
     */
    public void reset() {
        counts.clear();
    }

    /**
     * Writes the counts into properties.
     *
     * @param properties where to write
     */
    public void save(Properties properties) {
        for (Map.Entry<GolemLootItem, Long> entry : counts.entrySet()) {
            properties.setProperty("loot_" + entry.getKey().key(), String.valueOf(entry.getValue()));
        }
    }

    /**
     * Reads the counts from properties; a missing or damaged value is zero.
     *
     * @param properties where to read
     */
    public void load(Properties properties) {
        counts.clear();
        for (GolemLootItem item : GolemLootItem.values()) {
            String text = properties.getProperty("loot_" + item.key());
            if (text == null) continue;
            try {
                long value = Long.parseLong(text.trim());
                if (value > 0) counts.put(item, value);
            } catch (NumberFormatException exception) {
                //A damaged count is zero
            }
        }
    }
}
