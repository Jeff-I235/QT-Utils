package com.qtutils.client.features.end.slayer;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

/**
 * The Voidgloom Seraph totals over every session, for each tier: kills, how long they took, and how many of each drop came in
 * how many kills. No game code.
 */
public final class SeraphTally {

    public static final int TIERS = 4;
    private static final int DROPS = SeraphDrop.values().length;
    private static final String LAST_TIER = "last_tier";

    //By tier, 1 to 4
    private final long[] kills = new long[TIERS + 1];
    //Kills seen from the start, and the tenths of a second they took together
    private final long[] timed = new long[TIERS + 1];
    private final long[] tenths = new long[TIERS + 1];
    private final long[][] counts = new long[TIERS + 1][DROPS];
    private final long[][] dropKills = new long[TIERS + 1][DROPS];
    //What the last kill dropped so far, as a big stack comes as several items
    private final Set<SeraphDrop> ofThisKill = EnumSet.noneOf(SeraphDrop.class);
    private int lastTier;
    //Whether the last boss counted, and its drops with it
    private boolean counting;

    /**
     * Counts a kill. The drops added after it are its drops.
     *
     * @param tier    the boss's tier; another than 1 to 4 counts nothing, nor do its drops
     * @param seconds how long it took, or 0 or less if that is not known
     */
    public void recordKill(int tier, double seconds) {
        ofThisKill.clear();
        counting = tier >= 1 && tier <= TIERS;
        if (!counting) return;
        lastTier = tier;
        kills[tier]++;
        if (seconds <= 0) return;
        timed[tier]++;
        tenths[tier] += Math.round(seconds * 10);
    }

    //Adds an item the last boss dropped
    public void add(SeraphDrop drop, int count) {
        if (!counting || count <= 0) return;
        counts[lastTier][drop.ordinal()] += count;
        if (ofThisKill.add(drop)) dropKills[lastTier][drop.ordinal()]++;
    }

    //The tier killed last, or 0 before the first kill
    public int lastTier() {
        return lastTier;
    }

    public long kills(int tier) {
        return kills[tier];
    }

    //The average kill time of a tier in seconds, or -1 if none was timed
    public double averageSeconds(int tier) {
        return timed[tier] == 0 ? -1 : tenths[tier] / 10.0 / timed[tier];
    }

    public long count(int tier, SeraphDrop drop) {
        return counts[tier][drop.ordinal()];
    }

    //The share of a tier's kills that gave a drop, in percent
    public double dropRate(int tier, SeraphDrop drop) {
        return kills[tier] == 0 ? 0 : 100.0 * dropKills[tier][drop.ordinal()] / kills[tier];
    }

    public void reset() {
        lastTier = 0;
        counting = false;
        ofThisKill.clear();
        for (int tier = 0; tier <= TIERS; tier++) {
            kills[tier] = 0;
            timed[tier] = 0;
            tenths[tier] = 0;
            Arrays.fill(counts[tier], 0);
            Arrays.fill(dropKills[tier], 0);
        }
    }

    public void save(Properties properties) {
        properties.setProperty(LAST_TIER, Integer.toString(lastTier));
        for (int tier = 1; tier <= TIERS; tier++) {
            if (kills[tier] == 0) continue;
            put(properties, tier, "kills", kills[tier]);
            put(properties, tier, "timed_kills", timed[tier]);
            put(properties, tier, "tenths", tenths[tier]);
            for (SeraphDrop drop : SeraphDrop.values()) {
                if (counts[tier][drop.ordinal()] == 0) continue;
                put(properties, tier, "loot_" + key(drop), counts[tier][drop.ordinal()]);
                put(properties, tier, "drops_" + key(drop), dropKills[tier][drop.ordinal()]);
            }
        }
    }

    //Anything missing or unreadable stays at 0
    public void load(Properties properties) {
        reset();
        for (int tier = 1; tier <= TIERS; tier++) {
            kills[tier] = get(properties, tier, "kills");
            timed[tier] = get(properties, tier, "timed_kills");
            tenths[tier] = get(properties, tier, "tenths");
            for (SeraphDrop drop : SeraphDrop.values()) {
                counts[tier][drop.ordinal()] = get(properties, tier, "loot_" + key(drop));
                dropKills[tier][drop.ordinal()] = get(properties, tier, "drops_" + key(drop));
            }
        }
        lastTier = (int) Math.min(TIERS, number(properties.getProperty(LAST_TIER)));
    }

    private static String key(SeraphDrop drop) {
        return drop.name().toLowerCase(Locale.ROOT);
    }

    private static void put(Properties properties, int tier, String name, long value) {
        properties.setProperty("tier_" + tier + "_" + name, Long.toString(value));
    }

    private static long get(Properties properties, int tier, String name) {
        return number(properties.getProperty("tier_" + tier + "_" + name));
    }

    private static long number(String text) {
        try {
            return text == null ? 0 : Math.max(0, Long.parseLong(text.trim()));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }
}
