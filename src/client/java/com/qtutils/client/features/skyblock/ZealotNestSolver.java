package com.qtutils.client.features.skyblock;

import java.util.ArrayList;
import java.util.List;

/**
 * Explains Combat XP rises in Dragon's Nest, where several mobs share the running total.
 *
 * <p>Every reward is {@code base XP x (1 + Combat Wisdom / 100) x Champion x event}, and Endermen
 * (Zealots included) also get the Enderman pet's wisdom. The latest message therefore reveals the
 * player's wisdom, which fixes what each other mob must have given. The earlier part of the rise is
 * then split into whole mobs, using the number of kill dings to choose between equal sums.
 *
 * <p>A Zealot killed with another pet out (in another loadout, say) is recognised by the reward it
 * gives without the Enderman bonus. The solver remembers that, because other mobs' rewards do not
 * show which pet is out.
 *
 * <p>The running total only shows whole points, but the fraction behind it carries over. Following
 * that fraction decides between sums that otherwise look equally likely, such as one Zealot against
 * two Obsidian Defenders.
 *
 * <p>Ender Dragons and End Stone Protectors are left out. Their large rewards simply fail to add up.
 */
final class ZealotNestSolver {

    /** Mobs that share Dragon's Nest, with their base Combat XP. */
    enum Mob {
        ZEALOT("Zealot", 109, true, 0, 0),
        SEER("Watcher/Seer", 82, false, 0, 1),
        DEFENDER("Obsidian Defender", 66, false, 0, 4),
        ENDERMITE_37("Endermite 37", 55, false, 0, ZealotNestSolver.ENDERMITE_COST),
        ENDERMAN_59("Enderman 59", 88, true, 1, ZealotNestSolver.RARE_COST),
        ENDERMITE_34("Endermite 34", 51, false, 3, ZealotNestSolver.RARE_COST * 3),
        ENDERMAN_51("Enderman 51", 76, true, 3, ZealotNestSolver.RARE_COST * 3),
        ENDERMAN_45("Enderman 45", 67, true, 3, ZealotNestSolver.RARE_COST * 3);

        private final String label;
        private final double baseXp;
        private final boolean enderman;
        private final int rarity;
        private final double splitCost;

        /**
         * Defines a mob.
         *
         * @param label    the display name
         * @param baseXp   the base Combat XP
         * @param enderman {@code true} if the Enderman pet bonus applies
         * @param rarity   how reluctant the solver is to read the latest reward as this mob;
         *                 {@code 0} for common ones
         * @param splitCost the penalty for assuming one of these among earlier kills
         */
        Mob(String label, double baseXp, boolean enderman, int rarity, double splitCost) {
            this.label = label;
            this.baseXp = baseXp;
            this.enderman = enderman;
            this.rarity = rarity;
            this.splitCost = splitCost;
        }

        /**
         * Returns the display name.
         *
         * @return the name
         */
        String label() {
            return label;
        }

        /**
         * Tells whether the mob is an Enderman, which the Enderman pet's bonus applies to.
         *
         * @return {@code true} for Zealots and plain Endermen
         */
        boolean isEnderman() {
            return enderman;
        }
    }

    /**
     * The player values that shape a reward.
     *
     * @param lowestWisdom  the lowest plausible Combat Wisdom without the pet
     * @param highestWisdom the highest plausible Combat Wisdom without the pet
     * @param petWisdom     the Enderman pet bonus
     * @param comboStep     the wisdom gained per combo tier
     * @param champion      the Champion multiplier, such as {@code 1.1}
     * @param event         the event multiplier, such as {@code 1.3}
     * @param shownWisdom   the tab list Combat Wisdom, or {@code -1} if unknown
     */
    record Player(double lowestWisdom, double highestWisdom, double petWisdom, double comboStep,
                  double champion, double event, double shownWisdom) {
    }

    /**
     * What the latest message turned out to be.
     *
     * @param mob      the mob
     * @param wisdom   the Combat Wisdom without the pet at that moment
     * @param champion {@code true} if Champion applied
     * @param pet      {@code false} if the Enderman pet was not out
     */
    record Latest(Mob mob, double wisdom, boolean champion, boolean pet) {
    }

    /**
     * What is known about the hidden fraction of the running total: it lies between the bounds.
     *
     * @param low  the lowest possible fraction
     * @param high the highest possible fraction
     */
    record Carry(double low, double high) {
        static final Carry UNKNOWN = new Carry(0, 1);
    }

    /**
     * A solved rise.
     *
     * @param earlier the kills before the latest one, empty if there were none or nothing added up
     * @param carry   the fraction now known
     */
    record Split(List<Mob> earlier, Carry carry) {
    }

    /**
     * One possible earlier kill.
     *
     * @param mob       the mob
     * @param reward    the XP it would have given
     * @param swapped   {@code 1} if this assumes the other weapon from the latest kill
     * @param tiersAway the combo tiers away from the latest kill
     * @param petChange {@code 1} if this assumes the other pet from the last one seen
     */
    private record Option(Mob mob, double reward, int swapped, int tiersAway, int petChange) {
    }

    private static final double WISDOM_TOLERANCE = 0.1;
    // Slack for the server's own arithmetic when comparing exact rewards with the total.
    private static final double ROUNDING_SLACK = 0.01;
    private static final int MOST_EARLIER_KILLS = 6;
    private static final double SMALLEST_REWARD = 40;
    private static final int VERY_RARE = 3;
    // Penalties for ranking sums that all add up. A rare mob outweighs everything else.
    static final double RARE_COST = 10_000;
    // Without the Enderman pet, a Zealot and an Endermite give exactly the XP of two Watchers
    // (109 + 55 = 2 x 82). Watchers are far more common, so the pair must cost more than two of them.
    static final double ENDERMITE_COST = 3;
    private static final double SWAP_PENALTY = 15;
    private static final double PET_PENALTY = 15;
    private static final double TIER_PENALTY = 6;
    // Penalties for each mob an explanation lacks that the name tags showed dying, or has beyond them.
    private static final double HINT_MISSING_PENALTY = 12;
    private static final double HINT_EXTRA_PENALTY = 3;
    private static final double DING_PENALTY = 10;
    private static final double KILL_PENALTY = 0.1;
    private static final double NO_PET_SCORE = 50;
    private static final double OFF_TAB_SCORE = 60;
    private static final double FRACTION_SCORE = 10;
    // The tab list drops the fraction, so the real value may be a little under one point higher.
    private static final double TAB_FRACTION = 0.95;
    private static final int MOST_TIERS = 3;

    private final List<Option> options = new ArrayList<>();
    private final int[] chosen = new int[MOST_EARLIER_KILLS];
    private double needed;
    // The latest kill; more of a rare mob like it are not unlikely among the earlier kills.
    private Mob latestMob;
    private Carry known = Carry.UNKNOWN;
    private double bestSum;
    private List<Mob> best;
    private double bestScore;
    // How many of each mob the name tags showed dying for the rise, or null; see setHint.
    private int[] hint;
    // The kill before the latest and its player values, or null; see setPrevious.
    private Latest previous;
    private Player previousPlayer;
    // Whether the Enderman pet was out for the last Zealot seen.
    private boolean petOut = true;

    /** Creates a solver. */
    ZealotNestSolver() {
    }

    /**
     * Sets what the name tags showed dying for the next rise. An explanation that agrees with it is
     * preferred. The counts are indexed by mob ordinal, and are only used if at least one mob was
     * seen.
     *
     * @param counts how many of each mob were seen dying, or {@code null} to use nothing
     */
    void setHint(int[] counts) {
        hint = counts;
    }

    /**
     * Sets the kill shown before the next rise, so earlier kills in the rise may be worth what it
     * was. Combat Wisdom can change by amounts other than a combo step, such as a radio signal
     * buff, and kills before the change keep the old reward.
     *
     * @param kill   the previous latest kill, or {@code null} to use none
     * @param player the player values that went with it
     */
    void setPrevious(Latest kill, Player player) {
        previous = kill;
        previousPlayer = player;
    }

    /**
     * Identifies the mob behind a reward. The right mob implies a whole (or half) number of Combat
     * Wisdom within the player's range, ideally one that agrees with the tab list.
     *
     * @param reward the reward shown
     * @param player the player values
     * @return the match, or {@code null} if no known mob fits
     */
    Latest identify(double reward, Player player) {
        return identify(reward, player, null);
    }

    /**
     * Identifies the mob behind a reward, leaving one mob out. This is for a reward that fits two
     * mobs, such as a Zealot without the pet and an Enderman with it, when something else, like the
     * coins paid, shows the first guess is wrong.
     *
     * @param reward   the reward shown
     * @param player   the player values
     * @param excluded the mob that must not be chosen, or {@code null} for none
     * @return the match, or {@code null} if no other known mob fits
     */
    Latest identify(double reward, Player player, Mob excluded) {
        Latest match = null;
        double matchScore = Double.MAX_VALUE;
        for (Mob mob : Mob.values()) {
            if (mob == excluded) continue;
            for (boolean champion : new boolean[] {true, false}) {
                for (boolean pet : new boolean[] {true, false}) {
                    // Only Zealots are looked for without the pet; it changes nothing for others.
                    if (!pet && mob != Mob.ZEALOT) continue;
                    double bonus = champion ? player.champion() : 1;
                    double multiplier = reward / (mob.baseXp * bonus * player.event());
                    double petBonus = (pet && mob.enderman) ? player.petWisdom() : 0;
                    double wisdom = (multiplier - 1) * 100 - petBonus;
                    if (wisdom < player.lowestWisdom() || wisdom > player.highestWisdom()) continue;
                    double fromWhole = Math.abs(wisdom - Math.round(wisdom));
                    double fromHalf = Math.abs(wisdom * 2 - Math.round(wisdom * 2)) / 2;
                    if (fromHalf > WISDOM_TOLERANCE) continue;
                    boolean whole = fromWhole <= WISDOM_TOLERANCE;
                    // Without the pet, other rewards could pass for a Zealot unless Champion applies.
                    if (!pet && !champion) continue;
                    // Very rare mobs need a clean match, or unlisted rewards would pass for them.
                    if (mob.rarity >= VERY_RARE && (!whole || !champion)) continue;
                    // Prefer common mobs, then the pet, a plausible wisdom and Champion.
                    double rounded = Math.round(wisdom * 2) / 2.0;
                    double doubt = (player.shownWisdom() >= 0)
                            ? tabScore(rounded, player)
                            : (whole ? 0 : FRACTION_SCORE);
                    double score = mob.rarity * 100 + (pet ? 0 : NO_PET_SCORE) + doubt
                            + (champion ? 0 : 1) + fromHalf;
                    if (score < matchScore) {
                        matchScore = score;
                        // Only a Zealot reward shows which pet is out.
                        boolean petSeen = (mob == Mob.ZEALOT) ? pet : petOut;
                        match = new Latest(mob, rounded, champion, petSeen);
                    }
                }
            }
        }
        if (match != null) petOut = match.pet();
        return match;
    }

    /**
     * Rates how well a wisdom value agrees with the tab list. The two may differ by whole combo
     * tiers, because the tab list updates late, and by the fraction it does not show.
     *
     * @param wisdom the implied Combat Wisdom
     * @param player the player values
     * @return the combo tiers apart, or a large score if they cannot be reconciled
     */
    private static double tabScore(double wisdom, Player player) {
        double step = player.comboStep();
        // The Enderman bonus only applies against Endermen, so the tab list leaves it out.
        double offset = wisdom - player.shownWisdom();
        double tiers = (step > 0) ? Math.floor((offset + WISDOM_TOLERANCE) / step) : 0;
        double fraction = offset - tiers * step;
        double apart = Math.abs(tiers);
        // The combo only has a few tiers, so a bigger difference means the reading is wrong.
        if (Math.abs(fraction) > TAB_FRACTION || apart > MOST_TIERS) return OFF_TAB_SCORE;
        return apart;
    }

    /**
     * Splits a rise into the latest kill and the kills before it.
     *
     * @param rise     the whole points gained
     * @param latest   the identified latest kill
     * @param player   the player values
     * @param expected how many earlier kills the dings suggest, only a hint because other players'
     *                 kills can ding too
     * @param carry    what is known about the fraction before the rise
     * @return the earlier kills and the fraction afterwards
     */
    Split explain(double rise, Latest latest, Player player, int expected, Carry carry) {
        latestMob = latest.mob();
        double latestReward = reward(latest.mob(), latest.wisdom(), latest.champion(),
                latest.pet(), player);
        // The earlier kills plus the old fraction must account for the rest of the rise.
        needed = rise - latestReward;
        if (needed < SMALLEST_REWARD) {
            Carry next = narrow(carry, needed);
            return new Split(new ArrayList<>(), next);
        }
        buildOptions(latest, player);
        List<Mob> found = solve(expected, carry);
        double foundScore = bestScore;
        double foundSum = bestSum;
        Carry used = carry;
        // The remembered fraction is wrong after an earlier misreading, and would then force an
        // unlikely sum. It only settles choices between equally likely ones.
        if (!carry.equals(Carry.UNKNOWN)) {
            List<Mob> free = solve(expected, Carry.UNKNOWN);
            boolean likelier = bestScore < foundScore;
            if (likelier) {
                found = free;
                foundSum = bestSum;
                used = Carry.UNKNOWN;
            }
        }
        if (found.isEmpty()) return new Split(found, Carry.UNKNOWN);
        Carry next = narrow(used, needed - foundSum);
        return new Split(found, next);
    }

    /**
     * Searches for the best set of earlier kills.
     *
     * @param expected how many earlier kills the dings suggest
     * @param carry    what is known about the fraction before the rise
     * @return the kills, empty if nothing adds up
     */
    private List<Mob> solve(int expected, Carry carry) {
        known = carry;
        best = new ArrayList<>();
        bestScore = Double.MAX_VALUE;
        int wanted = Math.max(1, Math.min(expected, MOST_EARLIER_KILLS));
        for (int count = 1; count <= MOST_EARLIER_KILLS; count++) {
            // Matching the dings matters, but enough wisdom changes can still outweigh it.
            double countScore = Math.abs(count - wanted) * DING_PENALTY + count * KILL_PENALTY;
            if (countScore >= bestScore) continue;
            search(0, 0, count, 0, countScore);
        }
        return best;
    }

    /**
     * Updates the fraction once the XP of a rise is accounted for. The old fraction must lie within
     * one point above what is left over.
     *
     * @param before   the fraction known before the rise
     * @param leftOver the rise minus the exact XP of its kills
     * @return the fraction afterwards, unknown if the two cannot both be right
     */
    private static Carry narrow(Carry before, double leftOver) {
        double low = Math.max(before.low(), leftOver - ROUNDING_SLACK);
        double high = Math.min(before.high(), leftOver + 1 + ROUNDING_SLACK);
        if (high <= low) return Carry.UNKNOWN;
        double newLow = Math.max(0, low - leftOver);
        double newHigh = Math.min(1, high - leftOver);
        return new Carry(newLow, newHigh);
    }

    /**
     * Works out the exact XP of a kill.
     *
     * @param mob      the mob
     * @param wisdom   the Combat Wisdom without the pet
     * @param champion {@code true} if Champion applied
     * @param pet      {@code true} if the Enderman pet was out
     * @param player   the player values
     * @return the XP
     */
    private static double reward(Mob mob, double wisdom, boolean champion, boolean pet,
                                 Player player) {
        double petBonus = (mob.enderman && pet) ? player.petWisdom() : 0;
        double bonus = champion ? player.champion() : 1;
        return mob.baseXp * (1 + (wisdom + petBonus) / 100) * bonus * player.event();
    }

    /**
     * Lists the rewards an earlier kill could have given: the same combo tier, one above, or lower
     * ones, with the held or a swapped weapon.
     *
     * @param latest the identified latest kill
     * @param player the player values
     */
    private void buildOptions(Latest latest, Player player) {
        options.clear();
        for (Mob mob : Mob.values()) {
            for (int tier = -3; tier <= 1; tier++) {
                addOptions(mob, latest, player, tier, latest.pet(), 0);
                // The pet only matters to Endermen, and may have been changed during the rise.
                if (mob.enderman) addOptions(mob, latest, player, tier, !latest.pet(), 1);
            }
        }
        addPreviousOptions(latest);
        options.sort((first, second) -> Double.compare(second.reward(), first.reward()));
    }

    /**
     * Adds each mob's reward at the previous kill's wisdom, weapon and pet, when they differ from
     * the latest kill's. They cost as much as one combo tier away.
     *
     * @param latest the identified latest kill
     */
    private void addPreviousOptions(Latest latest) {
        if (previous == null || previousPlayer == null) return;
        boolean same = Math.abs(previous.wisdom() - latest.wisdom()) < WISDOM_TOLERANCE
                && previous.champion() == latest.champion() && previous.pet() == latest.pet();
        if (same) return;
        for (Mob mob : Mob.values()) {
            double reward = reward(mob, previous.wisdom(), previous.champion(), previous.pet(),
                    previousPlayer);
            options.add(new Option(mob, reward, 0, 1, 0));
        }
    }

    /**
     * Adds one earlier kill's rewards with the held and a swapped weapon.
     *
     * @param mob       the mob
     * @param latest    the identified latest kill
     * @param player    the player values
     * @param tier      the combo tiers from the latest kill
     * @param pet       {@code true} to include the Enderman pet bonus
     * @param petChange {@code 1} if this is the other pet from the last one seen
     */
    private void addOptions(Mob mob, Latest latest, Player player, int tier, boolean pet,
                            int petChange) {
        double petBonus = (mob.enderman && pet) ? player.petWisdom() : 0;
        double wisdom = latest.wisdom() + tier * player.comboStep() + petBonus;
        double plain = mob.baseXp * (1 + wisdom / 100) * player.event();
        int distance = Math.abs(tier);
        int held = latest.champion() ? 0 : 1;
        double withChampion = plain * player.champion();
        options.add(new Option(mob, withChampion, held, distance, petChange));
        options.add(new Option(mob, plain, 1 - held, distance, petChange));
    }

    /**
     * Rates how far an explanation is from the mobs the name tags showed dying.
     *
     * @param earlier the earlier kills of the explanation; the latest kill is added
     * @return the penalty, {@code 0} without a hint
     */
    private double hintPenalty(List<Mob> earlier) {
        if (hint == null) return 0;
        int[] counts = new int[Mob.values().length];
        counts[latestMob.ordinal()]++;
        for (Mob mob : earlier) counts[mob.ordinal()]++;
        double penalty = 0;
        for (int index = 0; index < counts.length; index++) {
            // The tags can miss a kill, so a mob they did not show costs less than one they did.
            int missing = Math.max(0, hint[index] - counts[index]);
            int extra = Math.max(0, counts[index] - hint[index]);
            penalty += missing * HINT_MISSING_PENALTY + extra * HINT_EXTRA_PENALTY;
        }
        return penalty;
    }

    /**
     * Tries every combination of a given size, from the largest rewards down.
     *
     * @param from  the first option that may still be used
     * @param depth the kills chosen so far
     * @param count the kills to choose
     * @param sum   the XP chosen so far
     * @param score the penalty so far; lower is better
     */
    private void search(int from, int depth, int count, double sum, double score) {
        if (score >= bestScore) return;
        if (depth == count) {
            double leftOver = needed - sum;
            double low = Math.max(known.low(), leftOver - ROUNDING_SLACK);
            double high = Math.min(known.high(), leftOver + 1 + ROUNDING_SLACK);
            if (high <= low) return;
            List<Mob> mobs = new ArrayList<>();
            for (int index = 0; index < count; index++) {
                Option option = options.get(chosen[index]);
                mobs.add(option.mob());
            }
            double total = score + hintPenalty(mobs);
            if (total >= bestScore) return;
            bestScore = total;
            bestSum = sum;
            best = mobs;
            return;
        }
        int left = count - depth;
        double smallest = options.get(options.size() - 1).reward();
        for (int index = from; index < options.size(); index++) {
            Option option = options.get(index);
            double reward = option.reward();
            // Later options are smaller, so once even this size is too little, stop.
            if (sum + reward * left < needed - known.high() - ROUNDING_SLACK) return;
            double most = needed - known.low() + 1 + ROUNDING_SLACK;
            if (sum + reward + smallest * (left - 1) > most) continue;
            boolean sameRare = option.mob() == latestMob && option.mob().rarity >= 1;
            double splitCost = sameRare ? 0 : option.mob().splitCost;
            double penalty = splitCost + option.swapped() * SWAP_PENALTY
                    + option.tiersAway() * TIER_PENALTY + option.petChange() * PET_PENALTY;
            chosen[depth] = index;
            search(index, depth + 1, count, sum + reward, score + penalty);
        }
    }
}