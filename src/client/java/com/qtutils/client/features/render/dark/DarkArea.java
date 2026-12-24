package com.qtutils.client.features.render.dark;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * The areas Dark Mode covers, each with the blocks that make it bright. Two areas can share an
 * island, but then not a block. No game code.
 */
public enum DarkArea {

    THE_END("The End", "", List.of("end"),
            "end_stone", "end_stone_bricks", "end_stone_brick_slab", "end_stone_brick_stairs",
            "end_stone_brick_wall", "end_portal_frame",
            "sand", "sandstone", "chiseled_sandstone", "cut_sandstone", "sandstone_slab", "sandstone_stairs",
            "andesite", "polished_andesite", "stone_bricks", "stone_brick_slab", "smooth_stone_slab",
            "birch_planks", "birch_slab", "glass", "ladder", "light_gray_carpet"),
    CRIMSON_ISLE("Crimson Isle", "", List.of("crimson isle"),
            "netherrack", "nether_quartz_ore", "red_sand", "red_sandstone", "red_sandstone_slab", "terracotta",
            "acacia_planks", "brick_slab", "granite", "polished_granite", "diorite", "polished_diorite"),
    THE_RIFT("The Rift", "", List.of("rift"),
            "snow", "snow_block", "clay", "iron_block"),
    THE_MIST("The Mist", "White carpet and glass in the Dwarven Mines.", List.of("dwarven mines"),
            "white_carpet", "white_stained_glass"),
    GLACITE("Glacite", "Snow in the Dwarven Mines and Mineshafts.", List.of("dwarven mines", "mineshaft"),
            "snow", "snow_block"),
    JERRYS_WORKSHOP("Jerry's Workshop", "", List.of("jerry's workshop"),
            "snow", "snow_block", "diorite", "smooth_quartz_slab");

    //Every block of every area
    private static final Set<String> ALL_BLOCKS = collectBlocks();

    private final String label;
    private final String description;
    private final List<String> islands;
    private final Set<String> blocks;

    DarkArea(String label, String description, List<String> islands, String... blocks) {
        this.label = label;
        this.description = description;
        this.islands = islands;
        this.blocks = Set.of(blocks);
    }

    //The switch's name
    public String label() {
        return label;
    }

    //The line under the name
    public String description() {
        return description;
    }

    //The islands it is on, as WarpIslands.areaKey writes them
    public List<String> islands() {
        return islands;
    }

    //The names of its blocks
    public Set<String> blocks() {
        return blocks;
    }

    //Every block of every area
    public static Set<String> allBlocks() {
        return ALL_BLOCKS;
    }

    private static Set<String> collectBlocks() {
        Set<String> all = new HashSet<>();
        for (DarkArea area : values()) all.addAll(area.blocks);
        return Set.copyOf(all);
    }

    /**
     * Works out how bright each block is drawn on an island.
     *
     * @param island     the island, as {@code WarpIslands.areaKey} writes it
     * @param brightness gives an area's brightness, or {@code null} while it is switched off
     * @return the darkened blocks with their brightness; empty if there are none
     */
    public static Map<String, Integer> shades(String island, Function<DarkArea, Integer> brightness) {
        Map<String, Integer> shades = new HashMap<>();
        for (DarkArea area : values()) {
            if (!area.islands.contains(island)) continue;
            Integer level = brightness.apply(area);
            if (level == null) continue;
            for (String block : area.blocks) shades.put(block, level);
        }
        return Map.copyOf(shades);
    }
}
