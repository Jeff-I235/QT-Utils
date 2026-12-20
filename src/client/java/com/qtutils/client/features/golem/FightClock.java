package com.qtutils.client.features.golem;

/**
 * Times one golem fight in real time, from the spawn, or from when the player first saw the
 * golem if they arrived after it spawned. No game code.
 */
public final class FightClock {

    private static final long NONE = Long.MIN_VALUE;

    private long startedAt = NONE;
    private boolean fromSpawn;

    /**
     * Starts the clock, unless it is already running.
     *
     * @param nowMillis  the current time in milliseconds
     * @param sawSpawn   whether the player was there for the spawn
     */
    public void start(long nowMillis, boolean sawSpawn) {
        if (startedAt != NONE) return;
        startedAt = nowMillis;
        fromSpawn = sawSpawn;
    }

    /**
     * Tells whether a fight is being timed.
     *
     * @return {@code true} if it is
     */
    public boolean isRunning() {
        return startedAt != NONE;
    }

    /**
     * Tells whether the time covers the whole fight.
     *
     * @return {@code true} if it started at the spawn
     */
    public boolean fromSpawn() {
        return fromSpawn;
    }

    /**
     * Returns how long the fight has lasted.
     *
     * @param nowMillis the current time in milliseconds
     * @return the milliseconds, 0 if no fight is being timed
     */
    public long elapsed(long nowMillis) {
        return startedAt == NONE ? 0 : Math.max(0, nowMillis - startedAt);
    }

    /**
     * Stops timing.
     */
    public void reset() {
        startedAt = NONE;
        fromSpawn = false;
    }

    /**
     * Returns damage per second.
     *
     * @param damage        the damage dealt
     * @param elapsedMillis the time it took
     * @return the damage per second, 0 for no time
     */
    public static double dps(long damage, long elapsedMillis) {
        if (elapsedMillis <= 0) return 0;
        return damage * 1000.0 / elapsedMillis;
    }

    /**
     * Writes a length of time, such as {@code 48.2s} or {@code 1m 12.4s}.
     *
     * @param millis the time
     * @return the text
     */
    public static String format(long millis) {
        long tenths = Math.round(millis / 100.0);
        long minutes = tenths / 600;
        long rest = tenths % 600;
        String seconds = (rest / 10) + "." + (rest % 10) + "s";
        return minutes > 0 ? minutes + "m " + seconds : seconds;
    }
}
