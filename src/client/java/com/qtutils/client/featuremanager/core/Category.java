package com.qtutils.client.featuremanager.core;

/**
 * The groups the settings window lists features under, in this order.
 */
public enum Category {
    END("End"),
    CHAT("General Chat"),
    ITEMS("Items"),
    RENDER("Render & World");

    private final String displayName;

    Category(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
