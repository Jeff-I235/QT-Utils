package com.qtutils.client.features.render;

/**
 * The decisions of the Custom Hand feature that need no game code: which hand it applies to,
 * how long a swing lasts at a given speed, and when the old sword blocking pose is shown.
 */
public final class HandMath {

    //The slowest swing speed, in hundredths: 10 is 0.1x.
    public static final int MIN_SPEED = 10;
    //The fastest swing speed, in hundredths: 300 is 3.0x.
    public static final int MAX_SPEED = 300;
    //Normal swing speed, in hundredths: 100 is 1.0x.
    public static final int NORMAL_SPEED = 100;
    //The smallest hand size, in hundredths: 10 is 0.1x.
    public static final int MIN_SCALE = 10;
    //The largest hand size, in hundredths: 200 is 2.0x.
    public static final int MAX_SCALE = 200;
    //Normal hand size, in hundredths: 100 is 1.0x.
    public static final int NORMAL_SCALE = 100;

    private HandMath() {}

    private static int clampSpeed(int speedHundredths) {
        return Math.max(MIN_SPEED, Math.min(MAX_SPEED, speedHundredths));
    }

    /**
     * Returns how many ticks a swing lasts at a speed. Only slower speeds change it: a swing cannot
     * be shorter than Minecraft's whole ticks without rounding away, so faster speeds are done by
     * {@link #progressScale} instead.
     *
     * @param vanillaTicks    the swing length Minecraft would use
     * @param speedHundredths the wanted speed in hundredths; 50 is half speed
     * @return the swing length in ticks, never less than the vanilla length when slowed
     */
    public static int swingDuration(int vanillaTicks, int speedHundredths) {
        int speed = clampSpeed(speedHundredths);
        if (speed >= NORMAL_SPEED) return vanillaTicks;
        return Math.max(1, Math.round(vanillaTicks * (float) NORMAL_SPEED / speed));
    }

    /**
     * Returns how much faster than the game's own count the swing picture must run, so that the
     * swing takes {@code vanillaTicks / speed} ticks however the tick length was rounded.
     *
     * @param vanillaTicks    the swing length Minecraft would use
     * @param actualTicks     the swing length the game is really counting
     * @param speedHundredths the wanted speed in hundredths
     * @return the factor to multiply the swing progress by, 1 when nothing is to change
     */
    public static float progressScale(int vanillaTicks, int actualTicks, int speedHundredths) {
        if (vanillaTicks <= 0 || actualTicks <= 0) return 1f;
        return actualTicks * clampSpeed(speedHundredths) / (vanillaTicks * (float) NORMAL_SPEED);
    }

    /**
     * Speeds up a swing's progress. A finished swing stays at the end, where the arm is at rest.
     *
     * @param progress the game's swing progress, 0 to 1
     * @param scale    the factor from {@link #progressScale}
     * @return the progress to draw, 0 to 1
     */
    public static float swingProgress(float progress, float scale) {
        return Math.max(0f, Math.min(1f, progress * scale));
    }

    /**
     * Turns a hand size in hundredths into a factor.
     *
     * @param scaleHundredths the size in hundredths, 100 is normal
     * @return the factor, kept inside the allowed sizes
     */
    public static float scaleFactor(int scaleHundredths) {
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, scaleHundredths)) / 100f;
    }

    /**
     * Tells whether the position and rotation apply to a hand.
     *
     * @param onlyWithItem  whether the player wants them only while the hand holds something
     * @param handEmpty     whether the hand holds nothing
     * @param mainHand      whether this is the main hand
     * @param affectOffHand whether the player wants the off hand changed too
     * @return {@code true} to apply them
     */
    public static boolean appliesTo(boolean onlyWithItem, boolean handEmpty, boolean mainHand, boolean affectOffHand) {
        if (onlyWithItem && handEmpty) return false;
        return mainHand || affectOffHand;
    }

    /**
     * Tells whether the old sword blocking pose is shown. It needs the main hand to hold a sword,
     * the use key held down on its own, and the player not actually using an item.
     *
     * @param enabled    whether the player turned the pose on
     * @param mainHand   whether this is the main hand
     * @param sword      whether the hand holds a sword
     * @param useDown    whether the use key (right-click) is held
     * @param usingItem  whether the player is already using an item, like drawing a bow
     * @param screenOpen whether a menu is open
     * @return {@code true} to show the pose
     */
    public static boolean blockHit(boolean enabled, boolean mainHand, boolean sword, boolean useDown,
                                   boolean usingItem, boolean screenOpen) {
        return enabled && mainHand && sword && useDown && !usingItem && !screenOpen;
    }

    /**
     * Returns the side of an arm: 1 for the right arm and -1 for the left.
     *
     * @param rightArm whether the arm is the right one
     * @return the side
     */
    public static float side(boolean rightArm) {
        return rightArm ? 1f : -1f;
    }
}
