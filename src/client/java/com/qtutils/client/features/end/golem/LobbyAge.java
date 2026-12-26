package com.qtutils.client.features.end.golem;

import java.util.Locale;

/**
 * Decides when to say that a lobby in The End is old. Hypixel can restart one from 30 in-game days on,
 * which matters while the golem is at stage 4. It is said once per lobby, as soon as both are true.
 */
public final class LobbyAge {

    private static final long TICKS_PER_DAY = 24_000L;
    private static final long OLD_TICKS = 30 * TICKS_PER_DAY;
    //Right after a join the tab list can still name the last lobby's island (20 ticks = 1 second)
    private static final int SETTLE_TICKS = 60;

    private int ticksInTheEnd;
    private boolean told;

    //Starts over for a new lobby
    public void reset() {
        ticksInTheEnd = 0;
        told = false;
    }

    /**
     * Takes in the lobby's age. Call every tick.
     *
     * @param age      the world's age in ticks
     * @param inTheEnd whether the tab list names The End
     * @param stage4   whether the golem is at stage 4
     * @return {@code true} once, if the lobby is old and at stage 4
     */
    public boolean update(long age, boolean inTheEnd, boolean stage4) {
        ticksInTheEnd = inTheEnd ? ticksInTheEnd + 1 : 0;
        if (told || ticksInTheEnd < SETTLE_TICKS || age < OLD_TICKS || !stage4) return false;
        told = true;
        return true;
    }

    //The chat line, with the age in days
    public static String message(long age) {
        //Cut off, not rounded: 30.99 days is not 31 yet
        double days = age * 10 / TICKS_PER_DAY / 10.0;
        return String.format(Locale.ROOT, "This lobby is %.1f Days old and may restart", days);
    }
}
