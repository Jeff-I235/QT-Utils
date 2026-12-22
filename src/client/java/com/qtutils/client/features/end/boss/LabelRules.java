package com.qtutils.client.features.end.boss;

import java.util.regex.Pattern;

/**
 * What a floating loot label means before any game code reads it: which labels belong to a kill,
 * going by how old they are, and how a chat color is written as a legacy code. No game code.
 */
public final class LabelRules {

    //How long before the kill was counted a label may have appeared and still be this kill's loot
    public static final int EARLY_TICKS = 40;

    //Minecraft's 16 chat colors, in the order of their legacy codes 0 to f
    private static final int[] LEGACY_COLORS = {
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
    private static final String LEGACY_CODES = "0123456789abcdef";
    //Built once, since damage numbers can be checked every frame
    private static final Pattern FORMATTING = Pattern.compile("\u00A7.");
    private static final Pattern DAMAGE = Pattern.compile("[^\\p{L}\\p{N}]*\\d[\\d,.]*[kKmMbB]?[^\\p{L}\\p{N}]*");

    private LabelRules() {
    }

    /**
     * Tells whether a label is only a damage number, such as {@code ✧30,673✧} or {@code 9,797}: digits
     * with commas or a K, M or B, and symbols around them but no words. A fight makes hundreds of
     * these around the boss and none of them is loot.
     *
     * @param label the label, with or without color codes
     * @return {@code true} if it is a damage number
     */
    public static boolean isDamageNumber(String label) {
        if (label == null) return false;
        String plain = FORMATTING.matcher(label).replaceAll("").trim();
        return DAMAGE.matcher(plain).matches();
    }

    /**
     * Tells whether a label appeared around or after the kill, from its age. Labels that were
     * lying there before, such as a dragon fight's loot in the same nest, are left out.
     *
     * @param age            how many ticks the label has been in the world
     * @param ticksSinceKill how many ticks ago the kill was counted
     * @return {@code true} if it can be this kill's loot
     */
    public static boolean isNew(int age, int ticksSinceKill) {
        return age <= ticksSinceKill + EARLY_TICKS;
    }

    /**
     * Finds the legacy code of one of Minecraft's 16 chat colors, so a label can be written as
     * {@code §5Crystal Fragment}.
     *
     * @param rgb the color
     * @return the code letter, or 0 for any other color
     */
    public static char legacyCode(int rgb) {
        int plain = rgb & 0xFFFFFF;
        for (int i = 0; i < LEGACY_COLORS.length; i++) {
            if (LEGACY_COLORS[i] == plain) return LEGACY_CODES.charAt(i);
        }
        return 0;
    }
}
