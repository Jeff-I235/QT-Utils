package com.qtutils.client.featuremanager.core;

/**
 * The groups the settings window lists features under, in this order.
 */
public enum Category {
    END("The End", "The End"),
    SLAYER("Slayer", "The End"),
    GENERAL("General", null),
    ITEMS("Items", null),
    VISUALS("Visuals", null),
    //Features that need our own server
    API("API", null);

    private final String displayName;
    private final String island;

    Category(String displayName, String island) {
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
        return island;
    }
}
