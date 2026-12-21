package com.qtutils.client.features.end.boss;

import java.util.Locale;

/**
 * How the golem's and the dragons' numbers are written in chat: loot weight and quality with two
 * decimals, damage with thousands commas, placements as 1st, 2nd and 3rd. No game code.
 */
public final class BossText {

    private BossText() {
    }

    /**
     * Writes a weight with two decimals, such as {@code 289.54}.
     *
     * @param weight the weight
     * @return the text
     */
    public static String formatWeight(double weight) {
        return String.format(Locale.ROOT, "%.2f", weight);
    }

    /**
     * Writes a whole number with thousands commas, such as {@code 8,010,529}.
     *
     * @param number the number
     * @return the text
     */
    public static String commas(long number) {
        return String.format(Locale.ROOT, "%,d", number);
    }

    /**
     * Writes a damage per second in thousands, cut (not rounded) to one decimal, such as
     * {@code 3,678.1k} for 3678100. Under a thousand it is a whole number.
     *
     * @param dps the damage per second
     * @return the text
     */
    public static String dps(double dps) {
        if (!(dps > 0)) return "0";
        if (dps < 1000) return commas((long) Math.floor(dps));
        long tenths = (long) Math.floor(dps / 100);
        return String.format(Locale.ROOT, "%,d.%dk", tenths / 10, tenths % 10);
    }

    /**
     * Writes a placement as text, such as {@code 2nd} or {@code 13th}.
     *
     * @param position the placement
     * @return the text
     */
    public static String ordinal(int position) {
        int lastTwo = position % 100;
        if (lastTwo >= 11 && lastTwo <= 13) return position + "th";
        return switch (position % 10) {
            case 1 -> position + "st";
            case 2 -> position + "nd";
            case 3 -> position + "rd";
            default -> position + "th";
        };
    }
}
