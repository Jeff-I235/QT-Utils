package com.qtutils.client.server;

import java.util.function.DoubleSupplier;

/**
 * When to open the live connection, and when it counts as broken. Waits are random in part, so that not everyone comes
 * back at once after the server restarts. Times are in milliseconds on any one clock. No game code.
 */
public final class LiveTimer {

    //The server says something every 20 seconds, so this much silence means that the connection is dead
    private static final long SILENT_MS = 50_000;
    //One that held this long worked, and most likely the server or Cloudflare restarted
    private static final long WORKED_MS = 60_000;
    private static final long SOON_MS = 2_000;
    private static final long SOON_SPREAD_MS = 10_000;
    private static final long RETRY_MS = 30_000;
    private static final int MOST_WAIT = 10;
    //An older server does not have it, and is not updated every minute
    private static final long MISSING_MS = 30 * 60_000;

    private final DoubleSupplier random;
    private final Backoff backoff = new Backoff(RETRY_MS, MOST_WAIT);
    private long nextOpen = Long.MIN_VALUE;
    private long openedAt;
    private long heardAt;
    private boolean open;
    //The first try after it broke is a quick one
    private boolean triedSoon;

    /**
     * Creates the timer.
     *
     * @param random numbers from 0 to 1
     */
    public LiveTimer(DoubleSupplier random) {
        this.random = random;
    }

    public synchronized boolean mayOpen(long now) {
        return now >= nextOpen;
    }

    //The connection is being opened
    public synchronized void opening(long now) {
        open = false;
        heardAt = now;
    }

    //The server accepted it
    public synchronized void opened(long now) {
        open = true;
        openedAt = now;
        heardAt = now;
    }

    //Something came in, whatever it was
    public synchronized void heard(long now) {
        heardAt = now;
    }

    //Whether nothing came in for so long that it has to be opened again
    public synchronized boolean isSilent(long now) {
        return now - heardAt >= SILENT_MS;
    }

    //Whether news arrive by themselves right now
    public synchronized boolean isLive(long now) {
        return open && !isSilent(now);
    }

    //Closed on purpose, so it may be opened again right after
    public synchronized void closed() {
        open = false;
    }

    //The connection broke or could not be opened
    public synchronized void broke(long now) {
        if (open && now - openedAt >= WORKED_MS) {
            backoff.succeeded();
            triedSoon = false;
        }
        if (triedSoon) {
            long wait = backoff.failed();
            nextOpen = now + wait + spread(wait / 2);
        } else {
            nextOpen = now + SOON_MS + spread(SOON_SPREAD_MS);
            triedSoon = true;
        }
        open = false;
    }

    //The server has no room and says when to come back
    public synchronized void refused(long now, long waitMs) {
        nextOpen = now + Math.max(RETRY_MS, waitMs) + spread(RETRY_MS);
        open = false;
    }

    //The server does not know about live connections
    public synchronized void missing(long now) {
        nextOpen = now + MISSING_MS;
        open = false;
    }

    private long spread(long most) {
        return (long) (random.getAsDouble() * most);
    }
}
