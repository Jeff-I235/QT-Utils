package com.qtutils.client.features.golem;

import java.util.EnumSet;
import java.util.Set;

/**
 * The loot of one kill. The game can show a drop with more than one label, and labels can be sent
 * again, so each kind of item is counted once per kill: the first label read for it. Labels that
 * were lying there before the kill, such as a dragon fight's loot in the same nest, are left out.
 * No game code.
 */
public final class GolemLootWindow {

    //How long before the kill was counted a label may have appeared and still be this kill's loot
    public static final int EARLY_TICKS = 40;

    private final Set<GolemLootItem> found = EnumSet.noneOf(GolemLootItem.class);

    /**
     * Starts the loot of a new kill.
     */
    public void start() {
        found.clear();
    }

    /**
     * Tells whether a label appeared around or after the kill, from its age.
     *
     * @param age            how many ticks the label has been in the world
     * @param ticksSinceKill how many ticks ago the kill was counted
     * @return {@code true} if it can be this kill's loot
     */
    public static boolean isNew(int age, int ticksSinceKill) {
        return age <= ticksSinceKill + EARLY_TICKS;
    }

    /**
     * Reads a label.
     *
     * @param label the label with its color codes
     * @return the drop if it is golem loot not counted yet for this kill, else {@code null}
     */
    public GolemLootParser.Drop accept(String label) {
        GolemLootParser.Drop drop = GolemLootParser.parse(label);
        if (drop == null || !found.add(drop.item())) return null;
        return drop;
    }
}
