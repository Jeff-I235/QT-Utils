package com.qtutils.client.features.render.dark;

import java.util.Set;

/**
 * The blocks Dark Mode covers, and how bright they are drawn right now. Chunks are built on other
 * threads, so the brightness is read from there.
 */
public final class DarkBlocks {

    //What The End is built from
    static final Set<String> THE_END = Set.of(
            "end_stone", "end_stone_bricks", "end_stone_brick_slab", "end_stone_brick_stairs",
            "end_stone_brick_wall", "end_portal_frame",
            "sand", "sandstone", "chiseled_sandstone", "cut_sandstone", "sandstone_slab", "sandstone_stairs",
            "andesite", "polished_andesite", "stone_bricks", "stone_brick_slab", "smooth_stone_slab",
            "birch_planks", "birch_slab", "glass", "ladder", "light_gray_carpet");

    //Kept in color and only darkened, so the placed eyes can still be told apart
    private static final String COLORED_TEXTURES = "block/end_portal_frame";

    private static volatile int brightness = ShadeSwitch.OFF;

    private DarkBlocks() {
    }

    //Whether a texture, such as "block/end_portal_frame_eye", keeps its color
    static boolean keepsColor(String texture) {
        return texture.startsWith(COLORED_TEXTURES);
    }

    //The brightness blocks are drawn with, or ShadeSwitch.OFF
    static int brightness() {
        return brightness;
    }

    static void setBrightness(int value) {
        brightness = value;
    }
}
