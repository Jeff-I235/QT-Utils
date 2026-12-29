package com.qtutils.client.gui.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * What the GUI editor shows: only the elements that are on or all of them, one island's elements or
 * every island's, and the tips. Showing all and the tips are saved in the config; the island is kept
 * while the game runs. No game code.
 */
public final class EditorOptions {

    private static final EditorOptions CURRENT = new EditorOptions();

    private boolean showAll;
    private boolean showTips = true;
    //The island whose elements are shown, or null for every island
    private String island;

    /**
     * Returns the options the editor uses.
     *
     * @return the shared options
     */
    public static EditorOptions current() {
        return CURRENT;
    }

    public boolean showAll() {
        return showAll;
    }

    public void setShowAll(boolean value) {
        showAll = value;
    }

    public boolean showTips() {
        return showTips;
    }

    public void setShowTips(boolean value) {
        showTips = value;
    }

    public String island() {
        return island;
    }

    /**
     * Tells whether the editor shows an element. One that belongs to no island is shown on each of
     * them, as it is in the game.
     *
     * @param on            whether the element is switched on
     * @param elementIsland the island the element belongs to, or {@code null} for every island
     * @return {@code true} to show it
     */
    public boolean shows(boolean on, String elementIsland) {
        if (!on && !showAll) return false;
        return island == null || elementIsland == null || island.equals(elementIsland);
    }

    /**
     * Goes to the next island, and after the last one back to all of them.
     *
     * @param elementIslands the island of each element, {@code null} for one that belongs to none
     */
    public void nextIsland(Collection<String> elementIslands) {
        List<String> islands = new ArrayList<>();
        for (String name : elementIslands) {
            if (name != null && !islands.contains(name)) islands.add(name);
        }
        int next = island == null ? 0 : islands.indexOf(island) + 1;
        island = next < islands.size() ? islands.get(next) : null;
    }
}
