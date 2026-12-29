package com.qtutils.client.features.end.slayer;

/**
 * Follows a Yang Glyph from the boss picking up the beacon until it is broken or goes off. A
 * shield that goes up while the boss holds one calls the throw off. The boss still seems to hold
 * it then, and throws it some time after the shield without picking up another. Times are server
 * ticks. No game code.
 */
public final class GlyphWatch {

    /**
     * Where the glyph is.
     */
    public enum State {
        NONE,
        //In the boss's hands, to be thrown soon
        HELD,
        //In its hands, with no telling when it is thrown
        WAITING,
        //In the air
        THROWN,
        //On the ground
        LANDED
    }

    //How long the boss holds one (2.3 seconds)
    public static final int HOLD_TICKS = 45;
    //About how long one flies (0.6 to 1 seconds)
    public static final int FLIGHT_TICKS = 16;
    //How long one lies on the ground before it kills (5 seconds)
    public static final int FUSE_TICKS = 100;
    //Held longer than this, the throw was called off
    private static final int OVERDUE_TICKS = 55;
    //Held at least this long, one that leaves the boss is its own and not one from a boss beside it
    private static final int READY_TICKS = 35;
    //It can show up in the air a moment after the boss let go
    private static final int LET_GO_TICKS = 3;
    //One that is not found on the ground by now is given up
    private static final int LOST_TICKS = 40;
    //One still on the ground this long after it should have gone off
    private static final int SPENT_TICKS = 10;

    private State state = State.NONE;
    private long tick;
    private long since;
    private boolean holding;
    private boolean shielded;
    private boolean calledOff;
    private long heldSince;
    private long lastHeld;
    //Whether the glyph in its hands has not been thrown yet
    private boolean unthrown;
    private boolean warn;

    /**
     * Takes one tick's look at the boss.
     *
     * @param now    the server tick
     * @param beacon whether it holds a beacon
     * @param shield whether its shield is up
     */
    public void update(long now, boolean beacon, boolean shield) {
        tick = now;
        if (beacon && !holding) {
            heldSince = now;
            unthrown = true;
            calledOff = false;
            if (state != State.THROWN && state != State.LANDED) warn = true;
        }
        //Only a shield that goes up now matters: one that is about to break can still be read as up
        if (beacon && holding && shield && !shielded) calledOff = true;
        if (beacon) lastHeld = now;
        holding = beacon;
        shielded = shield;
        if (state == State.THROWN && now - since > LOST_TICKS) state = State.NONE;
        if (state == State.LANDED && now - since > FUSE_TICKS + SPENT_TICKS) state = State.NONE;
        if (state == State.THROWN || state == State.LANDED) return;
        if (!beacon || !unthrown) state = State.NONE;
        else state = calledOff || now - heldSince > OVERDUE_TICKS ? State.WAITING : State.HELD;
    }

    //Whether the boss may throw now, so a beacon that starts beside it is this glyph
    public boolean mayBeThrown() {
        return unthrown && tick - heldSince >= READY_TICKS && tick - lastHeld <= LET_GO_TICKS;
    }

    //The beacon left the boss's hands
    public void thrown() {
        state = State.THROWN;
        unthrown = false;
        since = tick;
        warn = true;
    }

    //The beacon is on the ground
    public void landed() {
        state = State.LANDED;
        since = tick;
    }

    //The beacon on the ground is gone
    public void gone() {
        state = State.NONE;
    }

    public State state() {
        return state;
    }

    //Whether the player should be warned now; true once when it is picked up and once when it is thrown
    public boolean takeWarning() {
        boolean now = warn;
        warn = false;
        return now;
    }

    //The ticks until it goes off, or -1 if there is no telling
    public long ticksLeft() {
        long left = switch (state) {
            case NONE, WAITING -> -1;
            //The throw is a little late at times, and the time should not go on without it
            case HELD -> Math.max(0, HOLD_TICKS - (tick - heldSince)) + FLIGHT_TICKS + FUSE_TICKS;
            case THROWN -> Math.max(0, FLIGHT_TICKS - (tick - since)) + FUSE_TICKS;
            case LANDED -> Math.max(0, FUSE_TICKS - (tick - since));
        };
        return left;
    }

    //Whether the time is only close, which it is until the glyph lies on the ground
    public boolean isRough() {
        return state != State.LANDED;
    }
}
