package com.qtutils.client.featuremanager.core;

/**
 * The groups the settings window lists features under, in this order.
 */
public enum Category {
    END("The End"),
    GENERAL("General"),
    ITEMS("Items"),
    VISUALS("Visuals"),
    //Features that need our own server
    API("API");

    private final String displayName;

    Category(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
