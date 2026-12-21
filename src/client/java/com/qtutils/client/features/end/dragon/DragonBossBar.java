package com.qtutils.client.features.end.dragon;

import java.util.Locale;

/**
 * Decides when the boss bar at the top of the screen is left over from a dragon that is gone. The
 * server normally removes it, but when dragons die very fast, or the lobby was joined with the bar
 * already stuck, nothing ever does. The decision looks only at what is there now (a dragon bar and
 * a living dragon), never at whether a death was seen. No game code.
 */
public final class DragonBossBar {

    //Ticks a bar must have been shown before it may be removed, so a dragon that is still loading in is not mistaken for none
    public static final int MIN_AGE_TICKS = 40;
    //Ticks in a row without a living dragon before the bar is removed
    public static final int ABSENT_TICKS = 20;

    private int age;
    private int absent;

    private DragonBossBar() {
    }

    /**
     * Creates a watch with nothing seen yet.
     *
     * @return the watch
     */
    public static DragonBossBar watch() {
        return new DragonBossBar();
    }

    /**
     * Tells whether a boss bar is a dragon's, by its name.
     *
     * @param name the bar's name without formatting
     * @return {@code true} if the name has "dragon" in it
     */
    public static boolean isDragonBar(String name) {
        return name != null && name.toLowerCase(Locale.ROOT).contains("dragon");
    }

    /**
     * Takes one tick's look at the screen.
     *
     * @param barShown    whether a dragon boss bar is showing
     * @param dragonAlive whether a living dragon is in the world
     * @return {@code true} if the bar is stuck and should be removed now
     */
    public boolean tick(boolean barShown, boolean dragonAlive) {
        if (!barShown) {
            reset();
            return false;
        }
        age++;
        if (dragonAlive) {
            absent = 0;
            return false;
        }
        absent++;
        return age >= MIN_AGE_TICKS && absent >= ABSENT_TICKS;
    }

    /**
     * Forgets what was seen, for a new lobby.
     */
    public void reset() {
        age = 0;
        absent = 0;
    }
}
