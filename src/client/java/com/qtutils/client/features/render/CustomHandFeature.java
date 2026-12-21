package com.qtutils.client.features.render;

import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.HeadingSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;

/**
 * Changes how your hand and the item in it look in first person: where it sits, how it is turned,
 * how fast it swings, and the old sword blocking pose. It only changes what you see. The work is
 * done by the mixins, which ask {@link CustomHandHooks}; this class holds the settings.
 */
public class CustomHandFeature extends Feature {

    private static final int POSITION_LIMIT_CM = 100;
    private static final int ROTATION_LIMIT_DEGREES = 180;
    private static final String DEGREES = "\u00B0";

    private static CustomHandFeature instance;

    private final IntSetting positionX;
    private final IntSetting positionY;
    private final IntSetting positionZ;
    private final IntSetting rotationX;
    private final IntSetting rotationY;
    private final IntSetting rotationZ;
    private final BooleanSetting onlyWithItem;
    private final BooleanSetting affectOffHand;
    private final IntSetting swingSpeed;
    private final IntSetting handScale;
    private final BooleanSetting blockHit;

    /**
     * Creates the feature. It starts off, and with every value at Minecraft's own, so turning it on
     * changes nothing until a value is changed.
     */
    public CustomHandFeature() {
        super("Custom Hand",
                "Moves, turns and resizes your first-person hand and item, changes how fast it swings and adds the 1.7 block pose. Visual only.",
                Category.RENDER, false);
        registerSetting(new HeadingSetting("Position"));
        this.positionX = registerSetting(new IntSetting("Position X",
                "Moves the hand right or left, in centimetres.",
                0, -POSITION_LIMIT_CM, POSITION_LIMIT_CM, 1, ""));
        this.positionY = registerSetting(new IntSetting("Position Y",
                "Moves the hand up or down, in centimetres.",
                0, -POSITION_LIMIT_CM, POSITION_LIMIT_CM, 1, ""));
        this.positionZ = registerSetting(new IntSetting("Position Z",
                "Moves the hand away from or toward you, in centimetres.",
                0, -POSITION_LIMIT_CM, POSITION_LIMIT_CM, 1, ""));
        registerSetting(new HeadingSetting("Rotation"));
        this.rotationX = registerSetting(new IntSetting("Rotation X",
                "Tilts the hand up or down, in degrees.",
                0, -ROTATION_LIMIT_DEGREES, ROTATION_LIMIT_DEGREES, 1, DEGREES));
        this.rotationY = registerSetting(new IntSetting("Rotation Y",
                "Turns the hand left or right, in degrees.",
                0, -ROTATION_LIMIT_DEGREES, ROTATION_LIMIT_DEGREES, 1, DEGREES));
        this.rotationZ = registerSetting(new IntSetting("Rotation Z",
                "Rolls the hand, in degrees.",
                0, -ROTATION_LIMIT_DEGREES, ROTATION_LIMIT_DEGREES, 1, DEGREES));
        registerSetting(new HeadingSetting("Size & Speed"));
        this.handScale = registerSetting(new IntSetting("Hand Scale",
                "The size of the hand and item. 1.00 is normal.",
                HandMath.NORMAL_SCALE, HandMath.MIN_SCALE, HandMath.MAX_SCALE, 5, "x").decimal(100));
        this.swingSpeed = registerSetting(new IntSetting("Swing Speed",
                "How fast your arm swings. 1.00 is normal. Visual only.",
                HandMath.NORMAL_SPEED, HandMath.MIN_SPEED, HandMath.MAX_SPEED, 5, "x").decimal(100));
        registerSetting(new HeadingSetting("Options"));
        this.onlyWithItem = registerSetting(new BooleanSetting("Only When Holding an Item",
                "Apply only while the hand holds something.",
                false));
        this.affectOffHand = registerSetting(new BooleanSetting("Include Off Hand",
                "Also apply to the off hand, mirrored.",
                true));
        this.blockHit = registerSetting(new BooleanSetting("1.7 Block Hit",
                "Show the old sword blocking pose while holding right-click. Animation only.",
                false));
        instance = this;
    }

    /**
     * Returns the feature, once the mod has started.
     *
     * @return the feature, or {@code null} before it is created
     */
    public static CustomHandFeature get() {
        return instance;
    }

    /**
     * Returns the sideways offset.
     *
     * @return centimetres, positive to the right
     */
    public int positionX() {
        return positionX.getValue();
    }

    /**
     * Returns the vertical offset.
     *
     * @return centimetres, positive up
     */
    public int positionY() {
        return positionY.getValue();
    }

    /**
     * Returns the depth offset.
     *
     * @return centimetres, positive away from the player
     */
    public int positionZ() {
        return positionZ.getValue();
    }

    /**
     * Returns the tilt around the sideways axis.
     *
     * @return degrees
     */
    public int rotationX() {
        return rotationX.getValue();
    }

    /**
     * Returns the turn around the vertical axis.
     *
     * @return degrees
     */
    public int rotationY() {
        return rotationY.getValue();
    }

    /**
     * Returns the roll around the depth axis.
     *
     * @return degrees
     */
    public int rotationZ() {
        return rotationZ.getValue();
    }

    /**
     * Tells whether the custom place is only used for a hand that holds something.
     *
     * @return {@code true} if so
     */
    public boolean onlyWithItem() {
        return onlyWithItem.getValue();
    }

    /**
     * Tells whether the off hand is changed too.
     *
     * @return {@code true} if so
     */
    public boolean affectOffHand() {
        return affectOffHand.getValue();
    }

    /**
     * Returns the hand size.
     *
     * @return hundredths, 100 is normal size
     */
    public int handScale() {
        return handScale.getValue();
    }

    /**
     * Returns the swing speed.
     *
     * @return hundredths, 100 is normal
     */
    public int swingSpeed() {
        return swingSpeed.getValue();
    }

    /**
     * Tells whether the old sword blocking pose is on.
     *
     * @return {@code true} if so
     */
    public boolean blockHit() {
        return blockHit.getValue();
    }
}
