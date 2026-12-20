package com.qtutils.client.gui.model;

/**
 * The colors the settings window draws with. The player changes only the accent color; the
 * others follow from it or stay fixed, as {@link GuiTheme} works out. The secondary color is for
 * on-screen elements and is not used by the window. Colors are ARGB. No game
 * code.
 */
public enum ThemeColor {
    //Top bar. Follows the accent.
    BAR(0xFF4048CF),
    //Slanted title tab. A darker shade of the accent.
    BAR_TAB(0xFF2B3182),
    //Sidebar fill. Its alpha follows the background opacity.
    SIDEBAR(0xFF050505),
    //Page fill. Its alpha follows the background opacity.
    PAGE(0xFF0B0B0B),
    //Names, titles and entries
    TEXT(0xFFFFFFFF),
    //Descriptions, units, hints and switched-off features
    TEXT_DIM(0xFFA8A8A8),
    //Switch body, slider rail and scroll bar track
    TRACK(0xFF2A2A2A),
    //Knobs, slider fill, selected entry and focused boxes. Follows the accent.
    ACCENT(0xFF4048CF),
    //Text boxes and buttons
    FIELD(0xFF161616),
    //Outlines and row separators
    BORDER(0xFF303030),
    //Dark layer over the game behind the window
    SCRIM(0x88000000);

    private final int defaultColor;

    ThemeColor(int defaultColor) {
        this.defaultColor = defaultColor;
    }

    /**
     * Returns the built-in color. For the colors that follow the accent this is the value with the
     * built-in accent.
     *
     * @return the default ARGB color
     */
    public int defaultColor() {
        return defaultColor;
    }
}
