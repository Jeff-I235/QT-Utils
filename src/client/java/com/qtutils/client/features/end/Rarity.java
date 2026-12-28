package com.qtutils.client.features.end;

/**
 * The colors item names have in the game. No game code.
 */
public enum Rarity {
    COMMON(0xFFFFFF),
    UNCOMMON(0x55FF55),
    RARE(0x5555FF),
    EPIC(0xAA00AA),
    LEGENDARY(0xFFAA00),
    //Drawn as a moving rainbow, as the game shows the Protection VII drop
    CHROMA(0xFF55FF);

    private final int rgb;

    Rarity(int rgb) {
        this.rgb = rgb;
    }

    //The color as RGB, or the one to use where a rainbow cannot be drawn
    public int rgb() {
        return rgb;
    }
}
