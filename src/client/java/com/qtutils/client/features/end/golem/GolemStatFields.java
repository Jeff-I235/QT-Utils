package com.qtutils.client.features.end.golem;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The figures of the Golem Tracker that {@code /qt golemstats set} can change, by name. No game code.
 */
public final class GolemStatFields {

    private static final String KILLS = "kills";
    private static final String AVERAGE_DPS = "average_dps";
    private static final String AVERAGE_TIME = "average_time";
    private static final String AVERAGE_SPAWN_TIME = "average_spawn_time";
    private static final String HIGHEST_DPS = "highest_dps";
    private static final String HIGHEST_DAMAGE = "highest_damage";
    private static final String COUNT_SUFFIX = "_count";
    private static final String DROPS_SUFFIX = "_drops";
    private static final double MILLIS_PER_SECOND = 1000.0;

    //Not used: every method is static
    private GolemStatFields() {
    }

    /**
     * Lists every name the command accepts.
     *
     * @return the names, stats first and then the loot
     */
    public static List<String> names() {
        List<String> names = new ArrayList<>(List.of(KILLS, AVERAGE_DPS, AVERAGE_TIME, AVERAGE_SPAWN_TIME,
                HIGHEST_DPS, HIGHEST_DAMAGE));
        for (GolemLootItem item : GolemLootItem.values()) names.add(item.key());
        for (GolemLootItem item : GolemLootItem.values()) {
            if (item.stacks()) names.add(item.key() + DROPS_SUFFIX);
        }
        return names;
    }

    /**
     * Sets one figure.
     *
     * @param stats the stats
     * @param loot  the loot counts
     * @param name  the figure's name; a loot name may end in {@code _count}, or in {@code _drops} for
     *              the kills it dropped in
     * @param value the new value; the average times are in seconds
     * @return {@code null} if it was set, else what was wrong
     */
    public static String set(GolemStats stats, GolemLootTally loot, String name, double value) {
        if (name == null) return "No figure was named.";
        if (Double.isNaN(value) || Double.isInfinite(value) || value < 0) return "The value must be 0 or more.";
        String key = name.toLowerCase(Locale.ROOT);
        if (key.endsWith(COUNT_SUFFIX)) key = key.substring(0, key.length() - COUNT_SUFFIX.length());
        long whole = Math.round(value);
        switch (key) {
            case KILLS -> stats.setKills(whole);
            case AVERAGE_DPS -> stats.setAverageDps(value);
            case AVERAGE_TIME -> stats.setAverageMillis(Math.round(value * MILLIS_PER_SECOND));
            case AVERAGE_SPAWN_TIME -> stats.setAverageSpawnMillis(Math.round(value * MILLIS_PER_SECOND));
            case HIGHEST_DPS -> stats.setHighestDps(value);
            case HIGHEST_DAMAGE -> stats.setHighestDamage(whole);
            default -> {
                boolean dropsOnly = key.endsWith(DROPS_SUFFIX);
                if (dropsOnly) key = key.substring(0, key.length() - DROPS_SUFFIX.length());
                GolemLootItem item = GolemLootItem.fromKey(key);
                if (item == null) return "Unknown figure: " + name;
                if (dropsOnly) {
                    loot.setDrops(item, whole);
                } else {
                    loot.set(item, whole);
                }
            }
        }
        return null;
    }
}
