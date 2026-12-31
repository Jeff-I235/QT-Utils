package com.qtutils.client.features.util;

/**
 * The time to the server and back, read from the answers to the game's ping requests. The game sends those only while its
 * network charts are open, but other mods, such as SkyHanni, send them all the time; this mod sends none. The answers
 * can come on another thread. No game code.
 */
public final class ServerPing {

    //Used while nothing asks for the ping
    public static final double UNKNOWN_MILLIS = 80.0;

    //An answer that seems to have taken longer was timed with another clock
    private static final long MAX_MILLIS = 2_000L;
    //An older ping counts as unknown
    private static final long KEPT_MILLIS = 30_000L;
    //How much a new answer changes the average
    private static final double SHARE = 0.1;

    private static final ServerPing SHARED = new ServerPing();

    private double average = -1;
    private long heardAt;

    //The ping the game feeds
    public static ServerPing shared() {
        return SHARED;
    }

    /**
     * Notes an answer.
     *
     * @param sentAt the time written in it, when it was asked for
     * @param now    the time now, on the same clock
     */
    public synchronized void onPong(long sentAt, long now) {
        long took = now - sentAt;
        if (took < 0 || took > MAX_MILLIS) return;
        average = isKnown(now) ? average + (took - average) * SHARE : took;
        heardAt = now;
    }

    /**
     * Returns the ping.
     *
     * @param now the time now
     * @return the ping in milliseconds, {@link #UNKNOWN_MILLIS} if it is not known
     */
    public synchronized double millis(long now) {
        return isKnown(now) ? average : UNKNOWN_MILLIS;
    }

    //Whether the ping was heard lately
    public synchronized boolean isKnown(long now) {
        return average >= 0 && now - heardAt <= KEPT_MILLIS;
    }
}
