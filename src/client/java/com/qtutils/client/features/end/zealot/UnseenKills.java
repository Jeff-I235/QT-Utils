package com.qtutils.client.features.end.zealot;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Estimates the Zealots killed out of the player's view. A map says how many die each minute in each
 * part of The End when the lobby is busy. The parts in view show how busy this lobby is compared
 * with that, and the parts out of view are taken to be as busy as those nearest to them. No game code.
 */
public final class UnseenKills {

    //The side of a square of the map, in blocks
    private static final int CELL = 24;
    //Kills a minute in each square: x and z in squares, then the rate. Measured in busy lobbies in
    //December 2026. The server has the same map (ZealotCounts): change both, and the version
    private static final double[] MAP = {
            -31, -13, 3.8, -31, -12, 3.6, -30, -14, 2.5, -30, -13, 2.5, -30, -12, 2.6, -30, -11, 1.9, -29, -14, 1.5,
            -29, -13, 3.0, -29, -12, 2.5, -29, -11, 3.8, -28, -14, 2.0, -28, -13, 2.1, -28, -12, 2.0, -28, -10, 1.1,
            -27, -14, 3.2, -27, -13, 3.0, -27, -12, 4.9, -27, -11, 3.3, -27, -10, 4.8, -27, -9, 0.4, -26, -14, 2.1,
            -26, -13, 0.9, -26, -10, 0.4, -26, -9, 1.1, -26, -8, 0.4, -25, -10, 8.1, -25, -9, 8.1, -25, -8, 1.6,
            -24, -11, 2.9, -24, -10, 10.1, -24, -9, 4.1, -23, -14, 1.5, -23, -13, 1.3, -23, -11, 8.3, -23, -10, 5.6,
            -22, -14, 3.4, -22, -13, 8.7, -22, -12, 11.8, -22, -11, 10.1, -22, -10, 6.4};
    static final int MAP_VERSION = 1;
    //The server shows mobs up to this far away along each axis, so in a square and not in a circle
    private static final double VIEW = 112;
    //How far a square's kills still say something about another's, in squares
    private static final double NEARBY = 1.5;
    //How many expected kills the lobby as a whole weighs against the squares nearby
    private static final double LOBBY_WEIGHT = 3;
    //Expected kills in view before the lobby's own pace is trusted
    private static final double ENOUGH = 5;

    private static final long[] ORDER = new long[MAP.length / 3];

    static {
        for (int index = 0; index < ORDER.length; index++) ORDER[index] = key((int) MAP[index * 3], (int) MAP[index * 3 + 1]);
    }

    //The squares, with the kills a busy lobby would have made in and out of view, and those seen
    private static final class Square {
        final int x;
        final int z;
        final double rate;
        double inView;
        double outOfView;
        int seen;

        Square(int x, int z, double rate) {
            this.x = x;
            this.z = z;
            this.rate = rate;
        }
    }

    private final Map<Long, Square> squares = new HashMap<>();

    public UnseenKills() {
        for (int index = 0; index < MAP.length; index += 3) {
            Square square = new Square((int) MAP[index], (int) MAP[index + 1], MAP[index + 2]);
            squares.put(key(square.x, square.z), square);
        }
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    //The square a place is in, whether the map has it or not
    static long squareAt(double x, double z) {
        return key((int) Math.floor(x / CELL), (int) Math.floor(z / CELL));
    }

    //The map's squares, in the order they are sent in
    static long[] order() {
        return ORDER.clone();
    }

    //The map's squares
    static Set<Long> mapSquares() {
        return new UnseenKills().squares.keySet();
    }

    //The share of a square that is in view from a place
    static double seenFrom(long square, double x, double z) {
        return inView((int) (square >> 32), x) * inView((int) square, z);
    }

    //The share of a square's side within the view, along one axis
    private static double inView(int square, double at) {
        double from = Math.max(square * CELL, at - VIEW);
        double to = Math.min((square + 1) * CELL, at + VIEW);
        return Math.max(0, to - from) / CELL;
    }

    /**
     * Notes a while in one square of the map, in the view of one or several players.
     *
     * @param at      the square
     * @param minutes how long
     * @param share   the share of its kills that were seen
     * @param kills   how many that were
     */
    void note(long at, double minutes, double share, int kills) {
        Square square = squares.get(at);
        square.inView += square.rate * minutes * share;
        square.outOfView += square.rate * minutes * (1 - share);
        square.seen += kills;
    }

    /**
     * Estimates the kills out of view since the count began.
     *
     * @return the estimate, or 0 while too little was in view to tell
     */
    public double estimate() {
        return estimateFor(this);
    }

    /**
     * Estimates the kills out of view during a part of this time, from how busy the lobby was in all of it.
     *
     * @param part the part
     * @return the estimate, or 0 while too little was in view to tell
     */
    double estimateFor(UnseenKills part) {
        double seen = 0;
        double expected = 0;
        for (Square square : squares.values()) {
            seen += square.seen;
            expected += square.inView;
        }
        if (expected < ENOUGH) return 0;
        double lobby = seen / expected;
        double missed = 0;
        for (Square hidden : part.squares.values()) {
            if (hidden.outOfView <= 0) continue;
            double nearSeen = lobby * LOBBY_WEIGHT;
            double nearExpected = LOBBY_WEIGHT;
            for (Square other : squares.values()) {
                double away = Math.hypot(other.x - hidden.x, other.z - hidden.z);
                double weight = Math.exp(-away * away / (2 * NEARBY * NEARBY));
                nearSeen += weight * other.seen;
                nearExpected += weight * other.inView;
            }
            missed += hidden.outOfView * nearSeen / nearExpected;
        }
        return missed;
    }
}
