package com.qtutils.client.features.highlight;

/**
 * How one thing is to be highlighted right now.
 *
 * @param mode             what to draw
 * @param rgb              the color, the alpha is ignored
 * @param throughWalls     whether the hitbox box also shows behind blocks
 * @param glowThroughWalls whether the glow does
 */
public record HighlightStyle(HighlightMode mode, int rgb, boolean throughWalls, boolean glowThroughWalls) {

    //The alpha that marks the outline color of a glow blocks hide. The game draws an outline solid whatever its alpha
    private static final int ONLY_IN_SIGHT = 0xFE;

    /**
     * Makes a style whose glow shows through walls, as the game's own does.
     *
     * @param mode         what to draw
     * @param rgb          the color, the alpha is ignored
     * @param throughWalls whether the hitbox box also shows behind blocks
     */
    public HighlightStyle(HighlightMode mode, int rgb, boolean throughWalls) {
        this(mode, rgb, throughWalls, true);
    }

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
     * Returns the color for the glow, marked when blocks should hide it.
     *
     * @return the ARGB value
     */
    public int outlineColor() {
        return glowThroughWalls ? argb() : (rgb & 0xFFFFFF) | (ONLY_IN_SIGHT << 24);
    }

    //Whether a glow's color was marked by a style that does not show through walls
    public static boolean isOnlyInSight(int outlineColor) {
        return outlineColor >>> 24 == ONLY_IN_SIGHT;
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
