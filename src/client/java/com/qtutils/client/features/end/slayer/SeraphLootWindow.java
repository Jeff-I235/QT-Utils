package com.qtutils.client.features.end.slayer;

import java.util.HashSet;
import java.util.Set;

/**
 * Decides which items on the ground a boss dropped: new ones that appear where it died, right when it died. Everybody's
 * drops are visible, and other endermen drop some of the same things. No game code.
 */
public final class SeraphLootWindow {

    //In a recording every drop came within 0.1 s of the death and 3 blocks of the boss; this leaves room for lag
    private static final int OPEN_TICKS = 20;
    private static final int BEFORE_TICKS = 4;
    private static final double REACH = 4.0;

    private final Set<Integer> taken = new HashSet<>();
    //Ticks since the death, or -1 while closed
    private int age = -1;

    //The boss died
    public void open() {
        taken.clear();
        age = 0;
    }

    public void close() {
        age = -1;
    }

    public boolean isOpen() {
        return age >= 0;
    }

    //Called once a tick, after the items were looked at
    public void tick() {
        if (age >= 0 && ++age > OPEN_TICKS) close();
    }

    /**
     * Takes an item if the boss dropped it. Each item is taken once.
     *
     * @param id       its entity id
     * @param itemAge  how many ticks it has been there
     * @param distance how far from where the boss died it is (blocks)
     * @return {@code true} if it is a new drop
     */
    public boolean take(int id, int itemAge, double distance) {
        return isOpen() && itemAge <= age + BEFORE_TICKS && distance <= REACH && taken.add(id);
    }
}
