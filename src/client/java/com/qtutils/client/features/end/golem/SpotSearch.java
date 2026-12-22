package com.qtutils.client.features.end.golem;

import java.util.Arrays;

/**
 * Keeps track of which of the six spots were searched for the golem's head and held none. With
 * five of them seen empty, the golem has to be at the sixth, even before its chunks have loaded.
 * No game code.
 */
final class SpotSearch {

    private final boolean[] empty = new boolean[GolemSpot.values().length];

    /**
     * Notes that a spot's blocks were searched and hold no head.
     *
     * @param spot the spot
     */
    void foundEmpty(GolemSpot spot) {
        empty[spot.ordinal()] = true;
    }

    /**
     * Returns the spot the golem must be at: the only one not seen empty, once the other five were.
     *
     * @return the spot, or {@code null} while two or more are still unknown
     */
    GolemSpot lastLeft() {
        GolemSpot left = null;
        for (GolemSpot spot : GolemSpot.values()) {
            if (empty[spot.ordinal()]) continue;
            if (left != null) return null;
            left = spot;
        }
        return left;
    }

    //Forgets what was seen, for a new golem or a new lobby
    void reset() {
        Arrays.fill(empty, false);
    }
}
