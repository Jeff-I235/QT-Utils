package com.qtutils.client.features.end.slayer;

/**
 * Times the player's own boss: how long it has been alive, and when it has a minute left. A boss that goes out of sight and
 * comes back is the same one. Times are server ticks. No game code.
 */
public final class BossClock {

    //When the player is warned (seconds left)
    public static final int WARN_SECONDS = 60;
    //A boss has 4 minutes. One first seen with less than this left was not seen from its start
    private static final int FRESH_SECONDS = 235;
    private static final double TICKS_A_SECOND = 20;

    private int bossId;
    private long start;
    private boolean fresh;
    private boolean timed;
    private boolean warned;

    //Starts over for a boss that was not followed before
    public void follow(int boss, long now) {
        if (boss == bossId) return;
        bossId = boss;
        start = now;
        fresh = true;
        timed = false;
        warned = false;
    }

    /**
     * Takes the time left from the boss's tag.
     *
     * @param secondsLeft the seconds left, or -1 if the tag was not seen
     * @return {@code true} once, when a minute or less is left
     */
    public boolean update(int secondsLeft) {
        if (secondsLeft < 0) return false;
        if (!timed) fresh = secondsLeft >= FRESH_SECONDS;
        timed = true;
        if (warned || secondsLeft == 0 || secondsLeft > WARN_SECONDS) return false;
        warned = true;
        return true;
    }

    //How many seconds the boss has been alive, or -1 if it was not seen from its start
    public double seconds(long now) {
        return bossId != 0 && fresh && now > start ? (now - start) / TICKS_A_SECOND : -1;
    }

    //Forgets the boss, for another lobby, where ids start over
    public void reset() {
        bossId = 0;
    }
}
