package com.qtutils.client.features.end.zealot;

/**
 * The kinds of Zealot that are highlighted apart. Told by the maximum health the server gives an
 * enderman and the block it holds, which are known as far away as the enderman itself, unlike its
 * name tag. No game code.
 */
public enum ZealotKind {

    REGULAR,
    ENDER_CHEST,
    SPECIAL;

    //The name tag's entity id is the Zealot's plus this
    public static final int TAG_OFFSET = 1;

    private static final double ZEALOT_HEALTH = 13_000;
    private static final double BRUISER_HEALTH = 65_000;
    //Runic mobs have this many times the health
    private static final double RUNIC = 4;
    //All mobs have this many times the health while Derpy is mayor
    private static final double DERPY = 2;

    /**
     * Tells by the maximum health whether an enderman is a Zealot or a Bruiser.
     *
     * @param maxHealth the maximum health the server gave, before the game caps it
     * @return {@code true} if it is one
     */
    public static boolean isZealotHealth(double maxHealth) {
        return isHealthOf(maxHealth, ZEALOT_HEALTH) || isHealthOf(maxHealth, BRUISER_HEALTH);
    }

    /**
     * Tells whether a maximum health is that of a mob, Runic or not, also while Derpy is mayor.
     *
     * @param maxHealth the maximum health the server gave, before the game caps it
     * @param base      the mob's own maximum health
     * @return {@code true} if it is
     */
    static boolean isHealthOf(double maxHealth, double base) {
        double times = maxHealth / base;
        return times == 1 || times == RUNIC || times == DERPY || times == RUNIC * DERPY;
    }

    //Whether a maximum health is a Bruiser's, Runic or not
    static boolean isBruiserHealth(double maxHealth) {
        return isHealthOf(maxHealth, BRUISER_HEALTH);
    }

    //Whether a maximum health is a Runic Zealot's or Bruiser's
    static boolean isRunicZealotHealth(double maxHealth) {
        double times = maxHealth / (isBruiserHealth(maxHealth) ? BRUISER_HEALTH : ZEALOT_HEALTH);
        return times == RUNIC || times == RUNIC * DERPY;
    }

    //Whether a name tag is a Zealot's, for one whose health something else changed
    public static boolean isZealotTag(String tag) {
        return tag.contains("Zealot");
    }

    /**
     * Tells what kind a Zealot is by the block it holds.
     *
     * @param enderChest  whether it holds an Ender Chest
     * @param portalFrame whether it holds an end portal frame
     * @return the kind
     */
    public static ZealotKind holding(boolean enderChest, boolean portalFrame) {
        if (portalFrame) return SPECIAL;
        return enderChest ? ENDER_CHEST : REGULAR;
    }
}
