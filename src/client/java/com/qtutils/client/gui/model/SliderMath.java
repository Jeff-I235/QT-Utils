package com.qtutils.client.gui.model;

/**
 * The arithmetic of a whole-number slider: position to value, snapping to the step, and reading a
 * typed number. No game code.
 */
public final class SliderMath {

    private SliderMath() {
    }

    /**
     * Returns where a value sits between the ends.
     *
     * @param value the value
     * @param min   the lowest value
     * @param max   the highest value
     * @return 0 at the lowest value, 1 at the highest
     */
    public static double toRatio(int value, int min, int max) {
        int range = max - min;
        if (range <= 0) return 0.0;
        return Math.max(0.0, Math.min(1.0, (double) (value - min) / range));
    }

    /**
     * Returns the value for a position on the slider, snapped to the step.
     *
     * @param ratio the position, 0 to 1
     * @param min   the lowest value
     * @param max   the highest value
     * @param step  the step between values
     * @return the snapped value
     */
    public static int fromRatio(double ratio, int min, int max, int step) {
        double clamped = Math.max(0.0, Math.min(1.0, ratio));
        return snap(Math.round(min + clamped * (max - min)), min, max, step);
    }

    /**
     * Snaps a value to the nearest step counted from the lowest value, then keeps it in range.
     *
     * @param value the value
     * @param min   the lowest value
     * @param max   the highest value
     * @param step  the step between values
     * @return the snapped value
     */
    public static int snap(long value, int min, int max, int step) {
        int size = Math.max(1, step);
        long steps = Math.round((double) (value - min) / size);
        long snapped = min + steps * size;
        return (int) Math.max(min, Math.min(max, snapped));
    }

    /**
     * Reads a typed whole number.
     *
     * @param text the text, such as {@code 5000} or {@code -3}
     * @return the number, or {@code null} if the text is not one or is too large
     */
    public static Integer parse(String text) {
        if (text == null) return null;
        String trimmed = text.trim();
        if (trimmed.isEmpty() || trimmed.length() > 10) return null;
        try {
            return Integer.valueOf(trimmed);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
