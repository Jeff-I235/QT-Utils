package com.qtutils.client.features.end.boss;

/**
 * Times one fight, from the spawn, or from when the player first saw the boss if they arrived
 * after it spawned. It keeps both real time and the server's ticks, so the time can be given
 * either way: ticks follow the server's own speed, so lag does not make a fight look longer.
 * No game code.
 */
public final class FightClock {

    private static final long NONE = Long.MIN_VALUE;
    //One server tick on a healthy server
    public static final long MILLIS_PER_TICK = 50;

    private long startedAt = NONE;
    private long startedTick = NONE;
    private boolean fromSpawn;

    /**
     * Starts the clock, unless it is already running.
     *
     * @param nowMillis  the current time in milliseconds
     * @param sawSpawn   whether the player was there for the spawn
     */
    public void start(long nowMillis, boolean sawSpawn) {
        start(nowMillis, NONE, sawSpawn);
    }

    /**
     * Starts the clock in real time and in server ticks, unless it is already running.
     *
     * @param nowMillis the current time in milliseconds
     * @param nowTicks  the server ticks counted so far
     * @param sawSpawn  whether the player was there for the spawn
     */
    public void start(long nowMillis, long nowTicks, boolean sawSpawn) {
        if (startedAt != NONE) return;
        startedAt = nowMillis;
        startedTick = nowTicks;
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
     * Returns how long the fight has lasted, in server ticks written as milliseconds (50 each),
     * or in real time.
     *
     * @param nowMillis the current time in milliseconds
     * @param nowTicks  the server ticks counted so far
     * @param inTicks   whether to count server ticks; real time is used if the clock has none
     * @return the milliseconds, 0 if no fight is being timed
     */
    public long elapsed(long nowMillis, long nowTicks, boolean inTicks) {
        if (!inTicks || startedTick == NONE) return elapsed(nowMillis);
        return startedAt == NONE ? 0 : Math.max(0, nowTicks - startedTick) * MILLIS_PER_TICK;
    }

    /**
     * Stops timing.
     */
    public void reset() {
        startedAt = NONE;
        startedTick = NONE;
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
     * Writes a length of time in whole minutes and seconds, such as {@code 0m 42s} or
     * {@code 7m 5s}.
     *
     * @param millis the time
     * @return the text
     */
    public static String formatMinutes(long millis) {
        long seconds = Math.max(0, millis) / 1000;
        return (seconds / 60) + "m " + (seconds % 60) + "s";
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
