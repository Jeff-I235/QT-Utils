package com.qtutils.client.features.golem;

import java.util.Properties;

/**
 * The totals the Golem Tracker keeps over every golem the player hit. A golem the player did no
 * damage to counts for nothing, and only a timed fight counts for the time and the damage per
 * second. No game code.
 */
public final class GolemStats {

    private long kills;
    private long timedKills;
    private long totalMillis;
    private double dpsSum;
    private double highestDps;
    private long highestDamage;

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
     * Sets the kill count.
     *
     * @param value the kills, 0 or more
     */
    public void setKills(long value) {
        kills = Math.max(0, value);
    }

    /**
     * Sets the average damage per second.
     *
     * @param value the average
     */
    public void setAverageDps(double value) {
        ensureTimed();
        dpsSum = Math.max(0, value) * timedKills;
    }

    /**
     * Sets the average fight time.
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
