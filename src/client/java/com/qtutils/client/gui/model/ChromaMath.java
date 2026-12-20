package com.qtutils.client.gui.model;

/**
 * The colors of chroma text: a rainbow that slides along the text over time. No game code.
 */
public final class ChromaMath {

    //Milliseconds for the rainbow to go round once
    public static final long PERIOD_MS = 4000;
    //How much the hue (0 to 1) changes from one character to the next
    public static final float STEP = 0.035f;
    //Color strength; below 1 keeps the rainbow readable on a bright background
    public static final float SATURATION = 0.75f;

    private ChromaMath() {}

    /**
     * Returns the color of one character at one moment.
     *
     * @param millis the time in milliseconds
     * @param index  the character's place in the text, from 0
     * @return the color as opaque ARGB
     */
    public static int color(long millis, int index) {
        float hue = (Math.floorMod(millis, PERIOD_MS) / (float) PERIOD_MS) - (index * STEP);
        hue -= (float) Math.floor(hue);
        return new Hsv(hue, SATURATION, 1f).toRgb();
    }
}
