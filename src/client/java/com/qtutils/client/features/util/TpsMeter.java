package com.qtutils.client.features.util;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Works out the server's ticks per second from its time updates, which come about once every 20
 * server ticks. No game code.
 */
public final class TpsMeter {

    private static final double NANOS_PER_SECOND = 1_000_000_000.0;
    private static final double MAX_TPS = 20.0;
    //How many updates are averaged, and the largest step still taken to be the same server
    private static final int SAMPLES = 8;
    private static final long MAX_STEP = 100;
    //How long without an update before the silence counts against the figure
    private static final long LATE_NANOS = 1_500_000_000L;

    private static final TpsMeter SHARED = new TpsMeter();

    private record Sample(long gameTime, long nanos) {}

    private final Deque<Sample> samples = new ArrayDeque<>();

    //The meter the game feeds
    public static TpsMeter shared() {
        return SHARED;
    }

    /**
     * Notes a time update.
     *
     * @param gameTime the server's tick count
     * @param nanos    when it arrived
     */
    public void onSync(long gameTime, long nanos) {
        Sample last = samples.peekLast();
        //A jump means another server, so the old updates say nothing about this one
        if (last != null && (gameTime <= last.gameTime() || gameTime - last.gameTime() > MAX_STEP)) samples.clear();
        samples.addLast(new Sample(gameTime, nanos));
        while (samples.size() > SAMPLES) samples.removeFirst();
    }

    //Forgets every update
    public void reset() {
        samples.clear();
    }

    /**
     * Returns the ticks per second.
     *
     * @param nanos the time now
     * @return 0 to 20, or -1 until two updates have arrived
     */
    public double tps(long nanos) {
        if (samples.size() < 2) return -1;
        Sample first = samples.getFirst();
        Sample last = samples.getLast();
        long end = nanos - last.nanos() > LATE_NANOS ? nanos : last.nanos();
        if (end <= first.nanos()) return -1;
        return Math.min(MAX_TPS, (last.gameTime() - first.gameTime()) * NANOS_PER_SECOND / (end - first.nanos()));
    }
}
