package com.qtutils.client.features.end.golem;

import com.qtutils.client.features.end.boss.FightClock;

import java.util.Properties;

/**
 * The totals the Golem Tracker keeps over every golem the player hit. A golem the player did no
 * damage to counts for nothing, and only a timed fight counts for the time and the damage per
 * second. The spawn wait is kept apart, since it is counted for every golem that reaches stage 5
 * while the player is in the lobby. No game code.
 */
public final class GolemStats {

    private long kills;
    private long timedKills;
    private long totalMillis;
    private double dpsSum;
    private double highestDps;
    private long highestDamage;
    private long spawnCount;
    private long spawnTotalMillis;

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
        timedKills++;
        totalMillis += elapsedMillis;
        double dps = FightClock.dps(damage, elapsedMillis);
        dpsSum += dps;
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
        spawnCount++;
        spawnTotalMillis += Math.max(0, millis);
    }

    /**
     * Returns the average wait from stage 4 to stage 5.
     *
     * @return the average in milliseconds, 0 if there is none
     */
    public long averageSpawnMillis() {
        return spawnCount == 0 ? 0 : spawnTotalMillis / spawnCount;
    }

    /**
     * Tells whether a spawn wait was ever recorded.
     *
     * @return {@code true} if one was
     */
    public boolean hasSpawns() {
        return spawnCount > 0;
    }

    /**
     * Sets the average wait from stage 4 to stage 5. It counts as the average of the waits so far,
     * at least one.
     *
     * @param millis the average in milliseconds
     */
    public void setAverageSpawnMillis(long millis) {
        spawnCount = Math.max(1, spawnCount);
        spawnTotalMillis = Math.max(0, millis) * spawnCount;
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
     * Returns the average damage per second over the timed kills the player hit.
     *
     * @return the average, 0 if there is none
     */
    public double averageDps() {
        return timedKills == 0 ? 0 : dpsSum / timedKills;
    }

    /**
     * Returns the average fight time over the timed kills the player hit.
     *
     * @return the average in milliseconds, 0 if there is none
     */
    public long averageMillis() {
        return timedKills == 0 ? 0 : totalMillis / timedKills;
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
     * Sets the kill count. The averages stay as they are, and from then on count as the average of
     * that many fights, so later fights move them by their share.
     *
     * @param value the kills, 0 or more
     */
    public void setKills(long value) {
        kills = Math.max(0, value);
        if (timedKills == 0) return;
        double dps = averageDps();
        long millis = averageMillis();
        timedKills = Math.max(1, kills);
        dpsSum = dps * timedKills;
        totalMillis = millis * timedKills;
    }

    /**
     * Sets the average damage per second. It counts as the average of the kills so far, at least one.
     *
     * @param value the average
     */
    public void setAverageDps(double value) {
        ensureTimed();
        dpsSum = Math.max(0, value) * timedKills;
    }

    /**
     * Sets the average fight time. It counts as the average of the kills so far, at least one.
     *
     * @param millis the average in milliseconds
     */
    public void setAverageMillis(long millis) {
        ensureTimed();
        totalMillis = Math.max(0, millis) * timedKills;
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

    //An average needs at least one fight behind it
    private void ensureTimed() {
        if (timedKills == 0) timedKills = Math.max(1, kills);
    }

    /**
     * Puts everything back to zero.
     */
    public void reset() {
        kills = 0;
        timedKills = 0;
        totalMillis = 0;
        dpsSum = 0;
        highestDps = 0;
        highestDamage = 0;
        spawnCount = 0;
        spawnTotalMillis = 0;
    }

    /**
     * Writes the totals into properties.
     *
     * @param properties where to write
     */
    public void save(Properties properties) {
        properties.setProperty("kills", String.valueOf(kills));
        properties.setProperty("timed_kills", String.valueOf(timedKills));
        properties.setProperty("total_millis", String.valueOf(totalMillis));
        properties.setProperty("dps_sum", String.valueOf(dpsSum));
        properties.setProperty("highest_dps", String.valueOf(highestDps));
        properties.setProperty("highest_damage", String.valueOf(highestDamage));
        properties.setProperty("spawn_count", String.valueOf(spawnCount));
        properties.setProperty("spawn_total_millis", String.valueOf(spawnTotalMillis));
    }

    /**
     * Reads the totals from properties; a missing or damaged value is zero.
     *
     * @param properties where to read
     */
    public void load(Properties properties) {
        kills = whole(properties, "kills");
        timedKills = whole(properties, "timed_kills");
        totalMillis = whole(properties, "total_millis");
        dpsSum = decimal(properties, "dps_sum");
        highestDps = decimal(properties, "highest_dps");
        highestDamage = whole(properties, "highest_damage");
        spawnCount = whole(properties, "spawn_count");
        spawnTotalMillis = whole(properties, "spawn_total_millis");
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
