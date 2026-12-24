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
    //How far, in rounds, a gradient is behind from one character to the next
    private static final double GRADIENT_STEP = 0.12;

    private ChromaMath() {}

    //The speed the clock last ran at, and where it was when that speed began, so changing the
    //speed slows or quickens the rainbow from where it is instead of jumping
    private static double speed = 1.0;
    private static long anchorReal;
    private static long anchorScaled;

    /**
     * Returns the color of one character at one moment. The rainbow moves at the theme's Chroma
     * Speed.
     *
     * @param millis the time in milliseconds
     * @param index  the character's place in the text, from 0
     * @return the color as opaque ARGB
     */
    public static int color(long millis, int index) {
        return at(scaled(millis), index);
    }

    /**
     * Returns the same for a rainbow with a speed of its own, whatever the theme's.
     *
     * @param millis  the time in milliseconds
     * @param index   the character's place in the text, from 0
     * @param percent the speed, 100 for normal
     * @return the color as opaque ARGB
     */
    public static int color(long millis, int index, int percent) {
        return at(millis * percent / 100, index);
    }

    /**
     * Returns the color of one character of text that fades from one color to another and back.
     *
     * @param from    the color it starts with, as RGB
     * @param to      the other color, as RGB
     * @param millis  the time in milliseconds
     * @param index   the character's place in the text, from 0
     * @param percent the speed, 100 for as fast as the rainbow
     * @return the color as opaque ARGB
     */
    public static int gradient(int from, int to, long millis, int index, int percent) {
        double turn = Math.floorMod(millis * percent / 100, PERIOD_MS) / (double) PERIOD_MS - index * GRADIENT_STEP;
        double share = (1 - Math.cos(2 * Math.PI * turn)) / 2;
        return 0xFF000000 | mix(from, to, share, 16) | mix(from, to, share, 8) | mix(from, to, share, 0);
    }

    private static int mix(int from, int to, double share, int shift) {
        int start = from >> shift & 0xFF;
        int end = to >> shift & 0xFF;
        return (int) Math.round(start + (end - start) * share) << shift;
    }

    private static int at(long scaled, int index) {
        float hue = (Math.floorMod(scaled, PERIOD_MS) / (float) PERIOD_MS) - (index * STEP);
        hue -= (float) Math.floor(hue);
        return new Hsv(hue, SATURATION, 1f).toRgb();
    }

    //The time on the rainbow's own clock, which runs at the theme's speed
    private static synchronized long scaled(long real) {
        double wanted = GuiTheme.current().chromaSpeed().getValue() / 100.0;
        if (wanted != speed) {
            anchorScaled = anchorScaled + Math.round((real - anchorReal) * speed);
            anchorReal = real;
            speed = wanted;
        }
        return anchorScaled + Math.round((real - anchorReal) * speed);
    }
}
