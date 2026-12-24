package com.qtutils.client.features.players;

/**
 * Decides when to check in with the server: every 2 minutes, and sooner for players it has not been
 * asked about, which is mostly after a lobby change. Times are in milliseconds on any one clock.
 */
public final class CheckInTimer {

    private static final long REGULAR_MS = 120_000;
    //The tab list takes a moment to fill, and a lobby left within it is not worth asking about
    private static final long SETTLE_MS = 2_000;
    //The server refuses check-ins closer together than 8 seconds
    private static final long NEW_LOBBY_MS = 10_000;
    //Players joining a busy lobby one by one are asked about together
    private static final long NEWCOMER_MS = 30_000;
    private static final long LOOK_MS = 1_000;

    //Far enough back that everything is due, without overflowing when subtracted
    private long lastCheckIn = Long.MIN_VALUE / 2;
    private long lobbyChange = Long.MIN_VALUE / 2;
    private long lastLook = Long.MIN_VALUE / 2;
    private boolean newLobby;

    public void lobbyChanged(long now) {
        lobbyChange = now;
        newLobby = true;
    }

    /**
     * Tells whether the tab list is worth reading now. At most once a second.
     *
     * @param now the time
     * @return {@code true} if a check-in is possible, which {@link #isDue} then decides
     */
    public boolean shouldLook(long now) {
        if (now - lobbyChange < SETTLE_MS || now - lastLook < LOOK_MS) return false;
        if (now - lastCheckIn < (newLobby ? NEW_LOBBY_MS : NEWCOMER_MS)) return false;
        lastLook = now;
        return true;
    }

    /**
     * Tells whether to check in, right after {@link #shouldLook} said yes.
     *
     * @param now        the time
     * @param hasUnknown {@code true} if a player in the lobby has not been asked about
     * @return {@code true} to check in
     */
    public boolean isDue(long now, boolean hasUnknown) {
        return hasUnknown || now - lastCheckIn >= REGULAR_MS;
    }

    public void checkedIn(long now) {
        lastCheckIn = now;
        newLobby = false;
    }
}
