package com.qtutils.client.features.highlight;

/**
 * How one thing is to be highlighted right now.
 *
 * @param mode         what to draw
 * @param rgb          the color, the alpha is ignored
 * @param throughWalls whether the hitbox box also shows behind blocks, the glow always does
 */
public record HighlightStyle(HighlightMode mode, int rgb, boolean throughWalls) {

    /**
     * Tells whether anything is drawn.
     *
     * @return {@code false} when the mode is off
     */
    public boolean active() {
        return mode != HighlightMode.OFF;
    }

    /**
     * Tells whether the outline glows.
     *
     * @return {@code true} if it does
     */
    public boolean glows() {
        return mode.glows();
    }

    /**
     * Tells whether the hitbox box is drawn.
     *
     * @return {@code true} if it is
     */
    public boolean boxes() {
        return mode.boxes();
    }

    /**
     * Returns the color with full alpha, as the game's drawing wants it.
     *
     * @return the ARGB value
     */
    public int argb() {
        return rgb | 0xFF000000;
    }
}
