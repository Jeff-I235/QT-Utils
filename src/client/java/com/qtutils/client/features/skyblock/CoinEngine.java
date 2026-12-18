package com.qtutils.client.features.skyblock;

import java.util.Map;

/**
 * Calculates the coins a mob pays when killed. It has no game or tracker code, so any feature can
 * use it.
 *
 * <p>Every source on the wiki's list of coin modifiers is an addition to the mob's base coins, and
 * the Bestiary bonus of the mob's family multiplies the total:
 *
 * <pre>
 * coins = floor((1 + bestiary) * (base
 *         + ceil(0.3 * Scavenger * mobLevel) * Eleanor
 *         + accessoryPerLevel * mobLevel
 *         + Midas Touch + Champion + Bank + Mercenary Armor
 *         + Golden Dragon + Hound + Grandma Wolf combo))
 *         + Raider Sword
 * </pre>
 *
 * <p>The accessory coins are not rounded (a payment of 224 coins on an Endermite shows it). The rounding of the other terms, the mob levels and the way the Bestiary multiplies everything (including the
 * pet coins) were checked against recorded purse payments. So were Eleanor's Armor (the 1.3 multiplies
 * the rounded Scavenger coins, and its three Bank:5 pieces add 7.5), the Hound pet (+100 before the
 * Bestiary bonus) and the Raider Sword (+20 after the Bestiary bonus, so it is not multiplied).
 * Mercenary Armor added nothing to End payments, so its coins are 0. Champion coins have not been seen
 * in a payment yet.
 */
final class CoinEngine {

    /**
     * A mob that pays coins.
     *
     * @param name      the display name
     * @param family    the Bestiary family whose bonus applies
     * @param fallback  another family to use if the first is unknown, or an empty string
     * @param level     the mob level
     * @param baseCoins the coins with no bonuses
     */
    record Mob(String name, String family, String fallback, int level, int baseCoins) {
    }

    /** The Zealot of Dragon's Nest. */
    static final Mob ZEALOT = new Mob("Zealot", "Zealot", "", 73, 24);
    /** The Watcher, which the Bestiary calls a Seer. */
    static final Mob WATCHER = new Mob("Watcher", "Seer", "", 55, 18);
    /** The Obsidian Defender. */
    static final Mob OBSIDIAN_DEFENDER = new Mob("Obsidian Defender", "Obsidian Defender", "", 44, 14);
    /** The Endermite. */
    static final Mob ENDERMITE = new Mob("Endermite", "Endermite", "", 37, 12);
    /** The Enderman that walks among the Zealots; its XP can be close to a Zealot's without the pet. */
    static final Mob ENDERMAN = new Mob("Enderman", "Enderman", "", 59, 19);
    /** The Endermite that spawns in Dragon's Nest. */
    static final Mob NEST_ENDERMITE = new Mob("Nest Endermite", "Endermite", "", 50, 16);
    /** The Zealot Bruiser of the Hideout. */
    static final Mob ZEALOT_BRUISER = new Mob("Zealot Bruiser", "Zealot Bruiser", "Zealot", 115, 38);

    /**
     * Everything about the player that adds coins, apart from what the weapon in hand and the combo
     * add.
     *
     * @param accessoryPerLevel  the Scavenger accessory coins per mob level, {@code 0} for none
     * @param mercenaryArmor     {@code true} if the full Mercenary Armor set is worn
     * @param eleanorMultiplier  the multiplier Eleanor's Armor puts on Scavenger coins, {@code 1} for
     *                           none
     * @param midasCoins         the Midas Touch coins, {@code 0} to {@code 10}
     * @param bankCoins          the coins from Bank enchants on the worn armor
     * @param petCoins           the coins from the active pet: Golden Dragon and Hound
     * @param comboCoinsPerStep  the coins each Grandma Wolf combo step adds
     * @param bestiaryPercent    the coin bonus of each Bestiary family, in percent, by family name
     */
    record Sources(double accessoryPerLevel, boolean mercenaryArmor, double eleanorMultiplier,
                   int midasCoins, double bankCoins, int petCoins, int comboCoinsPerStep,
                   Map<String, Integer> bestiaryPercent) {

        /**
         * Returns the same sources with other pet coins.
         *
         * @param coins the pet coins
         * @return the copy
         */
        Sources withPetCoins(int coins) {
            return new Sources(accessoryPerLevel, mercenaryArmor, eleanorMultiplier, midasCoins,
                    bankCoins, coins, comboCoinsPerStep, bestiaryPercent);
        }

        /**
         * Returns the Bestiary bonus for a mob.
         *
         * @param mob the mob
         * @return the percent, {@code 0} if its family has not been read
         */
        int bestiaryFor(Mob mob) {
            Integer own = bestiaryPercent.get(mob.family());
            if (own != null) return own;
            Integer other = bestiaryPercent.get(mob.fallback());
            return (other == null) ? 0 : other;
        }
    }

    /**
     * What the killing blow depends on.
     *
     * @param scavengerLevel the Scavenger enchant of the weapon
     * @param championLevel  the Champion level if the kill was a second hit, otherwise {@code 0}
     * @param comboSteps     the combo coin bonuses active, {@code 0} to {@code 3}
     * @param weaponCoins    the flat coins of the weapon, {@code 20} for a Raider Sword
     */
    record Hit(int scavengerLevel, int championLevel, int comboSteps, int weaponCoins) {
    }

    /** Mercenary Armor adds this many coins on mobs of at least {@link #MERCENARY_MIN_LEVEL}; payments showed none. */
    static final int MERCENARY_COINS = 0;
    /** The lowest mob level that Mercenary Armor and the Raider Sword pay on. */
    static final int MERCENARY_MIN_LEVEL = 10;
    /** The coins of a Raider Sword. */
    static final int RAIDER_COINS = 20;
    /** Golden Dragon coins for each maxed combat pet. */
    static final int GOLDEN_DRAGON_PER_PET = 5;
    /** The most the Hound pet adds. */
    static final int HOUND_MAX_COINS = 100;

    private static final double SCAVENGER_PER_TIER = 0.3;
    private static final double CHAMPION_FIRST_TIER = 1.4;
    private static final double CHAMPION_PER_TIER = 0.4;
    private static final double BANK_PER_TIER = 0.5;
    private static final double TOLERANCE = 1e-6;

    /** Not used: every method is static. */
    private CoinEngine() {
    }

    /**
     * Sources with nothing known: no bonuses and no Bestiary multiplier.
     *
     * @return the empty sources
     */
    static Sources none() {
        return new Sources(0, false, 1, 0, 0, 0, 0, Map.of());
    }

    /**
     * Calculates the coins for one kill.
     *
     * @param mob     the mob
     * @param sources the player's coin sources
     * @param hit     the weapon and combo of the kill
     * @return the coins the purse should show
     */
    static int perKill(Mob mob, Sources sources, Hit hit) {
        double scavengerExact = SCAVENGER_PER_TIER * hit.scavengerLevel() * mob.level();
        // The tolerance stops a whole number such as 99.00000000000001 rounding up.
        double scavengerRounded = Math.ceil(scavengerExact - TOLERANCE);
        // Eleanor's Armor multiplies the rounded Scavenger coins.
        double scavenger = scavengerRounded * sources.eleanorMultiplier();
        double accessory = sources.accessoryPerLevel() * mob.level();
        boolean highLevel = mob.level() >= MERCENARY_MIN_LEVEL;
        double mercenary = (sources.mercenaryArmor() && highLevel) ? MERCENARY_COINS : 0;
        double weaponFlat = highLevel ? hit.weaponCoins() : 0;
        double combo = (double) hit.comboSteps() * sources.comboCoinsPerStep();
        double sum = mob.baseCoins() + scavenger + accessory + mercenary + combo
                + sources.midasCoins() + sources.bankCoins() + sources.petCoins()
                + championCoins(hit.championLevel());
        double multiplier = 1 + sources.bestiaryFor(mob) / 100.0;
        int bestiaryCoins = (int) Math.floor(sum * multiplier + TOLERANCE);
        // The Raider Sword's coins come after the Bestiary bonus.
        return bestiaryCoins + (int) weaponFlat;
    }

    /**
     * Returns the Champion coins for an enchant level.
     *
     * @param level the Champion level, {@code 0} for none
     * @return the coins
     */
    static double championCoins(int level) {
        if (level <= 0) return 0;
        return CHAMPION_FIRST_TIER + CHAMPION_PER_TIER * (level - 1);
    }

    /**
     * Returns the coins of a Bank enchant.
     *
     * @param tier the Bank level, {@code 1} to {@code 5}
     * @return the coins
     */
    static double bankCoins(int tier) {
        return Math.max(0, tier) * BANK_PER_TIER;
    }

    /**
     * Returns the multiplier Eleanor's Armor puts on Scavenger coins.
     *
     * @param pieces the pieces worn, {@code 0} to {@code 4}
     * @return {@code 1} for fewer than two, {@code 1.1} for two, {@code 1.2} for three, {@code 1.3}
     *         for the full set
     */
    static double eleanorMultiplier(int pieces) {
        if (pieces < 2) return 1;
        return 1 + 0.1 * (Math.min(pieces, 4) - 1);
    }

    /**
     * Returns the Golden Dragon coins.
     *
     * @param maxedCombatPets the unique combat pets at their maximum level, the Golden Dragon
     *                        included
     * @return the coins
     */
    static int goldenDragonCoins(int maxedCombatPets) {
        return GOLDEN_DRAGON_PER_PET * Math.max(0, maxedCombatPets);
    }

    /**
     * Returns the Hound pet coins. The wiki gives only the top value; the amount is taken to grow
     * with the pet's level.
     *
     * @param petLevel the pet's level
     * @return the coins, up to {@link #HOUND_MAX_COINS}
     */
    static int houndCoins(int petLevel) {
        return Math.max(0, Math.min(petLevel, HOUND_MAX_COINS));
    }
}
