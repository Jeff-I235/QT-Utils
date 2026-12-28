package com.qtutils.client.features.end.zealot;

import java.util.ArrayList;
import java.util.List;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * The Zealot kills of the stage going on: what the player saw, cut into slots of about 50 seconds by the jumps of The
 * End's clock, and the total other QTUtils players worked out together, if there is one. That total covers the slots
 * up to one of them, and what the player saw since is added. No game code.
 */
public final class ZealotTally {

    private static final double SLOT_TICKS = 1_000;
    //The most slots the server takes at once
    private static final int MOST_SENT = 40;
    //The server forgets slots older than 180
    private static final int KEPT = 170;
    private static final long NONE = Long.MIN_VALUE;
    //Kills before the player's own estimate is compared with the total, and the most it is taken to be off
    private static final int ENOUGH = 50;
    private static final double MOST_OFF = 3;
    private static final long[] SQUARES = UnseenKills.order();

    /**
     * What the player saw in one slot.
     */
    public static final class Slot {
        private final long number;
        private int seconds;
        private final double[] view = new double[SQUARES.length];
        private final int[] kills = new int[SQUARES.length];
        private int more;

        private Slot(long number) {
            this.number = number;
        }

        //The lobby's clock in thousands of ticks
        public long number() {
            return number;
        }

        public int seconds() {
            return seconds;
        }

        //For how many of the seconds a square was in view, in the map's order
        public int view(int square) {
            return Math.min(seconds, (int) Math.round(view[square]));
        }

        public int kills(int square) {
            return kills[square];
        }

        //The kills outside the map
        public int more() {
            return more;
        }

        public int squares() {
            return SQUARES.length;
        }

        private int seen() {
            int seen = more;
            for (int kill : kills) seen += kill;
            return seen;
        }

        private void addTo(UnseenKills unseen) {
            if (seconds == 0) return;
            for (int square = 0; square < SQUARES.length; square++) {
                unseen.note(SQUARES[square], seconds / 60.0, view[square] / seconds, kills[square]);
            }
        }
    }

    private final TreeMap<Long, Slot> slots = new TreeMap<>();
    //The last slot the server has, and the last one on its way
    private long told = NONE;
    private long telling = NONE;
    //The total of the players together, or -1, from and up to which slot, and whether one of them saw the stage begin
    private int together = -1;
    private long since = NONE;
    private long until = NONE;
    private boolean whole;

    //Starts a new stage
    public void reset() {
        slots.clear();
        told = NONE;
        telling = NONE;
        forgetOthers();
    }

    //Back to only what the player saw
    public void forgetOthers() {
        together = -1;
        until = NONE;
        whole = false;
    }

    /**
     * Notes where the player was for a second.
     *
     * @param clock the lobby's clock, in ticks
     */
    public void watch(long clock, double x, double z) {
        Slot slot = slotAt(clock);
        slot.seconds++;
        for (int square = 0; square < SQUARES.length; square++) slot.view[square] += UnseenKills.seenFrom(SQUARES[square], x, z);
    }

    //Notes a kill that was seen, by where it was
    public void onKill(long clock, double x, double z) {
        Slot slot = slotAt(clock);
        long at = UnseenKills.squareAt(x, z);
        for (int square = 0; square < SQUARES.length; square++) {
            if (SQUARES[square] != at) continue;
            slot.kills[square]++;
            return;
        }
        slot.more++;
    }

    private Slot slotAt(long clock) {
        return slots.computeIfAbsent(Math.round(clock / SLOT_TICKS), Slot::new);
    }

    //The kills the player saw
    public int seen() {
        return seen(slots);
    }

    //The estimate of the kills the player could not see
    public int unseen() {
        return unseen(slots);
    }

    //Whether other players' kills are in the total
    public boolean isTogether() {
        return together >= 0;
    }

    //Whether one of the players together saw the stage begin
    public boolean isWhole() {
        return isTogether() && whole;
    }

    //The best estimate of all the kills
    public int total() {
        if (!isTogether()) return seen() + unseen();
        NavigableMap<Long, Slot> later = slots.tailMap(until, false);
        return together + Math.max(seen(later), (int) Math.round((seen(later) + unseen(later)) * offBy()));
    }

    //How much the player's own estimate was off in the slots the others know too, which it is after them as well
    private double offBy() {
        //One who joined later than the others began can't compare
        if (slots.isEmpty() || since < slots.firstKey()) return 1;
        NavigableMap<Long, Slot> known = slots.headMap(until, true);
        int own = seen(known) + unseen(known);
        return own < ENOUGH ? 1 : Math.clamp((double) together / own, 1 / MOST_OFF, MOST_OFF);
    }

    private static int seen(NavigableMap<Long, Slot> of) {
        int seen = 0;
        for (Slot slot : of.values()) seen += slot.seen();
        return seen;
    }

    private int unseen(NavigableMap<Long, Slot> of) {
        UnseenKills all = new UnseenKills();
        for (Slot slot : slots.values()) slot.addTo(all);
        UnseenKills part = new UnseenKills();
        for (Slot slot : of.values()) slot.addTo(part);
        return (int) Math.round(all.estimateFor(part));
    }

    //Whether there are finished slots the server never heard of
    public boolean isUntold() {
        return told == NONE && telling == NONE && slots.size() > 1;
    }

    /**
     * Gives the slots to send: the finished ones the server does not have, the oldest first. They are sent again
     * until {@link #answered} says they arrived.
     *
     * @return the slots
     */
    public List<Slot> tell() {
        tellNothing();
        List<Slot> untold = new ArrayList<>();
        //The last one is still going on
        for (Slot slot : slots.values()) {
            if (slot.number > told && slot.number < slots.lastKey() && untold.size() < MOST_SENT) untold.add(slot);
        }
        if (!untold.isEmpty()) telling = untold.getLast().number;
        return untold;
    }

    //A check-in goes out without slots, so its answer says nothing about earlier ones that failed
    public void tellNothing() {
        telling = NONE;
    }

    /**
     * Takes in the server's answer to a check-in, which also means that the slots sent with it arrived.
     *
     * @param since the first slot it has
     * @param until the last slot it has
     * @param kills the kills in all of them, or -1 if no other player told any
     * @param whole whether someone saw the stage begin
     */
    public void answered(long since, long until, int kills, boolean whole) {
        if (telling != NONE) told = Math.max(told, telling);
        //The server started again and lost the rest, so it is told once more
        if (startedAgain(since)) {
            told = NONE;
            telling = NONE;
            forgetOthers();
            return;
        }
        heard(since, until, kills, whole);
    }

    private boolean startedAgain(long since) {
        return told != NONE && since > Math.max(slots.firstKey(), slots.lastKey() - KEPT);
    }

    //Takes in what the server says by itself. The next check-in deals with one that started again
    public void heard(long since, long until, int kills, boolean whole) {
        if (startedAgain(since)) return;
        if (kills < 0) {
            forgetOthers();
            return;
        }
        this.together = kills;
        this.since = since;
        this.until = until;
        this.whole = whole;
    }
}
