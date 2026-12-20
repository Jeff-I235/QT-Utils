package com.qtutils.client.features.golem;

import java.util.List;
import java.util.Locale;

/**
 * The End Stone Protector's loot rules: how a player's loot weight is worked out and which drops
 * need how much of it. The wiki calls the weight "Quality".
 * <p>
 * Taken from the Hypixel SkyBlock Wiki's End Stone Protector page after the 0.28 update of
 * December 2026 (Protection VII added, Golem Pet and End Stone Rose removed). No game code.
 */
public final class ProtectorLoot {

    //Zealot kills that count towards the weight
    public static final int MAX_ZEALOTS = 100;
    //Weight for dealing as much damage as first place
    public static final double DAMAGE_WEIGHT = 50.0;

    /**
     * A drop that needs a weight.
     *
     * @param name     the item
     * @param chance   the drop chance as shown, such as {@code 0.2%}
     * @param required the weight needed for the drop to be rolled at all
     * @param unique   whether only one player per golem can get it, in which case its weight is
     *                 used up when it drops
     */
    public record WeightDrop(String name, String chance, double required, boolean unique) {}

    //Highest requirement first, the order the wiki lists them in
    public static final List<WeightDrop> WEIGHT_DROPS = List.of(
            new WeightDrop("Tier Boost Core", "0.2%", 250, true),
            new WeightDrop("Protection VII Book", "1%", 240, true),
            new WeightDrop("End Stone Protector Shard", "100%", 240, false));

    //Rolled on its own, with no weight needed
    public static final String SEPARATE_DROP = "Pearlescent Dye";
    public static final String SEPARATE_CHANCE = "0.001%";

    private ProtectorLoot() {
    }

    /**
     * Returns the weight a damage placement starts with.
     *
     * @param position the damage placement, 1 for first
     * @param damage   the damage the player dealt
     * @return the base weight
     */
    public static int baseWeight(int position, long damage) {
        if (position == 1) return 200;
        if (position == 2) return 175;
        if (position == 3) return 150;
        if (position == 4) return 125;
        if (position == 5) return 110;
        if (position >= 6 && position <= 8) return 100;
        if (position == 9 || position == 10) return 90;
        if (position == 11 || position == 12) return 80;
        return damage >= 1 ? 70 : 10;
    }

    /**
     * Returns the weight from damage: 50 times the share of first place's damage.
     *
     * @param damage      the player's damage
     * @param firstDamage first place's damage
     * @return the damage weight, 0 if first place's damage is unknown
     */
    public static double damageWeight(long damage, long firstDamage) {
        if (firstDamage <= 0) return 0;
        return DAMAGE_WEIGHT * damage / (double) firstDamage;
    }

    /**
     * Works out a player's loot weight.
     *
     * @param position    the damage placement, 1 for first
     * @param damage      the player's damage
     * @param firstDamage first place's damage
     * @param zealots     the Zealots the player killed for this golem
     * @return the weight
     */
    public static double weight(int position, long damage, long firstDamage, int zealots) {
        return baseWeight(position, damage) + countedZealots(zealots) + damageWeight(damage, firstDamage);
    }

    /**
     * Returns how many of the player's Zealot kills count.
     *
     * @param zealots the kills
     * @return the kills, at most 100 and never below 0
     */
    public static int countedZealots(int zealots) {
        return Math.max(0, Math.min(MAX_ZEALOTS, zealots));
    }

    /**
     * Returns the Enchanted End Stone a placement always gets.
     *
     * @param position the damage placement, 1 for first
     * @return the amount
     */
    public static int enchantedEndStone(int position) {
        if (position == 1) return 10;
        if (position == 2) return 7;
        if (position == 3) return 4;
        if (position >= 4 && position <= 8) return 2;
        return 1;
    }

    /**
     * Returns the Crystal Fragments a placement always gets.
     *
     * @param position the damage placement, 1 for first
     * @return the amount
     */
    public static int crystalFragments(int position) {
        if (position == 1) return 2;
        if (position >= 2 && position <= 5) return 1;
        return 0;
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
