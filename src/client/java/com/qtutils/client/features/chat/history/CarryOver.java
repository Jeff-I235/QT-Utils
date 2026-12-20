package com.qtutils.client.features.chat.history;

/**
 * Remembers that the server is moving the player to another server through the connection's
 * setup phase, as Hypixel does when it sends a player to another game or lobby. The game then
 * makes a new connection but keeps the chat window as it was, so a connection that follows one
 * is not a fresh join and the saved history must not be put back on top of the chat that is
 * already there. No game code.
 */
public final class CarryOver {

    private static final long NONE = Long.MIN_VALUE;

    private final long windowMillis;
    private long notedAt = NONE;

    /**
     * Creates the flag.
     *
     * @param windowMillis how long after the server's request a new connection still counts as the
     *                     one that follows it
     */
    public CarryOver(long windowMillis) {
        this.windowMillis = windowMillis;
    }

    /**
     * Notes that the server asked to set the connection up again.
     *
     * @param now the current time in epoch milliseconds
     */
    public synchronized void note(long now) {
        notedAt = now;
    }

    /**
     * Asks whether a new connection follows such a request, and uses the request up, so only the
     * first new connection counts.
     *
     * @param now the current time in epoch milliseconds
     * @return {@code true} if the chat window was carried over to this connection
     */
    public synchronized boolean consume(long now) {
        boolean carried = notedAt != NONE && now - notedAt >= 0 && now - notedAt <= windowMillis;
        notedAt = NONE;
        return carried;
    }
}
