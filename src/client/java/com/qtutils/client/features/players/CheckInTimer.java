package com.qtutils.client.features.players;

/**
 * Decides when to check in with the server: every 2 minutes, and sooner after a lobby change, when
 * players join or when there is something to tell. Times are in milliseconds on any one clock.
 */
public final class CheckInTimer {

    private static final long REGULAR_MS = 120_000;
    //The tab list takes a moment to fill, and a lobby left within it is not worth asking about
    private static final long SETTLE_MS = 2_000;
    //The server refuses check-ins closer together than 8 seconds
    private static final long SOON_MS = 10_000;
    //Players joining a busy lobby one by one are covered together
    private static final long NEWCOMER_MS = 25_000;
    private static final long LOOK_MS = 1_000;

    //Far enough back that everything is due, without overflowing when subtracted
    private long lastCheckIn = Long.MIN_VALUE / 2;
    private long lobbyChange = Long.MIN_VALUE / 2;
    private long lastLook = Long.MIN_VALUE / 2;
    private boolean soon;

    public void lobbyChanged(long now) {
        lobbyChange = now;
        soon = true;
    }

    //Checks in as soon as the server allows it
    public void hurry() {
        soon = true;
    }

    /**
     * Tells whether the tab list is worth reading now. At most once a second.
     *
     * @param now the time
     * @return {@code true} if a check-in is possible, which {@link #isDue} then decides
     */
    public boolean shouldLook(long now) {
        if (now - lobbyChange < SETTLE_MS || now - lastLook < LOOK_MS) return false;
        if (now - lastCheckIn < (soon ? SOON_MS : NEWCOMER_MS)) return false;
        lastLook = now;
        return true;
    }

    /**
     * Tells whether to check in, right after {@link #shouldLook} said yes.
     *
     * @param now  the time
     * @param news {@code true} if a player joined or something else changed
     * @return {@code true} to check in
     */
    public boolean isDue(long now, boolean news) {
        return soon || news || now - lastCheckIn >= REGULAR_MS;
    }

    public void checkedIn(long now) {
        lastCheckIn = now;
        soon = false;
    }
}
