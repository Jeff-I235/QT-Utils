package com.qtutils.client.features.end.golem;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Hands the end of a golem fight and the wait for stage 5 from the Golem Tools feature to the
 * Golem Tracker without the two knowing each other. Golem Tools times the fight and the wait and
 * knows where the golem stood; the tracker reads the leaderboard itself and takes the timing from
 * here if it is fresh. So the tracker still
 * counts kills, damage and loot while Golem Tools is off, only without the time and the DPS.
 * No game code.
 */
public final class GolemEvents {

    /**
     * The end of a fight, as Golem Tools saw it.
     *
     * @param elapsedMillis how long the fight took in real time
     * @param timed         whether the fight was timed at all
     * @param x             where the golem died, or {@code NaN} if that is not known
     * @param y             where the golem died
     * @param z             where the golem died
     * @param atMillis      when the fight ended
     */
    public record Fight(long elapsedMillis, boolean timed, double x, double y, double z, long atMillis) {

        /**
         * Tells whether the place of death is known.
         *
         * @return {@code true} if there is a place
         */
        public boolean hasPlace() {
            return !Double.isNaN(x) && !Double.isNaN(y) && !Double.isNaN(z);
        }
    }

    private static Fight last;
    private static final Deque<long[]> SPAWN_WAITS = new ArrayDeque<>();
    //More waits than can pile up between two ticks; older ones are dropped
    private static final int MAX_SPAWN_WAITS = 8;

    private GolemEvents() {
    }

    /**
     * Notes the end of a fight. Called by Golem Tools when the leaderboard arrives.
     *
     * @param fight the fight
     */
    public static synchronized void fightEnded(Fight fight) {
        last = fight;
    }

    /**
     * Notes how long the player waited from stage 4 to stage 5. Called by Golem Tools when stage 5
     * is reached.
     *
     * @param waitMillis the wait in milliseconds
     * @param atMillis   when stage 5 was reached
     */
    public static synchronized void spawnWaited(long waitMillis, long atMillis) {
        if (SPAWN_WAITS.size() >= MAX_SPAWN_WAITS) SPAWN_WAITS.removeFirst();
        SPAWN_WAITS.addLast(new long[]{waitMillis, atMillis});
    }

    /**
     * Takes every spawn wait noted recently. Each can only be taken once.
     *
     * @param nowMillis the current time
     * @param maxAge    how old a wait may be, in milliseconds
     * @return the waits in milliseconds, oldest first
     */
    public static synchronized List<Long> takeSpawnWaits(long nowMillis, long maxAge) {
        List<Long> waits = new ArrayList<>();
        for (long[] wait : SPAWN_WAITS) {
            if (nowMillis >= wait[1] && nowMillis - wait[1] <= maxAge) waits.add(wait[0]);
        }
        SPAWN_WAITS.clear();
        return waits;
    }

    /**
     * Takes the fight that ended last, if it ended recently. It can only be taken once.
     *
     * @param nowMillis the current time
     * @param maxAge    how old it may be, in milliseconds
     * @return the fight, or {@code null} if there is none that recent
     */
    public static synchronized Fight takeRecent(long nowMillis, long maxAge) {
        Fight fight = last;
        last = null;
        if (fight == null || nowMillis - fight.atMillis() > maxAge || nowMillis < fight.atMillis()) return null;
        return fight;
    }
}
