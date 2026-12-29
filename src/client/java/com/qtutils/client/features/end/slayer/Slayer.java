package com.qtutils.client.features.end.slayer;

/**
 * The slayers: their names, the XP each level needs in total and what a boss of each tier gives. No game code.
 */
enum Slayer {

    ZOMBIE("Zombie", "Revenant Horror", usual(), 0, 5, 15, 200, 1_000, 5_000, 20_000, 100_000, 400_000, 1_000_000),
    SPIDER("Spider", "Tarantula Broodfather", usual(), 0, 5, 15, 200, 1_000, 5_000, 20_000, 100_000, 400_000, 1_000_000),
    WOLF("Wolf", "Sven Packmaster", usual(), 0, 10, 30, 250, 1_500, 5_000, 20_000, 100_000, 400_000, 1_000_000),
    ENDERMAN("Enderman", "Voidgloom Seraph", usual(), 0, 10, 30, 250, 1_500, 5_000, 20_000, 100_000, 400_000, 1_000_000),
    BLAZE("Blaze", "Inferno Demonlord", usual(), 0, 10, 30, 250, 1_500, 5_000, 20_000, 100_000, 400_000, 1_000_000),
    VAMPIRE("Vampire", "Riftstalker Bloodfiend", new long[]{0, 10, 25, 60, 120, 150}, 0, 20, 75, 240, 840, 2_400);

    private final String display;
    private final String boss;
    private final long[] gives;
    private final long[] needed;

    Slayer(String display, String boss, long[] gives, long... needed) {
        this.display = display;
        this.boss = boss;
        this.gives = gives;
        this.needed = needed;
    }

    //What a boss of each tier gives, the same for all but one
    private static long[] usual() {
        return new long[]{0, 5, 25, 100, 500, 1_500};
    }

    //As chat names it, such as "Enderman"
    String display() {
        return display;
    }

    //As the sidebar and Maddox's menus name it
    String boss() {
        return boss;
    }

    int maxLevel() {
        return needed.length - 1;
    }

    long needed(int level) {
        return needed[level];
    }

    //The XP a boss of this tier gives, or 0 if the tier is not known
    long gives(int tier) {
        return tier > 0 && tier < gives.length ? gives[tier] : 0;
    }

    long givesMost() {
        return gives[gives.length - 1];
    }
}
