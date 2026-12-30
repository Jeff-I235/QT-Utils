package com.qtutils.client.features.end.zealot;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Game-independent counting for {@link ZealotTrackerFeature}.
 *
 * <p>The Action Bar shows {@code +X Combat (total/next)}, where {@code X} is the reward of the latest
 * kill only and {@code total} is an exact running value. The number of new kills is therefore the
 * rise of the total divided by {@code X}. Kills whose message was never shown are still included in
 * the next rise.
 *
 * <p>A reward is the mob's base XP times the player's multiplier. Dragon's Nest has standard
 * Zealots. The Bruiser Hideout has Bruisers, plus the smaller reward of a Special Zealot, which has
 * the same base as a standard Zealot. The multiplier is remembered rather than the XP, so it still
 * applies after moving between the two areas.
 *
 * <p>Dragon's Nest has many other mobs, whose XP lands in the same running total.
 * {@link ZealotNestSolver} splits each rise there into mobs, and only the Zealots are counted.
 *
 * <p>A runic mob gives Runecrafting XP and no Combat XP, so it is counted from the Runecrafting
 * message instead. In Dragon's Nest it is left out if another mob was seen dying for it. If a Combat
 * message replaced the Runecrafting one, a runic Zealot or Bruiser counts by its health.
 */
final class ZealotKillEngine {

    //Farming areas
    enum Area { NONE, DRAGONS_NEST, BRUISER_HIDEOUT }

    //What a displayed reward looks like
    private enum Reward { MAIN, SPECIAL, UNKNOWN }

    //Player stats used to calculate per-kill rewards
    static final class Stats {
        double petWisdom = 50;
        double comboWisdomPerTier = 5;
        double eventXpPercent = 30;
        double tabWisdom = -1;
        //Champion or Toxophilite level of the weapon; the two give the same Combat XP bonus
        int xpEnchantLevel;

        //Creates stats with the default bonuses
        Stats() {
        }
    }

    private static final long NEVER = -1_000_000_000_000L;
    private static final long IDLE_PAUSE_MS = 30_000L;
    private static final long LONG_GAP_MS = 5_000L;
    private static final long STALE_GAP_MS = 60_000L;
    private static final long RECENT_DING_MS = 1_500L;
    //A boss's own kill dings arrive within this time of its DOWN! message
    private static final long BOSS_DING_MS = 300L;
    private static final int MAX_KILLS_PER_GAIN = 40;
    //How far back the kills count when telling Endermen from Zealots
    private static final long ENDERMAN_WINDOW_MS = 2_500L;
    //A Zealot among Bruisers must fit the XP this many points better than Bruisers alone would
    private static final double ZEALOT_SPLIT_COST = 2;
    //How far a split of a Hideout rise may be from the XP: the hidden fraction of the running total
    //and rounding, which is a little over one point. A share of the rise could be added for drift.
    private static final double SPLIT_TOLERANCE_POINTS = 1.6;
    private static final double SPLIT_TOLERANCE_SHARE = 0;
    private static final int SAMPLES_TO_LEARN = 5;
    private static final double FORMULA_SLACK = 0.01;
    private static final double LEARNED_SPREAD = 0.16;
    private static final double DRIFT_SPREAD = 0.03;
    //Combat XP bonus of Champion and Toxophilite, by level. Level 0 is no enchant.
    private static final double[] XP_ENCHANT_PERCENT = {
        0, 3, 3.78, 4.56, 5.33, 6.11, 6.89, 7.67, 8.44, 9.22, 10};
    //Used only until the tab list has shown Combat Wisdom
    private static final double MOST_UNKNOWN_WISDOM = 300;
    private static final double ZEALOT_BASE_XP = 109;
    private static final double BRUISER_BASE_XP = 172;
    private static final double WISDOM_ABOVE = 25;

    private static final Pattern BANNER_PATTERN = Pattern.compile(
            "\\+([0-9][0-9,]*(?:\\.[0-9]+)?)\\s+Combat\\s*\\(([^)]*)\\)");
    private static final Pattern EXACT_PROGRESS_PATTERN = Pattern.compile("([0-9][0-9,]*)/([^/]+)");
    private static final Pattern RUNE_PATTERN = Pattern.compile(
            "\\+([0-9][0-9,]*(?:\\.[0-9]+)?)\\s+Runecrafting\\s*\\(([^)]*)\\)");
    private static final long RUNE_NOTICE_MS = 3_000L;
    private static final long RUNE_MEMORY_MS = 120_000L;
    private static final int MOST_HIDDEN_RUNIC = 3;
    private static final double HIDDEN_RUNIC_SLACK = 0.05;
    //A runic mob's death and ding come within this time of its Runecrafting message
    private static final long RUNIC_WINDOW_MS = 300L;
    //A runic mob whose Runecrafting message has not come by then is counted without it
    private static final long RUNIC_WAIT_MS = 1_500L;
    //A rise with this many kill dings, and XP of that many of the latest reward, is a swarm
    private static final int BULK_MIN_DINGS = 8;
    private static final double BULK_TOLERANCE = 0.04;

    private final Deque<Long> recentDings = new ArrayDeque<>();
    private final ZealotNestSolver nestSolver = new ZealotNestSolver();
    private final NestKills nestKills = new NestKills();
    //When the previous Nest rise was counted, or a Hideout one came
    private long lastNestRiseMillis = NEVER;
    private final Map<ZealotNestSolver.Mob, Integer> nestTally = new EnumMap<>(ZealotNestSolver.Mob.class);

    private Stats stats = new Stats();
    private Area area = Area.BRUISER_HIDEOUT;
    private int charmedSpecials;
    private boolean areaAllowed;

    private int xpKills;
    private int dings;
    private int ignoredXp;
    private int specials;
    private int eyes;
    private int totalAtSpecial;
    private int totalAtLobbyStart;
    private long lastXpMillis = NEVER;
    //When the farming area last changed, and the dings heard since. A boss fight in the Nest puts
    //its Combat XP into the first rise after the player is back, so that rise needs these dings
    private long areaChangedMillis = NEVER;
    private boolean areaChangePending;
    private int dingsSinceAreaChange;
    //When a dragon or End Stone Protector last died, and the kill dings heard since, not counting
    //the boss's own dings that come with its death message
    private long bossDownMillis = NEVER;
    private int dingsSinceBoss;
    private int dingsSinceXp;
    private boolean startingOver;

    private long lastXpTotal = -1;
    //The latest Nest kill before this one, for kills hidden while the player's bonus changed
    private ZealotNestSolver.Latest previousLatest;
    //The player values that went with #previousLatest
    private ZealotNestSolver.Player previousPlayer;
    private String lastProgress = "";
    private long lastRuneTotal = -1;
    private String lastRuneProgress = "";
    private long lastRuneMillis = NEVER;
    private long lastRuneNoticeMillis = NEVER;
    private int runicKills;
    private int runicOtherMobs;
    //Runic mobs counted by their health, whose XP the next Runecrafting total still holds
    private int runicAhead;
    private final List<RunicGain> pendingRunic = new ArrayList<>();
    private double lastXpPerKill;
    private boolean exactTotalSeen;
    private double lastMultiplier;
    private double learnedMultiplier;
    private double candidateMultiplier;
    private int candidateSamples;
    private int candidateKills;

    private long lastKillMillis = NEVER;
    private long lastTickMillis = NEVER;
    private long activeMillis;

    /**
     * A Runecrafting rise waiting for the deaths around it.
     *
     * @param time  when it arrived
     * @param kills how many runic mobs it holds
     */
    private record RunicGain(long time, int kills) {
    }

    //Creates an empty engine
    ZealotKillEngine() {
    }

    /**
     * Updates settings and gating.
     *
     * @param newStats   the player stats
     * @param newArea    the current farming area; {@code NONE} keeps the last known one
     * @param areaOk     {@code true} if the area setting allows counting
     */
    void configure(Stats newStats, Area newArea, boolean areaOk) {
        stats = newStats;
        if (newArea != Area.NONE && newArea != area) {
            areaChangePending = true;
            area = newArea;
        }
        areaAllowed = areaOk;
    }

    /**
     * Calculates how much base Combat XP is multiplied.
     *
     * @param wisdom   the total Combat Wisdom
     * @param champion {@code true} if the Champion bonus applies
     * @return the multiplier
     */
    private double multiplier(double wisdom, boolean champion) {
        double championBonus = champion ? xpEnchantPercent() : 0;
        double result = 1 + wisdom / 100;
        result *= 1 + championBonus / 100;
        result *= 1 + stats.eventXpPercent / 100;
        return result;
    }

    /**
     * Returns the Combat XP bonus of the weapon's Champion or Toxophilite enchant.
     *
     * @return the bonus in percent, {@code 0} without either
     */
    private double xpEnchantPercent() {
        int highest = XP_ENCHANT_PERCENT.length - 1;
        int level = Math.max(0, Math.min(highest, stats.xpEnchantLevel));
        return XP_ENCHANT_PERCENT[level];
    }

    /**
     * Returns the smallest expected multiplier: no combo and a swapped weapon.
     *
     * @return the multiplier
     */
    private double lowestMultiplier() {
        double comboRange = 3 * stats.comboWisdomPerTier;
        //The tab value may or may not already include combo wisdom, so allow for both
        double wisdom = (stats.tabWisdom >= 0) ? Math.max(0, stats.tabWisdom - comboRange) : 0;
        return multiplier(wisdom, false);
    }

    /**
     * Returns the largest expected multiplier: full combo with Champion.
     *
     * @return the multiplier
     */
    private double highestMultiplier() {
        double comboRange = 3 * stats.comboWisdomPerTier;
        //The Enderman pet bonus only applies to Endermen, so the tab value may leave it out
        double wisdom = (stats.tabWisdom >= 0)
                ? stats.tabWisdom + stats.petWisdom + comboRange
                : MOST_UNKNOWN_WISDOM;
        return multiplier(wisdom, true);
    }

    /**
     * Returns the base XP of the usual mob in the current area.
     *
     * @return the base XP
     */
    private double mainBaseXp() {
        return (area == Area.DRAGONS_NEST) ? ZEALOT_BASE_XP : BRUISER_BASE_XP;
    }

    /**
     * Notes that a dragon or End Stone Protector died. Its Combat XP arrives in a later rise with no
     * message of its own, so that rise is counted from the kill dings heard after this.
     *
     * @param now the current time
     */
    void onBossDown(long now) {
        bossDownMillis = now;
        dingsSinceBoss = 0;
    }

    /**
     * Stamps a pending area change with the time of the first event after it.
     *
     * @param now the current time
     */
    private void noteAreaChange(long now) {
        if (!areaChangePending) return;
        areaChangePending = false;
        areaChangedMillis = now;
        dingsSinceAreaChange = 0;
    }

    /**
     * Counts a kill ding. Dings are used to check a rise after a long gap.
     *
     * @param now the current time
     */
    void onKillDing(long now) {
        noteAreaChange(now);
        dingsSinceAreaChange++;
        if (now - bossDownMillis > BOSS_DING_MS) dingsSinceBoss++;
        nestKills.onDing(now);
        dingsSinceXp++;
        recentDings.addLast(now);
        dropOldDings(now);
        if (areaAllowed) dings++;
    }

    /**
     * Forgets dings too old to belong to the next Combat XP message.
     *
     * @param now the current time
     */
    private void dropOldDings(long now) {
        while (!recentDings.isEmpty() && now - recentDings.peekFirst() > RECENT_DING_MS) {
            recentDings.removeFirst();
        }
    }

    /**
     * Counts new kills from a Combat XP Action Bar message.
     *
     * @param now  the current time
     * @param text the plain Action Bar text
     */
    void onActionBar(long now, String text) {
        noteAreaChange(now);
        Matcher rune = RUNE_PATTERN.matcher(text);
        if (rune.find()) {
            double runeXp = Double.parseDouble(rune.group(1).replace(",", ""));
            if (runeXp > 0) onRuneGain(now, runeXp, rune.group(2).trim());
        }
        Matcher banner = BANNER_PATTERN.matcher(text);
        if (!banner.find()) return;
        String digits = banner.group(1).replace(",", "");
        double perKill = Double.parseDouble(digits);
        if (perKill <= 0) return;

        String progress = banner.group(2).trim();
        Matcher exact = EXACT_PROGRESS_PATTERN.matcher(progress);
        if (exact.matches()) {
            String totalDigits = exact.group(1).replace(",", "");
            long total = Long.parseLong(totalDigits);
            String requirement = exact.group(2);
            onExactTotal(now, perKill, total, requirement);
        } else if (!progress.equals(lastProgress)) {
            //A percentage or shortened total cannot be subtracted, so count one kill per change
            lastProgress = progress;
            countXp(now, perKill, perKill, 1);
        }
    }

    /**
     * Notes a {@code Runecrafting: +N XP} chat message. The Runecrafting gain that follows it is
     * not from a runic mob.
     *
     * @param now the current time
     */
    void onRuneNotice(long now) {
        lastRuneNoticeMillis = now;
    }

    /**
     * Counts runic mobs. Such a kill gives Runecrafting XP and no Combat XP, so it never shows in
     * the Combat XP total. The Runecrafting total also reveals kills whose message was covered by
     * a later one.
     *
     * @param now      the current time
     * @param perKill  the Runecrafting XP shown
     * @param progress the text in brackets
     */
    private void onRuneGain(long now, double perKill, String progress) {
        if (progress.equals(lastRuneProgress)) return;
        lastRuneProgress = progress;
        long previous = lastRuneTotal;
        Matcher exact = EXACT_PROGRESS_PATTERN.matcher(progress);
        long total = exact.matches() ? Long.parseLong(exact.group(1).replace(",", "")) : -1;
        lastRuneTotal = total;
        long since = now - lastRuneMillis;
        lastRuneMillis = now;
        //A chat message since the last gain means part of the rise came from elsewhere
        boolean announced = now - lastRuneNoticeMillis <= RUNE_NOTICE_MS;
        boolean unclear = lastRuneNoticeMillis >= now - since;
        //Outside a farming session a Runecrafting rise is not a kill to count
        boolean farming = now - lastKillMillis <= STALE_GAP_MS;
        int ahead = runicAhead;
        runicAhead = 0;
        nestKills.onRunicMessage();
        if (announced || !allowed() || !farming) return;
        //Its ding must not suggest an extra kill in the next Combat XP rise
        if (dingsSinceXp > 0) dingsSinceXp--;
        recentDings.pollLast();

        int kills = 1;
        if (!unclear && previous >= 0 && total > previous) {
            double hidden = (total - previous - perKill) / perKill;
            long whole = Math.round(hidden);
            boolean clean = whole >= 0 && Math.abs(hidden - whole) <= HIDDEN_RUNIC_SLACK;
            if (clean && whole <= MOST_HIDDEN_RUNIC && since <= RUNE_MEMORY_MS) kills += (int) whole;
            //Those already counted by their health are in this rise too
            if (clean) kills = (int) Math.min(kills, Math.max(0, whole + 1 - ahead));
        }
        if (kills == 0) return;
        pendingRunic.add(new RunicGain(now, kills));
        if (area != Area.DRAGONS_NEST) settleRunic(now);
    }

    /**
     * Counts the runic mobs once their deaths have been seen. In Dragon's Nest one is left out if
     * another mob died for it. Hidden kills found in the same Runecrafting rise are counted.
     *
     * @param now the current time
     */
    private void settleRunic(long now) {
        while (!pendingRunic.isEmpty()) {
            RunicGain gain = pendingRunic.get(0);
            boolean nest = area == Area.DRAGONS_NEST;
            if (nest && now - gain.time() < RUNIC_WINDOW_MS) return;
            pendingRunic.remove(0);
            int kills = gain.kills();
            if (nest && wasOtherMob(gain.time(), now)) {
                kills--;
                runicOtherMobs++;
            }
            if (kills <= 0) continue;
            runicKills += kills;
            addXpKills(now, kills);
        }
    }

    /**
     * Counts the runic Zealots and Bruisers the player was seen killing whose Runecrafting message
     * never showed, as another message took its place.
     *
     * @param now the current time
     */
    private void countSilentRunic(long now) {
        int kills = nestKills.takeRunic(now - RUNIC_WAIT_MS, now);
        if (kills == 0 || !allowed()) return;
        runicAhead += kills;
        runicKills += kills;
        addXpKills(now, kills);
    }

    /**
     * Compares an exact running total with the previous one. The baseline is updated even while
     * counting is not allowed, so kills made then are never added later.
     *
     * @param now         the current time
     * @param perKill     the reward of the latest kill
     * @param total       the running Combat XP value
     * @param requirement the text after the slash, which changes on level up
     */
    private void onExactTotal(long now, double perKill, long total, String requirement) {
        long previous = lastXpTotal;
        boolean sameLevel = requirement.equals(lastProgress);
        lastXpTotal = total;
        lastProgress = requirement;
        exactTotalSeen = true;

        boolean levelledUp = previous >= 0 && !sameLevel;
        boolean first = previous < 0 || levelledUp;
        long rise = total - previous;
        //The message repeats while it stays on screen
        if (!first && rise <= 0) return;

        long gap = now - lastXpMillis;
        boolean stale = gap > STALE_GAP_MS;
        //After a reset, or a very long gap in the Hideout, the rise reaches back too far to be
        //counted. Dragon's Nest rises must add up to whole mobs, so they can still be checked.
        boolean onlyLatest = first || startingOver || (stale && area != Area.DRAGONS_NEST);
        int heard = dingsSinceXp;
        dropOldDings(now);
        int justHeard = recentDings.size();
        //After moving to another area during the gap, the dings since arriving are this rise's kills
        int sinceArrival = (areaChangedMillis > lastXpMillis) ? dingsSinceAreaChange : -1;
        //Without an area change seen, a boss that died in the gap marks where this rise's kills start
        if (sinceArrival < 0 && bossDownMillis > lastXpMillis) sinceArrival = dingsSinceBoss;
        lastXpMillis = now;
        dingsSinceXp = 0;
        startingOver = false;

        if (onlyLatest) {
            //Without a usable rise, the dings just heard tell how many kills the message covers
            int kills = (area != Area.DRAGONS_NEST) ? Math.max(1, justHeard) : 1;
            countXp(now, perKill, perKill * kills, heard);
        } else if (stale) {
            countAfterStaleGap(now, perKill, rise, heard);
        } else if (gap > LONG_GAP_MS) {
            countAfterGap(now, perKill, rise, heard, (sinceArrival >= 0) ? sinceArrival : justHeard);
        } else {
            countXp(now, perKill, rise, heard);
        }
        //Mobs killed in the Hideout say nothing about the next Nest rise
        if (area != Area.DRAGONS_NEST) lastNestRiseMillis = now;
    }

    /**
     * Counts a Dragon's Nest rise that built up over a very long gap. Earlier kills are only added
     * if the XP adds up to whole mobs and at least that many dings were heard.
     *
     * @param now     the current time
     * @param perKill the reward of the latest kill
     * @param rise    the XP gained since the previous message
     * @param heard   the kill dings since the previous message
     */
    private void countAfterStaleGap(long now, double perKill, long rise, int heard) {
        if (!allowed()) return;
        countNest(now, perKill, rise, heard, heard - 1);
    }

    /**
     * Counts a rise that built up over a long gap. Other Combat XP, such as a boss reward, may be
     * inside it, so the count is checked against the kill dings.
     *
     * @param now       the current time
     * @param perKill   the reward of the latest kill
     * @param rise      the XP gained since the previous message
     * @param heard     the kill dings since the previous message
     * @param justHeard the kill dings since arriving in the area during the gap, else just before this message
     */
    private void countAfterGap(long now, double perKill, double rise, int heard, int justHeard) {
        if (!allowed()) return;
        if (area == Area.DRAGONS_NEST) {
            countNest(now, perKill, rise, heard, Integer.MAX_VALUE);
            return;
        }
        Reward reward = classify(perKill);
        if (reward != Reward.MAIN && wasEnderman(now)) {
            countBesideEnderman(now);
            return;
        }
        if (reward == Reward.UNKNOWN) {
            //Nothing in this rise can be trusted, but the reward may still help with learning
            learn(now, perKill, 1);
            return;
        }
        int byXp = killsFor(reward, rise, perKill);
        //A ding can be missed, so only a clear excess is cut back
        boolean tooMany = byXp > heard + 1;
        //Dings from the whole gap may include a boss fight, so only the latest ones are used:
        //those since arriving in the Hideout, or else those of the last moment.
        int kills = tooMany ? Math.min(byXp, Math.max(1, justHeard)) : byXp;
        accept(now, reward, perKill, kills);
    }

    /**
     * Turns a rise in Combat XP into kills, ignoring rewards that do not look like a Zealot.
     *
     * @param now     the current time
     * @param perKill the reward of the latest kill
     * @param rise    the XP gained since the previous message
     * @param heard   the kill dings since the previous message
     */
    private void countXp(long now, double perKill, double rise, int heard) {
        if (!allowed()) return;
        if (area == Area.DRAGONS_NEST) {
            countNest(now, perKill, rise, heard, Integer.MAX_VALUE);
            return;
        }

        Reward reward = classify(perKill);
        if (reward != Reward.MAIN && wasEnderman(now)) {
            countBesideEnderman(now);
            return;
        }
        if (reward != Reward.UNKNOWN) {
            double bruisers = (reward == Reward.MAIN) ? withoutEndermen(now, perKill, rise) : rise;
            int kills = killsFor(reward, bruisers, perKill);
            accept(now, reward, perKill, kills);
            return;
        }

        //Earlier Zealot kills may be inside the same rise as a different reward
        double typical = lastMultiplier * mainBaseXp();
        int earlier = 0;
        if (typical > 0) {
            double remainder = Math.max(0, rise - perKill);
            long rounded = Math.round(remainder / typical);
            earlier = (int) Math.min(rounded, MAX_KILLS_PER_GAIN);
            addXpKills(now, earlier);
        }
        int held = (typical > 0) ? 1 : killsIn(rise, perKill);
        learn(now, perKill, held);
    }

    /**
     * Counts a Hideout rise whose latest kill was a plain Enderman, which live between the Hideout and
     * the Nest and give about as much as a Special Zealot. Only the Bruisers seen dying count.
     *
     * @param now the current time
     */
    private void countBesideEnderman(long now) {
        ignoredXp++;
        addXpKills(now, nestKills.bruisersSince(lastNestRiseMillis, now));
    }

    /**
     * Takes the XP of plain Endermen the player was seen killing since the previous rise out of a
     * Bruiser rise, if what is left is then closer to whole Bruisers.
     *
     * @param now     the current time
     * @param perKill the reward of a Bruiser
     * @param rise    the XP gained
     * @return the XP without the Endermen
     */
    private double withoutEndermen(long now, double perKill, double rise) {
        int[] seen = nestKills.killsIn(lastNestRiseMillis, now, now);
        double xp = 0;
        for (ZealotNestSolver.Mob mob : ZealotNestSolver.Mob.values()) {
            boolean plain = mob.isEnderman() && mob != ZealotNestSolver.Mob.ZEALOT;
            if (plain) xp += seen[mob.ordinal()] * mob.baseXp() * perKill / BRUISER_BASE_XP;
        }
        double left = rise - xp;
        boolean closer = Math.abs(Math.IEEEremainder(left, perKill)) < Math.abs(Math.IEEEremainder(rise, perKill));
        return (left > 0 && closer) ? left : rise;
    }

    /**
     * Checks whether counting is on. While it is off, runic mobs still waiting are dropped.
     *
     * @return {@code true} if a rise may be counted
     */
    private boolean allowed() {
        if (!areaAllowed) pendingRunic.clear();
        return areaAllowed;
    }

    /**
     * Splits a Dragon's Nest rise into mobs and counts the Zealots. If the latest reward matches no
     * known mob, nothing in the rise is counted.
     *
     * @param now     the current time
     * @param perKill the reward of the latest kill
     * @param rise    the XP gained since the previous message
     * @param heard   the kill dings since the previous message
     * @param most    the most earlier kills to accept
     */
    private void countNest(long now, double perKill, double rise, int heard, int most) {
        ZealotNestSolver.Player player = nestPlayer();
        ZealotNestSolver.Latest latest = nestSolver.identify(perKill, player);
        if (latest == null) {
            ignoredXp++;
            return;
        }
        //An Enderman's reward can pass for a Zealot's without the pet. The mob seen dying tells.
        boolean zealotGuess = latest.mob() == ZealotNestSolver.Mob.ZEALOT;
        if (zealotGuess && wasEnderman(now)) {
            ZealotNestSolver.Latest other = nestSolver.identify(perKill, player,
                    ZealotNestSolver.Mob.ZEALOT);
            if (other != null) latest = other;
        }
        List<ZealotNestSolver.Mob> kills = new ArrayList<>();
        kills.add(latest.mob());
        if (isSwarm(perKill, rise, heard)) {
            for (int index = 1; index < heard; index++) kills.add(latest.mob());
        } else {
            nestSolver.setHint(killsSeen(now));
            nestSolver.setPrevious(previousLatest, previousPlayer);
            List<ZealotNestSolver.Mob> hidden = nestSolver.explain(rise, latest, player, heard - 1);
            nestSolver.setPrevious(null, null);
            nestSolver.setHint(null);
            if (hidden.size() <= most) kills.addAll(hidden);
        }

        int zealots = 0;
        for (ZealotNestSolver.Mob mob : kills) {
            nestTally.merge(mob, 1, Integer::sum);
            if (mob == ZealotNestSolver.Mob.ZEALOT) zealots++;
        }
        previousLatest = latest;
        previousPlayer = player;
        //The Zealot multiplier is also what the HUD shows and what carries over to the Hideout
        lastMultiplier = zealotMultiplier(latest, player);
        lastXpPerKill = lastMultiplier * ZEALOT_BASE_XP;
        addXpKills(now, zealots);
        lastNestRiseMillis = now;
    }

    /**
     * Returns the mobs the player was seen killing since the previous Nest rise.
     *
     * @param now the current time
     * @return the counts by mob ordinal, or {@code null} if none was seen
     */
    private int[] killsSeen(long now) {
        int[] seen = nestKills.killsIn(lastNestRiseMillis, now, now);
        for (int count : seen) {
            if (count > 0) return seen;
        }
        return null;
    }

    /**
     * Tells whether the latest kill was an Enderman and not a Zealot.
     *
     * @param now the current time
     * @return {@code true} if the player was seen killing Endermen and no Zealot
     */
    private boolean wasEnderman(long now) {
        int[] seen = nestKills.killsIn(Math.max(lastNestRiseMillis, now - ENDERMAN_WINDOW_MS), now, now);
        if (seen[ZealotNestSolver.Mob.ZEALOT.ordinal()] > 0) return false;
        for (ZealotNestSolver.Mob mob : ZealotNestSolver.Mob.values()) {
            if (mob.isEnderman() && seen[mob.ordinal()] > 0) return true;
        }
        return false;
    }

    /**
     * Tells whether a runic mob was one that does not count.
     *
     * @param time when its Runecrafting message came
     * @param now  the current time
     * @return {@code true} if the player was seen killing another mob then and no Zealot
     */
    private boolean wasOtherMob(long time, long now) {
        int[] seen = nestKills.killsIn(time - RUNIC_WINDOW_MS, time + RUNIC_WINDOW_MS, now);
        int others = 0;
        for (int count : seen) others += count;
        return others > 0 && seen[ZealotNestSolver.Mob.ZEALOT.ordinal()] == 0;
    }

    /**
     * Tells whether a rise holds a swarm: many kills at once, such as a pack of Endermites, which the
     * solver cannot split because it only tries a few earlier kills. If the kill dings say there
     * were many and the XP is that many of the latest reward, they were all that mob.
     *
     * @param perKill the reward of the latest kill
     * @param rise    the XP gained since the previous message
     * @param heard   the kill dings since the previous message
     * @return {@code true} if every ding was a mob like the latest
     */
    private static boolean isSwarm(double perKill, double rise, int heard) {
        return heard >= BULK_MIN_DINGS && Math.abs(rise - heard * perKill) <= BULK_TOLERANCE * rise;
    }

    /**
     * Returns the Zealot XP multiplier that goes with an identified kill. It is also what the HUD
     * shows and what carries over to the Hideout.
     *
     * @param latest the identified kill
     * @param player the player values
     * @return the multiplier
     */
    private static double zealotMultiplier(ZealotNestSolver.Latest latest,
                                           ZealotNestSolver.Player player) {
        double bonus = latest.champion() ? player.champion() : 1;
        double wisdom = latest.wisdom() + (latest.pet() ? player.petWisdom() : 0);
        return (1 + wisdom / 100) * bonus * player.event();
    }

    /**
     * Builds the player values for the Nest solver. The wisdom range is generous because combo and
     * small stat gains move it.
     *
     * @return the values
     */
    private ZealotNestSolver.Player nestPlayer() {
        double comboRange = 3 * stats.comboWisdomPerTier;
        boolean fromTab = stats.tabWisdom >= 0;
        //The tab value may or may not include the pet and combo bonuses
        double lowest = fromTab
                ? stats.tabWisdom - stats.petWisdom - comboRange
                : 0;
        double highest = fromTab ? stats.tabWisdom + WISDOM_ABOVE : MOST_UNKNOWN_WISDOM;
        double champion = 1 + xpEnchantPercent() / 100;
        double event = 1 + stats.eventXpPercent / 100;
        return new ZealotNestSolver.Player(lowest, highest, stats.petWisdom,
                stats.comboWisdomPerTier, champion, event, stats.tabWisdom);
    }

    /**
     * Adds recognized kills and remembers the player's multiplier.
     *
     * @param now     the current time
     * @param reward  what the latest reward is
     * @param perKill the reward of the latest kill
     * @param kills   the kills to add
     */
    private void accept(long now, Reward reward, double perKill, int kills) {
        double base = (reward == Reward.SPECIAL) ? ZEALOT_BASE_XP : mainBaseXp();
        lastMultiplier = perKill / base;
        lastXpPerKill = perKill;
        //A Hideout kill comes between, so the last Nest kill no longer tells the old bonus
        previousLatest = null;
        clearCandidate();
        addXpKills(now, kills);
    }

    /**
     * Counts the kills in a rise. In the Hideout a Zealot gives less than a Bruiser, and both can
     * be inside one rise: a Special Zealot charmed by Hunting, for one, hides behind the Hunting
     * message while Bruisers are killed. The rest of the rise, after the latest kill, is split into
     * Bruisers and Zealots by the closest fit to the XP, with Zealots only chosen when they fit
     * clearly better.
     *
     * @param reward  what the latest reward is
     * @param rise    the XP gained
     * @param perKill the reward of the latest kill
     * @return the kill count
     */
    private int killsFor(Reward reward, double rise, double perKill) {
        boolean special = reward == Reward.SPECIAL;
        boolean hideout = area != Area.DRAGONS_NEST;
        if (!special && !hideout) return killsIn(rise, perKill);
        double zealotReward = special ? perKill : perKill / BRUISER_BASE_XP * ZEALOT_BASE_XP;
        double bruiserReward = special ? perKill / ZEALOT_BASE_XP * BRUISER_BASE_XP : perKill;
        double remainder = Math.max(0, rise - perKill);
        int fewest = MAX_KILLS_PER_GAIN - 1;
        double bestScore = Double.MAX_VALUE;
        int bestBruisers = 0;
        int bestZealots = 0;
        for (int bruisers = 0; bruisers <= fewest; bruisers++) {
            for (int zealots = 0; bruisers + zealots <= fewest; zealots++) {
                double sum = bruisers * bruiserReward + zealots * zealotReward;
                double score = Math.abs(remainder - sum) + zealots * ZEALOT_SPLIT_COST;
                if (score >= bestScore) continue;
                bestScore = score;
                bestBruisers = bruisers;
                bestZealots = zealots;
            }
        }
        long others = Math.round(remainder / bruiserReward);
        //A split that is far off is no better than dividing by a Bruiser reward
        double tolerance = SPLIT_TOLERANCE_POINTS + remainder * SPLIT_TOLERANCE_SHARE;
        boolean fits = bestScore - bestZealots * ZEALOT_SPLIT_COST <= tolerance;
        if (!fits) {
            if (others >= MAX_KILLS_PER_GAIN) return 1;
            return 1 + (int) others;
        }
        return 1 + bestBruisers + bestZealots;
    }

    /**
     * Decides what a reward is, using the current area.
     *
     * @param perKill the reward of one kill
     * @return the kind of reward
     */
    private Reward classify(double perKill) {
        double asMain = perKill / mainBaseXp();
        if (fitsPlayer(asMain)) return Reward.MAIN;
        if (area == Area.DRAGONS_NEST) return Reward.UNKNOWN;
        double asSpecial = perKill / ZEALOT_BASE_XP;
        return fitsPlayer(asSpecial) ? Reward.SPECIAL : Reward.UNKNOWN;
    }

    /**
     * Checks a multiplier against the last accepted one, any learned one and the calculated range.
     * Following the last one keeps up with small stat gains during a session.
     *
     * @param value the multiplier a reward would imply
     * @return {@code true} if the player could have this multiplier
     */
    private boolean fitsPlayer(double value) {
        boolean nearLast = lastMultiplier > 0
                && Math.abs(value - lastMultiplier) <= lastMultiplier * DRIFT_SPREAD;
        if (nearLast) return true;
        if (learnedMultiplier > 0) {
            return Math.abs(value - learnedMultiplier) <= learnedMultiplier * LEARNED_SPREAD;
        }
        double lowest = lowestMultiplier() * (1 - FORMULA_SLACK);
        double highest = highestMultiplier() * (1 + FORMULA_SLACK);
        return value >= lowest && value <= highest;
    }

    /**
     * Holds back unfamiliar rewards. Several similar ones in a row mean the player's stats or an
     * event changed, so they are accepted and the held kills are added.
     *
     * @param now     the current time
     * @param perKill the unfamiliar reward
     * @param kills   the kills to hold back
     */
    private void learn(long now, double perKill, int kills) {
        double value = perKill / mainBaseXp();
        boolean similar = candidateSamples > 0
                && Math.abs(value - candidateMultiplier) <= candidateMultiplier * LEARNED_SPREAD;
        if (!similar) {
            clearCandidate();
            candidateMultiplier = value;
        }
        candidateSamples++;
        candidateKills += kills;
        ignoredXp++;
        if (candidateSamples < SAMPLES_TO_LEARN) return;

        learnedMultiplier = candidateMultiplier;
        lastMultiplier = value;
        lastXpPerKill = perKill;
        ignoredXp -= candidateSamples;
        int accepted = candidateKills;
        clearCandidate();
        addXpKills(now, accepted);
    }

    //Drops the rewards held back for learning
    private void clearCandidate() {
        candidateMultiplier = 0;
        candidateSamples = 0;
        candidateKills = 0;
    }

    /**
     * Converts an XP rise to a kill count.
     *
     * @param rise    the XP gained
     * @param perKill the reward of the latest kill
     * @return at least one kill, or one if the rise is too large to be trusted
     */
    private static int killsIn(double rise, double perKill) {
        long rounded = Math.round(rise / perKill);
        if (rounded > MAX_KILLS_PER_GAIN) return 1;
        return (int) Math.max(1, rounded);
    }

    /**
     * Adds to the XP count.
     *
     * @param now   the current time
     * @param kills the kills to add
     */
    private void addXpKills(long now, int kills) {
        if (kills <= 0) return;
        xpKills += kills;
        lastKillMillis = now;
    }

    /**
     * Advances the active timer.
     *
     * @param now the current time
     */
    void tick(long now) {
        noteAreaChange(now);
        settleRunic(now);
        countSilentRunic(now);
        if (!isPaused(now) && lastTickMillis != NEVER) {
            activeMillis += Math.min(now - lastTickMillis, 1_000L);
        }
        lastTickMillis = now;
    }

    /**
     * Notes a mob in its death animation, so a kill ding can be paired with it.
     *
     * @param now       the current time
     * @param id        the entity id
     * @param distance  how far the mob is from the player
     * @param mob       what it was, {@code null} if not a mob of the Nest
     * @param maxHealth its maximum health, {@code 0} if not known
     * @param special   whether it was a Special Zealot
     */
    void onDeath(long now, int id, double distance, ZealotNestSolver.Mob mob, double maxHealth, boolean special) {
        boolean nest = area == Area.DRAGONS_NEST;
        //Seen from the Nest, a Bruiser is someone else's
        if (nest && mob == null) return;
        //Elsewhere the charm message tells of a Special Zealot
        nestKills.onDeath(now, id, distance, mob, maxHealth, special && nest);
    }

    //Records a Special Zealot spawn
    void onSpecial() {
        specials++;
        totalAtSpecial = total();
    }

    //Records a Summoning Eye drop
    void onEye() {
        eyes++;
    }

    //Clears session counts but keeps last seen values
    void reset() {
        xpKills = 0;
        runicKills = 0;
        runicOtherMobs = 0;
        pendingRunic.clear();
        nestKills.reset();
        charmedSpecials = 0;
        lastNestRiseMillis = NEVER;
        dings = 0;
        ignoredXp = 0;
        clearCandidate();
        specials = 0;
        eyes = 0;
        totalAtSpecial = 0;
        totalAtLobbyStart = 0;
        nestTally.clear();
        activeMillis = 0;
        lastKillMillis = NEVER;
        //Kills made before the reset must not be picked up by the next XP rise
        startingOver = true;
        dingsSinceXp = 0;
        recentDings.clear();
    }

    /**
     * Forgets runic mobs still waiting after a world change. The Combat XP total belongs to the
     * profile, so it is kept and kills just before or after the change are not lost.
     */
    void clearBaselines() {
        pendingRunic.clear();
    }

    //Forgets everything about Combat XP, used when the feature is turned off
    void forgetXp() {
        lastXpTotal = -1;
        previousLatest = null;
        previousPlayer = null;
        lastRuneTotal = -1;
        runicAhead = 0;
        lastRuneProgress = "";
        lastRuneMillis = NEVER;
        lastRuneNoticeMillis = NEVER;
        lastProgress = "";
        lastXpMillis = NEVER;
        dingsSinceXp = 0;
        recentDings.clear();
        startingOver = false;
        lastXpPerKill = 0;
        lastMultiplier = 0;
        learnedMultiplier = 0;
        exactTotalSeen = false;
        clearCandidate();
    }

    /**
     * The counts kept between game launches.
     *
     * @param kills          the kill total
     * @param specials       the Special Zealots spawned
     * @param eyes           the Summoning Eyes dropped
     * @param totalAtSpecial the kill total at the last Special Zealot
     * @param activeMillis   the active farming time
     */
    record Saved(int kills, int specials, int eyes, int totalAtSpecial, long activeMillis) {
    }

    /**
     * Returns the counts to keep between game launches.
     *
     * @return the counts
     */
    Saved saved() {
        return new Saved(xpKills, specials, eyes, totalAtSpecial, activeMillis);
    }

    /**
     * Restores counts kept from an earlier game launch. The lobby count starts at zero, and the
     * first Combat XP message afterwards is treated like the first of a session.
     *
     * @param saved the counts
     */
    void restore(Saved saved) {
        xpKills = Math.max(0, saved.kills());
        specials = Math.max(0, saved.specials());
        eyes = Math.max(0, saved.eyes());
        totalAtSpecial = Math.max(0, Math.min(saved.totalAtSpecial(), xpKills));
        activeMillis = Math.max(0, saved.activeMillis());
        totalAtLobbyStart = xpKills;
        startingOver = true;
    }

    /**
     * Returns how many Special Zealots the player killed: in the Nest as told by one dying
     * with a kill ding, elsewhere by the charm message.
     *
     * @return the Special Zealot kills
     */
    int specialKills() {
        return nestKills.specialKills() + charmedSpecials;
    }

    /**
     * Notes a charmed Special Zealot, which is the player's kill. In the Nest its death already tells
     * that, so only charms elsewhere are counted, to count each Special once.
     */
    void onSpecialCharmed() {
        if (area != Area.DRAGONS_NEST) charmedSpecials++;
    }

    /**
     * Adds kills to the count, or takes them away, when a server count shows the tracker missed or
     * added some.
     *
     * @param kills the kills to add, negative to take away
     */
    void correct(int kills) {
        xpKills = Math.max(0, xpKills + kills);
    }

    /**
     * Returns the displayed total: Combat XP kills and runic kills.
     *
     * @return the total
     */
    int total() {
        return xpKills;
    }

    /**
     * Returns the reward of the latest counted kill.
     *
     * @return the XP, or {@code 0} before the first one
     */
    double lastXpPerKill() {
        return lastXpPerKill;
    }

    //Starts counting kills for a newly joined lobby
    void startLobby() {
        totalAtLobbyStart = total();
    }

    /**
     * Returns the kills made since joining the current lobby.
     *
     * @return the count
     */
    int lobbyKills() {
        return Math.max(0, total() - totalAtLobbyStart);
    }

    /**
     * Indicates whether the timer is paused.
     *
     * @param now the current time
     * @return {@code true} after a period with no kills
     */
    boolean isPaused(long now) {
        return now - lastKillMillis > IDLE_PAUSE_MS;
    }

    /**
     * Returns kills per active hour.
     *
     * @return the rate, or {@code 0} early in a session
     */
    int killsPerHour() {
        if (activeMillis < 10_000L) return 0;
        return (int) Math.round(total() * 3_600_000.0 / activeMillis);
    }

    /**
     * Returns active time.
     *
     * @return milliseconds
     */
    long activeMillis() {
        return activeMillis;
    }

    /**
     * Returns kills since the last Special Zealot.
     *
     * @return the streak
     */
    int sinceSpecial() {
        return Math.max(0, total() - totalAtSpecial);
    }

    /**
     * Returns Special Zealots seen.
     *
     * @return the count
     */
    int specials() {
        return specials;
    }

    /**
     * Returns eyes dropped.
     *
     * @return the count
     */
    int eyes() {
        return eyes;
    }

    /**
     * Returns the Summoning Eyes dropped per hour of active farming.
     *
     * @return the rate, {@code 0} until there are 10 seconds of farming
     */
    double eyesPerHour() {
        if (activeMillis < 10_000L) return 0;
        return eyes * 3_600_000.0 / activeMillis;
    }

    /**
     * Returns the Zealot kills per Summoning Eye dropped.
     *
     * @return the kills per eye, or {@code -1} before the first eye
     */
    double zealotsPerEye() {
        if (eyes <= 0) return -1;
        return (double) total() / eyes;
    }

    /**
     * Summarises each source, including calculated and observed values.
     *
     * @return the report lines
     */
    List<String> describe() {
        List<String> lines = new ArrayList<>();
        lines.add("XP kills: " + xpKills + " (unrecognized rewards held: " + ignoredXp + ")");
        lines.add("Total: " + total() + ", kill dings: " + dings);
        lines.add("Runic kills counted: " + runicKills + ", other mobs left out: " + runicOtherMobs);
        lines.add(String.format(Locale.ROOT, "Exact XP total: %s, last XP/kill %.1f, learned multiplier %.3f",
                exactTotalSeen, lastXpPerKill, learnedMultiplier));
        String wisdom = (stats.tabWisdom >= 0)
                ? "tab list (" + stats.tabWisdom + ")"
                : "not shown yet";
        double base = mainBaseXp();
        lines.add("Area: " + area + ", Combat Wisdom from " + wisdom);
        lines.add(String.format(Locale.ROOT, "Calculated XP/kill range: %.1f to %.1f",
                base * lowestMultiplier(), base * highestMultiplier()));
        for (Map.Entry<ZealotNestSolver.Mob, Integer> entry : nestTally.entrySet()) {
            String name = entry.getKey().label();
            lines.add("Nest tally - " + name + ": " + entry.getValue());
        }
        return lines;
    }
}
