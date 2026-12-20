package com.qtutils.client.features.util;

import java.util.Locale;

/**
 * A countdown measured in server ticks. Start it with a number of ticks and read how many are
 * left. It slows down with the server instead of using the player's clock, so lag does not make
 * it end early.
 */
public final class TickCountdown {

    private enum State { IDLE, RUNNING, FINISHED }

    private final ServerClock clock;
    private State state = State.IDLE;
    private long endTick;

    /**
     * Creates a countdown that is not running.
     *
     * @param clock the clock to count on
     */
    public TickCountdown(ServerClock clock) {
        this.clock = clock;
    }

    /**
     * Starts, or restarts, the countdown.
     *
     * @param ticks how many server ticks to count (20 ticks is one second on a healthy server)
     */
    public void start(long ticks) {
        endTick = clock.ticks() + Math.max(0, ticks);
        state = State.RUNNING;
    }

    /**
     * Stops the countdown without finishing it.
     */
    public void cancel() {
        state = State.IDLE;
    }

    private void refresh() {
        if (state == State.RUNNING && clock.ticks() >= endTick) state = State.FINISHED;
    }

    /**
     * Tells whether the countdown is counting.
     *
     * @return {@code true} while there is time left
     */
    public boolean isRunning() {
        refresh();
        return state == State.RUNNING;
    }

    /**
     * Tells whether the countdown ran out since it was started.
     *
     * @return {@code true} once it reached zero
     */
    public boolean isFinished() {
        refresh();
        return state == State.FINISHED;
    }

    /**
     * Returns the server ticks left.
     *
     * @return the ticks left, zero when not running
     */
    public long remainingTicks() {
        refresh();
        return state == State.RUNNING ? endTick - clock.ticks() : 0;
    }

    /**
     * Returns the time left, on a healthy server's clock.
     *
     * @return the seconds left
     */
    public double remainingSeconds() {
        return remainingTicks() / (double) ServerClock.TICKS_PER_SYNC;
    }

    /**
     * Writes the time left with one decimal, like {@code 7.3s}.
     *
     * @return the time left as text
     */
    public String format() {
        return format(remainingTicks());
    }

    /**
     * Writes a number of ticks as seconds with one decimal.
     *
     * @param ticks the ticks
     * @return the text, like {@code 7.3s}
     */
    public static String format(long ticks) {
        //Whole tenths, rounded up, so the text never shows 0.0s while time is left
        long tenths = (Math.max(0, ticks) * 10 + ServerClock.TICKS_PER_SYNC - 1) / ServerClock.TICKS_PER_SYNC;
        return String.format(Locale.ROOT, "%d.%ds", tenths / 10, tenths % 10);
    }
}
