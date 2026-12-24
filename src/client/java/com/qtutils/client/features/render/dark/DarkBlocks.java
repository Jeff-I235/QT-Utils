package com.qtutils.client.features.render.dark;

import java.util.Map;

/**
 * How bright each darkened block is drawn right now. Chunks are built on other threads, so it is
 * read from there.
 */
final class DarkBlocks {

    //The brightness of a block that keeps its own look
    static final int OFF = -1;
    //Kept in color and only darkened, so the placed eyes can still be told apart
    private static final String COLORED_TEXTURES = "block/end_portal_frame";

    private static volatile Map<String, Integer> shades = Map.of();

    private DarkBlocks() {
    }

    //Whether a texture, such as "block/end_portal_frame_eye", keeps its color
    static boolean keepsColor(String texture) {
        return texture.startsWith(COLORED_TEXTURES);
    }

    //The brightness a block is drawn with, or OFF
    static int brightness(String block) {
        return shades.getOrDefault(block, OFF);
    }

    static void setShades(Map<String, Integer> value) {
        shades = value;
    }
}
