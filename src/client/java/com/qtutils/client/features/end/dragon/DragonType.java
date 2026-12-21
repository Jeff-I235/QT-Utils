package com.qtutils.client.features.end.dragon;

import java.util.Locale;

/**
 * The kinds of Ender Dragon, each with its own fragment, armor and extra drops. No game code.
 */
public enum DragonType {
    PROTECTOR("Protector", 0xAAAAAA),
    OLD("Old", 0xDCC9A0),
    WISE("Wise", 0x55FFFF),
    UNSTABLE("Unstable", 0xAA00AA),
    YOUNG("Young", 0xFFFFFF),
    STRONG("Strong", 0xFF5555),
    SUPERIOR("Superior", 0xFFAA00);

    private final String display;
    private final int rgb;

    DragonType(String display, int rgb) {
        this.display = display;
        this.rgb = rgb;
    }

    /**
     * Returns the name, such as Old.
     *
     * @return the name
     */
    public String display() {
        return display;
    }

    /**
     * Returns the color of the dragon: its name in chat and the tracker, and the health bar or
     * highlight that match it. Superior is Legendary orange, Strong red, Unstable purple, Old beige,
     * Protector gray, Wise aqua and Young white.
     *
     * @return the color as RGB
     */
    public int rgb() {
        return rgb;
    }

    /**
     * Finds a dragon by the word Hypixel uses for it, such as {@code OLD} or {@code Superior}.
     *
     * @param name the word
     * @return the dragon, or {@code null} if it is not one
     */
    public static DragonType fromName(String name) {
        if (name == null) return null;
        String key = name.trim().toUpperCase(Locale.ROOT);
        for (DragonType type : values()) {
            if (type.name().equals(key)) return type;
        }
        return null;
    }
}
