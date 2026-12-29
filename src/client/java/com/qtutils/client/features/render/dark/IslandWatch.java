package com.qtutils.client.features.render.dark;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Works out which island the player is on early enough that its blocks are never seen in the wrong
 * color. The tab list names the island only after the first blocks are drawn, so until then the
 * place the player lands on decides: each warp always leads to the same one. No game code.
 */
public final class IslandWatch {

    /**
     * A block position.
     *
     * @param x the x
     * @param y the y
     * @param z the z
     */
    public record Spot(int x, int y, int z) {}

    //An unknown island, and a spot that more than one island uses
    private static final String NONE = "";
    //The tab list empties or changes shortly before the player leaves, so a change has to last (20 ticks = 1 second)
    private static final int CHANGE_TICKS = 20;
    //Until the island is named, the player is moved to a spot or two and may start to walk
    private static final int MOST_LANDING_SPOTS = 8;

    private final Map<Spot, String> known = new HashMap<>();
    private final Set<Spot> landing = new LinkedHashSet<>();
    private String island = NONE;
    private boolean named;
    private String next = NONE;
    private int nextTicks;

    /**
     * Creates the watch. It knows where the two main warps to The End lead, and learns the others.
     */
    public IslandWatch() {
        known.put(new Spot(-503, 101, -275), "end");
        known.put(new Spot(-607, 22, -276), "end");
    }

    //Starts over for a new world
    public void newWorld() {
        landing.clear();
        island = NONE;
        named = false;
        nextTicks = 0;
    }

    /**
     * Takes in where the player is and what the tab list says. Call every tick in a world.
     *
     * @param spot the block the player is in
     * @param area the island the tab list names, or {@code null} if it names none for this world yet
     * @return the island, or an empty text while there is nothing to go by
     */
    public String update(Spot spot, String area) {
        if (!named) {
            if (area == null) guess(spot);
            else learn(area);
        } else if (area == null || area.equals(island)) {
            nextTicks = 0;
        } else {
            nextTicks = area.equals(next) ? nextTicks + 1 : 1;
            next = area;
            if (nextTicks >= CHANGE_TICKS) island = area;
        }
        return island;
    }

    private void guess(Spot spot) {
        if (landing.size() < MOST_LANDING_SPOTS) landing.add(spot);
        String guess = known.getOrDefault(spot, NONE);
        if (!guess.isEmpty()) island = guess;
    }

    private void learn(String area) {
        named = true;
        island = area;
        for (Spot spot : landing) {
            known.merge(spot, area, (before, now) -> before.equals(now) ? now : NONE);
        }
    }
}
