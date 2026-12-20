package com.qtutils.client.features.util;

/**
 * Counts the server's ticks, so a countdown follows the server's speed and not the player's clock.
 * <p>
 * The server tells the client its time about once a second (every 20 of its own ticks). Each of
 * those updates is counted here as the ticks that passed since the one before. Between updates the
 * count moves on with the client's own ticks, but never past the next expected update, so a laggy
 * server makes the count wait instead of running ahead.
 */
public final class ServerClock {

    //Server ticks between two time updates when the server is healthy
    public static final int TICKS_PER_SYNC = 20;
    //The most ticks one update may count; anything above is taken as a jump, not as elapsed time
    private static final long MAX_SYNC_TICKS = 100;

    private static final ServerClock SHARED = new ServerClock();

    private long confirmed;
    private int sinceSync;
    private int interval = TICKS_PER_SYNC;
    private long lastGameTime;
    private boolean hasGameTime;

    /**
     * Returns the clock the whole mod shares.
     *
     * @return the shared clock
     */
    public static ServerClock shared() {
        return SHARED;
    }

    /**
     * Notes a time update from the server.
     *
     * @param gameTime the server's tick count in the update
     */
    public void onSync(long gameTime) {
        long step = TICKS_PER_SYNC;
        if (hasGameTime) {
            long delta = gameTime - lastGameTime;
            //A value that does not move forward by a sensible amount is not trusted
            if (delta >= 1 && delta <= MAX_SYNC_TICKS) step = delta;
        }
        lastGameTime = gameTime;
        hasGameTime = true;
        confirmed += step;
        sinceSync = 0;
        interval = (int) step;
    }

    /**
     * Moves the count on by one client tick, up to the next expected update.
     */
    public void onClientTick() {
        if (sinceSync < interval) sinceSync++;
    }

    /**
     * Returns the server ticks counted so far. Only differences between two readings mean
     * anything.
     *
     * @return the tick count
     */
    public long ticks() {
        return confirmed + sinceSync;
    }
}
