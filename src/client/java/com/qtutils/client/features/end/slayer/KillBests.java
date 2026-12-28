package com.qtutils.client.features.end.slayer;

import java.util.Locale;
import java.util.Properties;

/**
 * The player's fastest Voidgloom Seraph kill of each tier. Times are kept in tenths of a second, as they are shown, so
 * a time that looks the same does not beat the best. No game code.
 */
public final class KillBests {

    private static final int TIERS = 4;
    private static final String KEY = "best_tier_";

    //In tenths of a second by tier, 0 for none
    private final int[] bests = new int[TIERS + 1];

    /**
     * What a kill did to the best.
     *
     * @param beaten whether it beat an earlier best; the first kill of a tier only sets it
     * @param before the best before it in seconds, or -1 if there was none
     */
    public record Outcome(boolean beaten, double before) {}

    /**
     * Counts a kill.
     *
     * @param tier    the boss's tier, 1 to 4; another one changes nothing
     * @param seconds how long it took
     * @return what it did
     */
    public Outcome record(int tier, double seconds) {
        int tenths = (int) Math.round(seconds * 10);
        if (tier < 1 || tier > TIERS || tenths <= 0) return new Outcome(false, -1);
        double before = best(tier);
        if (before < 0 || tenths < bests[tier]) bests[tier] = tenths;
        return new Outcome(before > 0 && tenths < Math.round(before * 10), before);
    }

    //The best time of a tier in seconds, or -1 if there is none
    public double best(int tier) {
        return tier < 1 || tier > TIERS || bests[tier] == 0 ? -1 : bests[tier] / 10.0;
    }

    //A time as it is shown, like 25.8s
    public static String text(double seconds) {
        return String.format(Locale.ROOT, "%.1fs", Math.round(seconds * 10) / 10.0);
    }

    public void load(Properties properties) {
        for (int tier = 1; tier <= TIERS; tier++) {
            try {
                bests[tier] = Math.max(0, Integer.parseInt(properties.getProperty(KEY + tier, "0").trim()));
            } catch (NumberFormatException exception) {
                bests[tier] = 0;
            }
        }
    }

    public void save(Properties properties) {
        for (int tier = 1; tier <= TIERS; tier++) {
            if (bests[tier] > 0) properties.setProperty(KEY + tier, Integer.toString(bests[tier]));
        }
    }
}
