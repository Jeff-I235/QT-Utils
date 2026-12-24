package com.qtutils.client.features.players;

/**
 * Minecraft's 16 text colors, for mods that turn text into its old format, which has no others:
 * SkyHanni's compact tab list writes any other color out as text. No game code.
 */
public final class StandardColor {

    private static final int[] COLORS = {
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};

    private StandardColor() {
    }

    //The one of the 16 that looks closest to a color, both as RGB
    public static int nearest(int rgb) {
        int best = COLORS[0];
        double bestDistance = Double.MAX_VALUE;
        for (int color : COLORS) {
            double distance = distance(rgb & 0xFFFFFF, color);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = color;
            }
        }
        return best;
    }

    //Weighted, because the eye sees a change in green best, and red or blue depending on how red the colors are
    private static double distance(int a, int b) {
        int red = (a >> 16) - (b >> 16);
        int green = (a >> 8 & 0xFF) - (b >> 8 & 0xFF);
        int blue = (a & 0xFF) - (b & 0xFF);
        double meanRed = ((a >> 16) + (b >> 16)) / 2.0;
        return (2 + meanRed / 256) * red * red + 4.0 * green * green + (2 + (255 - meanRed) / 256) * blue * blue;
    }
}
