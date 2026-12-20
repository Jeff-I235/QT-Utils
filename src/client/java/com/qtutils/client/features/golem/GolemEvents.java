package com.qtutils.client.features.golem;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Lets the Golem feature tell the Golem Tracker about a kill without the two knowing each other.
 */
public final class GolemEvents {

    /**
     * A golem that died.
     *
     * @param damage        the player's damage, 0 if the player did not hit it
     * @param elapsedMillis how long the fight took in real time
     * @param timed         whether the fight was timed at all
     * @param x             where it died, or {@code NaN} if that is not known
     * @param y             where it died
     * @param z             where it died
     */
    public record Kill(long damage, long elapsedMillis, boolean timed, double x, double y, double z) {

        /**
         * Tells whether the place of death is known.
         *
         * @return {@code true} if there is a place
         */
        public boolean hasPlace() {
            return !Double.isNaN(x) && !Double.isNaN(y) && !Double.isNaN(z);
        }
    }

    private static final List<Consumer<Kill>> LISTENERS = new ArrayList<>();

    /** Not used: every method is static. */
    private GolemEvents() {
    }

    /**
     * Asks to be told about every kill.
     *
     * @param listener what to call
     */
    public static void onKill(Consumer<Kill> listener) {
        LISTENERS.add(listener);
    }

    /**
     * Tells every listener about a kill.
     *
     * @param kill the kill
     */
    public static void killed(Kill kill) {
        for (Consumer<Kill> listener : LISTENERS) listener.accept(kill);
    }
}
