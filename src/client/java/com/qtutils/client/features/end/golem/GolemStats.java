package com.qtutils.client.features.end.golem;

import com.qtutils.client.features.end.boss.FightClock;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.StringJoiner;

/**
 * The totals the Golem Tracker keeps over the golems the player hit. A golem the player did no
 * damage to counts for nothing, and only a timed fight counts for the time and the damage per
 * second. The averages are over the last {@link #WINDOW} fights (or spawn waits) only, never over
 * the kill count, which can be set to a very large number by hand. The spawn wait is kept apart,
 * since it is counted for every golem that reaches stage 5 while the player is in the lobby. No
 * game code.
 */
public final class GolemStats {

    /**
     * How many of the latest fights, and of the latest spawn waits, the averages are taken over.
     */
    public static final int WINDOW = 50;
    //A save from before the window had only totals; it is brought in as this many fights at most, so new fights soon move it
    private static final int MIGRATED_FIGHTS = 5;
    private static final String RECENT_DPS = "recent_dps";
    private static final String RECENT_MILLIS = "recent_millis";
    private static final String RECENT_SPAWNS = "recent_spawn_millis";

    private long kills;
    private double highestDps;
    private long highestDamage;
    private final ArrayDeque<Double> recentDps = new ArrayDeque<>();
    private final ArrayDeque<Long> recentMillis = new ArrayDeque<>();
    private final ArrayDeque<Long> recentSpawns = new ArrayDeque<>();

    /**
     * Adds one golem kill.
     *
     * @param damage        the player's damage, 0 if the player did not hit it, which is then ignored
     * @param elapsedMillis how long the fight took in real time
     * @param timed         whether the fight was timed at all
     */
    public void record(long damage, long elapsedMillis, boolean timed) {
        if (damage <= 0) return;
        kills++;
        highestDamage = Math.max(highestDamage, damage);
        if (!timed || elapsedMillis <= 0) return;
        double dps = FightClock.dps(damage, elapsedMillis);
        push(recentDps, dps);
        push(recentMillis, elapsedMillis);
        highestDps = Math.max(highestDps, dps);
    }

    /**
     * Adds how long the player waited from stage 4 to stage 5: the whole stage when it was seen
     * from its start, the time since joining when the lobby was joined during it, and 0 when the
     * lobby was joined at stage 5.
     *
     * @param millis the wait in milliseconds
     */
    public void recordSpawn(long millis) {
        push(recentSpawns, Math.max(0, millis));
    }

    /**
     * Returns the average wait from stage 4 to stage 5 over the last waits.
     *
     * @return the average in milliseconds, 0 if there is none
     */
    public long averageSpawnMillis() {
        return meanWhole(recentSpawns);
    }

    /**
     * Tells whether a spawn wait was ever recorded.
     *
     * @return {@code true} if one was
     */
    public boolean hasSpawns() {
        return !recentSpawns.isEmpty();
    }

    /**
     * Sets the average wait from stage 4 to stage 5. It stands in for the last waits, so later waits
     * move it by their share of the window.
     *
     * @param millis the average in milliseconds
     */
    public void setAverageSpawnMillis(long millis) {
        fill(recentSpawns, Math.max(0, millis));
    }

    /**
     * Returns the golems the player hit and that died.
     *
     * @return the kills
     */
    public long kills() {
        return kills;
    }

    /**
     * Returns the average damage per second over the last timed kills the player hit.
     *
     * @return the average, 0 if there is none
     */
    public double averageDps() {
        if (recentDps.isEmpty()) return 0;
        double sum = 0;
        for (double dps : recentDps) sum += dps;
        return sum / recentDps.size();
    }

    /**
     * Returns the average fight time over the last timed kills the player hit.
     *
     * @return the average in milliseconds, 0 if there is none
     */
    public long averageMillis() {
        return meanWhole(recentMillis);
    }

    /**
     * Returns the best damage per second of one fight.
     *
     * @return the damage per second
     */
    public double highestDps() {
        return highestDps;
    }

    /**
     * Returns the most damage dealt in one fight.
     *
     * @return the damage
     */
    public long highestDamage() {
        return highestDamage;
    }

    /**
     * Sets the kill count. Only the count and the drop rates are affected; the averages are over the
     * last fights and do not depend on it.
     *
     * @param value the kills, 0 or more
     */
    public void setKills(long value) {
        kills = Math.max(0, value);
    }

    /**
     * Sets the average damage per second. It stands in for the last fights, so later fights move it
     * by their share of the window.
     *
     * @param value the average
     */
    public void setAverageDps(double value) {
        fill(recentDps, Math.max(0, value));
    }

    /**
     * Sets the average fight time. It stands in for the last fights, so later fights move it by
     * their share of the window.
     *
     * @param millis the average in milliseconds
     */
    public void setAverageMillis(long millis) {
        fill(recentMillis, Math.max(0, millis));
    }

    /**
     * Sets the best damage per second.
     *
     * @param value the best
     */
    public void setHighestDps(double value) {
        highestDps = Math.max(0, value);
    }

    /**
     * Sets the most damage in one fight.
     *
     * @param value the most
     */
    public void setHighestDamage(long value) {
        highestDamage = Math.max(0, value);
    }

    //Adds a value, dropping the oldest once there are more than the window
    private static <T> void push(ArrayDeque<T> window, T value) {
        window.addLast(value);
        while (window.size() > WINDOW) window.removeFirst();
    }

    //Replaces the window with the same value all through it
    private static <T> void fill(ArrayDeque<T> window, T value) {
        window.clear();
        for (int i = 0; i < WINDOW; i++) window.addLast(value);
    }

    private static long meanWhole(ArrayDeque<Long> window) {
        if (window.isEmpty()) return 0;
        long sum = 0;
        for (long value : window) sum += value;
        return sum / window.size();
    }

    /**
     * Puts everything back to zero.
     */
    public void reset() {
        kills = 0;
        highestDps = 0;
        highestDamage = 0;
        recentDps.clear();
        recentMillis.clear();
        recentSpawns.clear();
    }

    /**
     * Writes the totals into properties.
     *
     * @param properties where to write
     */
    public void save(Properties properties) {
        properties.setProperty("kills", String.valueOf(kills));
        properties.setProperty("highest_dps", String.valueOf(highestDps));
        properties.setProperty("highest_damage", String.valueOf(highestDamage));
        properties.setProperty(RECENT_DPS, join(recentDps));
        properties.setProperty(RECENT_MILLIS, join(recentMillis));
        properties.setProperty(RECENT_SPAWNS, join(recentSpawns));
    }

    /**
     * Reads the totals from properties; a missing or damaged value is zero. A save from before the
     * averages were over the last fights, which holds only totals, is brought in as a few fights at
     * its old average.
     *
     * @param properties where to read
     */
    public void load(Properties properties) {
        kills = whole(properties, "kills");
        highestDps = decimal(properties, "highest_dps");
        highestDamage = whole(properties, "highest_damage");
        recentDps.clear();
        recentMillis.clear();
        recentSpawns.clear();
        if (properties.containsKey(RECENT_DPS) || properties.containsKey(RECENT_MILLIS)
                || properties.containsKey(RECENT_SPAWNS)) {
            for (double value : decimals(properties.getProperty(RECENT_DPS, ""))) push(recentDps, value);
            for (double value : decimals(properties.getProperty(RECENT_MILLIS, ""))) push(recentMillis, (long) value);
            for (double value : decimals(properties.getProperty(RECENT_SPAWNS, ""))) push(recentSpawns, (long) value);
            return;
        }
        long timed = whole(properties, "timed_kills");
        if (timed > 0) {
            int count = (int) Math.min(timed, MIGRATED_FIGHTS);
            double dps = decimal(properties, "dps_sum") / timed;
            long millis = whole(properties, "total_millis") / timed;
            for (int i = 0; i < count; i++) {
                push(recentDps, dps);
                push(recentMillis, millis);
            }
        }
        long spawns = whole(properties, "spawn_count");
        if (spawns > 0) {
            long wait = whole(properties, "spawn_total_millis") / spawns;
            for (long i = 0; i < Math.min(spawns, MIGRATED_FIGHTS); i++) push(recentSpawns, wait);
        }
    }

    private static String join(ArrayDeque<? extends Number> window) {
        StringJoiner joined = new StringJoiner(",");
        for (Number value : window) joined.add(String.valueOf(value));
        return joined.toString();
    }

    //Reads a comma-separated list; anything that is not a finite number is left out
    private static List<Double> decimals(String text) {
        List<Double> values = new ArrayList<>();
        for (String part : text.split(",")) {
            try {
                double value = Double.parseDouble(part.trim());
                if (Double.isFinite(value) && value >= 0) values.add(value);
            } catch (NumberFormatException exception) {
                //Left out
            }
        }
        return values;
    }

    private static long whole(Properties properties, String key) {
        try {
            return Math.max(0, Long.parseLong(properties.getProperty(key, "0").trim()));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private static double decimal(Properties properties, String key) {
        try {
            double value = Double.parseDouble(properties.getProperty(key, "0").trim());
            return Double.isFinite(value) ? Math.max(0, value) : 0;
        } catch (NumberFormatException exception) {
            return 0;
        }
    }
}
