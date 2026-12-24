package com.qtutils.client.features.render.dark;

import java.util.Map;

/**
 * Decides when the world is drawn again with other shades. Doing so rebuilds every chunk, so while
 * a slider is being dragged it waits for the value to stand still. Other blocks being darkened, as
 * when an area is switched on or left, does not wait.
 */
public final class ShadeSwitch {

    private final int settleTicks;
    private Map<String, Integer> applied = Map.of();
    private Map<String, Integer> wanted = Map.of();
    private int still;

    /**
     * Creates the switch, with no block darkened.
     *
     * @param settleTicks how long a new brightness must stand still, in ticks
     */
    public ShadeSwitch(int settleTicks) {
        this.settleTicks = settleTicks;
    }

    /**
     * Takes the shades wanted this tick.
     *
     * @param shades the darkened blocks with their brightness
     * @return {@code true} if the world should now be drawn with them
     */
    public boolean update(Map<String, Integer> shades) {
        if (shades.equals(wanted)) {
            still++;
        } else {
            wanted = shades;
            still = 0;
        }
        if (wanted.equals(applied)) return false;
        boolean sameBlocks = wanted.keySet().equals(applied.keySet());
        if (sameBlocks && still < settleTicks) return false;
        applied = wanted;
        return true;
    }
}
