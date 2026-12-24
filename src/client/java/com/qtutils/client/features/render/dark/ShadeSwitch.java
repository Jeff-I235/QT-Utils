package com.qtutils.client.features.render.dark;

/**
 * Decides when the world is drawn again with another brightness. Doing so rebuilds every chunk, so
 * while the slider is being dragged it waits for the value to stand still. Turning the shade on or
 * off does not wait.
 */
public final class ShadeSwitch {

    //The brightness that means blocks keep their own look
    public static final int OFF = -1;

    private final int settleTicks;
    private int applied = OFF;
    private int wanted = OFF;
    private int still;

    /**
     * Creates the switch, off.
     *
     * @param settleTicks how long a new brightness must stand still, in ticks
     */
    public ShadeSwitch(int settleTicks) {
        this.settleTicks = settleTicks;
    }

    /**
     * Takes the brightness wanted this tick.
     *
     * @param brightness the brightness, or {@link #OFF}
     * @return {@code true} if the world should now be drawn with it
     */
    public boolean update(int brightness) {
        if (brightness != wanted) {
            wanted = brightness;
            still = 0;
        } else {
            still++;
        }
        if (wanted == applied) return false;
        boolean toggled = wanted == OFF || applied == OFF;
        if (!toggled && still < settleTicks) return false;
        applied = wanted;
        return true;
    }
}
