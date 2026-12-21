package com.qtutils.client.gui.model;

/**
 * The tag the settings window puts after the name of a feature or setting that automates something
 * or shows things through walls, and where it sits. No game code.
 */
public final class RiskTag {

    //What the tag says
    public static final String TEXT = "[AYOR]";

    //Dark blue, as an opaque color
    public static final int COLOR = 0xFF0000AA;

    //What hovering the tag says
    public static final String TIP = "Use at your own risk";

    private RiskTag() {
    }

    /**
     * Works out where the tag is drawn: after the name, with a gap, on the same line.
     *
     * @param nameX     the left edge of the name
     * @param nameWidth the width of the name
     * @param gap       the space between the name and the tag
     * @param y         the top of the line
     * @param tagWidth  the width of the tag
     * @param height    the height of the line
     * @return the rectangle the tag fills, which is also where hovering shows the tip
     */
    public static Rect area(int nameX, int nameWidth, int gap, int y, int tagWidth, int height) {
        return new Rect(nameX + nameWidth + gap, y, tagWidth, height);
    }
}
