package com.qtutils.client.features.end.golem;

import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

/**
 * How many of each golem drop the player has found, and in how many kills each dropped, kept
 * between sessions. No game code.
 */
public final class GolemLootTally {

    private final Map<GolemLootItem, Long> counts = new EnumMap<>(GolemLootItem.class);
    private final Map<GolemLootItem, Long> drops = new EnumMap<>(GolemLootItem.class);

    /**
     * Adds the drop of one kill.
     *
     * @param item  what was found
     * @param count how many, ignored if not above 0
     */
    public void add(GolemLootItem item, int count) {
        if (item == null || count <= 0) return;
        counts.merge(item, (long) count, Long::sum);
        drops.merge(item, 1L, Long::sum);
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
     * Returns in how many kills an item dropped.
     *
     * @param item the item
     * @return the kills
     */
    public long drops(GolemLootItem item) {
        return drops.getOrDefault(item, 0L);
    }

    /**
     * Returns the share of kills an item dropped in.
     *
     * @param item  the item
     * @param kills the golem kills
     * @return the share in percent, 0 with no kills
     */
    public double dropRate(GolemLootItem item, long kills) {
        if (kills <= 0) return 0;
        return 100.0 * Math.min(drops(item), kills) / kills;
    }

    /**
     * Sets how many of an item were found. An item that drops at most one per kill also takes the
     * count as the kills it dropped in.
     *
     * @param item  the item
     * @param count the count, 0 or more
     */
    public void set(GolemLootItem item, long count) {
        if (item == null) return;
        put(counts, item, count);
        if (!item.stacks()) put(drops, item, count);
    }

    /**
     * Sets in how many kills an item dropped.
     *
     * @param item  the item
     * @param kills the kills, 0 or more
     */
    public void setDrops(GolemLootItem item, long kills) {
        if (item != null) put(drops, item, kills);
    }

    private static void put(Map<GolemLootItem, Long> map, GolemLootItem item, long value) {
        if (value <= 0) map.remove(item);
        else map.put(item, value);
    }

    /**
     * Puts every count back to zero.
     */
    public void reset() {
        counts.clear();
        drops.clear();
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
        for (Map.Entry<GolemLootItem, Long> entry : drops.entrySet()) {
            properties.setProperty("drops_" + entry.getKey().key(), String.valueOf(entry.getValue()));
        }
    }

    /**
     * Reads the counts from properties; a missing or damaged value is zero. A file from before the
     * kills were kept takes the count as the kills for an item that drops at most one per kill.
     *
     * @param properties where to read
     */
    public void load(Properties properties) {
        reset();
        for (GolemLootItem item : GolemLootItem.values()) {
            long count = whole(properties.getProperty("loot_" + item.key()));
            put(counts, item, count);
            String saved = properties.getProperty("drops_" + item.key());
            put(drops, item, saved != null ? whole(saved) : item.stacks() ? 0 : count);
        }
    }

    private static long whole(String text) {
        if (text == null) return 0;
        try {
            return Math.max(0, Long.parseLong(text.trim()));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }
}
