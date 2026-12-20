package com.qtutils.client.features.highlight;

import java.util.Locale;

/**
 * How a highlighted thing is marked on the player's screen.
 */
public enum HighlightMode {

    OFF("off", "Off"),
    HITBOX("hitbox", "Hitbox"),
    GLOW("glow", "Glow"),
    BOTH("both", "Both");

    private final String id;
    private final String label;

    HighlightMode(String id, String label) {
        this.id = id;
        this.label = label;
    }

    /**
     * Returns the name kept in the config file.
     *
     * @return the id
     */
    public String id() {
        return id;
    }

    /**
     * Returns the text shown in the GUI.
     *
     * @return the label
     */
    public String label() {
        return label;
    }

    /**
     * Tells whether this mode draws an outline that glows.
     *
     * @return {@code true} for glow and both
     */
    public boolean glows() {
        return this == GLOW || this == BOTH;
    }

    /**
     * Tells whether this mode draws a box around the hitbox.
     *
     * @return {@code true} for hitbox and both
     */
    public boolean boxes() {
        return this == HITBOX || this == BOTH;
    }

    /**
     * Finds a mode by its id.
     *
     * @param id the id, in any letter case
     * @return the mode, or {@link #OFF} if the id is unknown
     */
    public static HighlightMode fromId(String id) {
        if (id == null) return OFF;
        String wanted = id.trim().toLowerCase(Locale.ROOT);
        for (HighlightMode mode : values()) {
            if (mode.id.equals(wanted)) return mode;
        }
        return OFF;
    }
}
