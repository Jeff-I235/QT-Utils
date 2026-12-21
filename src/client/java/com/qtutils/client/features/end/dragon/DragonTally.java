package com.qtutils.client.features.end.dragon;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * The dragon totals over every session: kills, kills of each dragon, Dragon Essence, and how many
 * of each item dropped and in how many kills. No game code.
 */
public final class DragonTally {

    private static final String KILLS = "kills";
    private static final String KILLS_PREFIX = "kills_";
    private static final String ESSENCE = "dragon_essence";
    private static final String LOOT_PREFIX = "loot_";
    private static final String DROPS_PREFIX = "drops_";

    private long kills;
    private final Map<DragonType, Long> killsByType = new EnumMap<>(DragonType.class);
    private long essence;
    private final Map<String, Long> counts = new HashMap<>();
    private final Map<String, Long> drops = new HashMap<>();

    /**
     * Counts a kill the player did damage in.
     *
     * @param type    the dragon, or {@code null} if not known
     * @param essence the Dragon Essence it gave
     */
    public void recordKill(DragonType type, int essence) {
        kills++;
        if (type != null) killsByType.merge(type, 1L, Long::sum);
        this.essence += Math.max(0, essence);
    }

    /**
     * Adds a drop of one kill.
     *
     * @param item  what dropped
     * @param count how many
     */
    public void add(DragonDrops.Item item, int count) {
        counts.merge(item.key(), (long) Math.max(0, count), Long::sum);
        drops.merge(item.key(), 1L, Long::sum);
    }

    /**
     * Returns the kills the player did damage in.
     *
     * @return the kills
     */
    public long kills() {
        return kills;
    }

    /**
     * Returns the kills of one dragon.
     *
     * @param type the dragon
     * @return the kills
     */
    public long kills(DragonType type) {
        return killsByType.getOrDefault(type, 0L);
    }

    /**
     * Returns the Dragon Essence the leaderboards gave.
     *
     * @return the essence
     */
    public long essence() {
        return essence;
    }

    /**
     * Returns how many of an item dropped.
     *
     * @param item the item
     * @return the count
     */
    public long count(DragonDrops.Item item) {
        return counts.getOrDefault(item.key(), 0L);
    }

    /**
     * Returns the share of kills an item dropped in, in percent.
     *
     * @param item the item
     * @return the drop rate, 0 with no kills
     */
    public double dropRate(DragonDrops.Item item) {
        return kills <= 0 ? 0 : 100.0 * drops.getOrDefault(item.key(), 0L) / kills;
    }

    /**
     * Forgets every total.
     */
    public void reset() {
        kills = 0;
        killsByType.clear();
        essence = 0;
        counts.clear();
        drops.clear();
    }

    /**
     * Writes the totals.
     *
     * @param properties where to write them
     */
    public void save(Properties properties) {
        properties.setProperty(KILLS, Long.toString(kills));
        for (Map.Entry<DragonType, Long> entry : killsByType.entrySet()) {
            properties.setProperty(KILLS_PREFIX + entry.getKey().name().toLowerCase(Locale.ROOT), Long.toString(entry.getValue()));
        }
        properties.setProperty(ESSENCE, Long.toString(essence));
        for (Map.Entry<String, Long> entry : counts.entrySet()) {
            properties.setProperty(LOOT_PREFIX + entry.getKey(), Long.toString(entry.getValue()));
        }
        for (Map.Entry<String, Long> entry : drops.entrySet()) {
            properties.setProperty(DROPS_PREFIX + entry.getKey(), Long.toString(entry.getValue()));
        }
    }

    /**
     * Reads the totals; anything missing or unreadable stays at 0.
     *
     * @param properties where to read them
     */
    public void load(Properties properties) {
        reset();
        kills = number(properties.getProperty(KILLS));
        essence = number(properties.getProperty(ESSENCE));
        for (String name : properties.stringPropertyNames()) {
            long value = number(properties.getProperty(name));
            if (name.startsWith(LOOT_PREFIX) && DragonDrops.byKey(name.substring(LOOT_PREFIX.length())) != null) {
                counts.put(name.substring(LOOT_PREFIX.length()), value);
            } else if (name.startsWith(DROPS_PREFIX) && DragonDrops.byKey(name.substring(DROPS_PREFIX.length())) != null) {
                drops.put(name.substring(DROPS_PREFIX.length()), value);
            } else if (name.startsWith(KILLS_PREFIX)) {
                DragonType type = DragonType.fromName(name.substring(KILLS_PREFIX.length()));
                if (type != null) killsByType.put(type, value);
            }
        }
    }

    private static long number(String text) {
        if (text == null) return 0;
        try {
            return Math.max(0, Long.parseLong(text.trim()));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }
}
