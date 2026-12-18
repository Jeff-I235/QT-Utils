package com.qtutils.client.featuremanager.core;

public enum Category {
    CHAT("Chat"),
    SKYBLOCK("SkyBlock"),
    RENDER("Render"),
    MISC("Misc");

    private final String displayName;

    Category(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}