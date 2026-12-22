package com.qtutils.client.gui.model;

/**
 * Picks the text color that can be read on a given background: white, or black when the background
 * is too bright for white. No game code.
 */
public final class TextContrast {

    //Perceived brightness (0 to 255) above which black text reads better than white
    public static final int BRIGHT = 160;

    private TextContrast() {}

    /**
     * Returns the text color for a background.
     *
     * @param background the background color; any alpha is ignored
     * @return opaque white, or opaque black on a bright background
     */
    public static int onColor(int background) {
        return brightness(background) > BRIGHT ? 0xFF000000 : 0xFFFFFFFF;
    }

    /**
     * Returns how bright a color looks, with green counting most and blue least.
     *
     * @param color the color; any alpha is ignored
     * @return 0 for black to 255 for white
     */
    public static int brightness(int color) {
        int red = (color >> 16) & 0xFF;
        int green = (color >> 8) & 0xFF;
        int blue = color & 0xFF;
        return Math.round(0.299f * red + 0.587f * green + 0.114f * blue);
    }
}
