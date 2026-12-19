package com.qtutils.client.gui.model;

import java.util.Arrays;

/**
 * Watches key presses for the Konami Code: up, up, down, down, left, right, left, right, B, A.
 * Shift, Control, Alt and similar keys are ignored, so holding one does not break the code. No
 * game code.
 */
public final class KonamiTracker {

    /** GLFW code of the up arrow. */
    public static final int KEY_UP = 265;
    /** GLFW code of the down arrow. */
    public static final int KEY_DOWN = 264;
    /** GLFW code of the left arrow. */
    public static final int KEY_LEFT = 263;
    /** GLFW code of the right arrow. */
    public static final int KEY_RIGHT = 262;
    /** GLFW code of the B key. */
    public static final int KEY_B = 66;
    /** GLFW code of the A key. */
    public static final int KEY_A = 65;

    private static final int[] CODE = {
            KEY_UP, KEY_UP, KEY_DOWN, KEY_DOWN, KEY_LEFT, KEY_RIGHT, KEY_LEFT, KEY_RIGHT, KEY_B, KEY_A
    };
    //GLFW codes of caps lock, num lock, and the left and right shift, control, alt and super keys
    private static final int FIRST_MODIFIER = 340;
    private static final int LAST_MODIFIER = 347;
    private static final int CAPS_LOCK = 280;
    private static final int NUM_LOCK = 282;

    private final int[] recent = new int[CODE.length];
    private int seen;

    /**
     * Records a key press.
     *
     * @param key the GLFW key code
     * @return {@code true} when this press completes the code; the tracker then starts over
     */
    public boolean accept(int key) {
        if (isModifier(key)) return false;
        System.arraycopy(recent, 1, recent, 0, recent.length - 1);
        recent[recent.length - 1] = key;
        if (seen < recent.length) seen++;
        if (seen == recent.length && Arrays.equals(recent, CODE)) {
            reset();
            return true;
        }
        return false;
    }

    /** Forgets every key pressed so far. */
    public void reset() {
        seen = 0;
        Arrays.fill(recent, 0);
    }

    private static boolean isModifier(int key) {
        return (key >= FIRST_MODIFIER && key <= LAST_MODIFIER) || key == CAPS_LOCK || key == NUM_LOCK;
    }
}
