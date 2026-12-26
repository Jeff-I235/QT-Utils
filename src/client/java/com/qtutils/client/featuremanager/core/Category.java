package com.qtutils.client.featuremanager.core;

/**
 * The groups the settings window lists features under, in this order.
 */
public enum Category {
    END("The End", true),
    GENERAL("General", false),
    ITEMS("Items", false),
    VISUALS("Visuals", false),
    //Features that need our own server
    API("API", false);

    private final String displayName;
    private final boolean island;

    Category(String displayName, boolean island) {
        this.displayName = displayName;
        this.island = island;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * Returns the island the group is about.
     *
     * @return the island's name, or {@code null} for a group that is not about one
     */
    public String getIsland() {
        return island ? displayName : null;
    }
}
