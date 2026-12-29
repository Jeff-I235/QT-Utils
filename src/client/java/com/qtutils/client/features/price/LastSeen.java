package com.qtutils.client.features.price;

import java.util.Locale;

/**
 * The last lowest BIN of an item that nobody is selling right now, for a single unit.
 *
 * @param price  the last lowest BIN
 * @param seenAt when it was last listed, on the caller's own millisecond clock
 * @param usual  what it usually sells for, without a lowest BIN
 */
public record LastSeen(long price, long seenAt, Price usual) {

    private static final long THOUSAND = 1_000;
    private static final long MILLION = 1_000_000;
    private static final long BILLION = 1_000_000_000;
    private static final long MS_PER_MINUTE = 60_000;
    private static final int MINUTES_PER_HOUR = 60;
    private static final int MINUTES_PER_DAY = 1_440;

    //Such as "Last seen 4.50m, 3h 12m ago", for a stack of this many
    public String text(int count, long now) {
        return "Last seen " + shortCoins(price * count) + ", " + age(now - seenAt) + " ago";
    }

    //Cut off after two decimals, not rounded: 1,239,999 is 1.23m
    static String shortCoins(long amount) {
        if (amount >= BILLION) return cut(amount, BILLION) + "b";
        if (amount >= MILLION) return cut(amount, MILLION) + "m";
        if (amount >= THOUSAND) return cut(amount, THOUSAND) + "k";
        return String.valueOf(amount);
    }

    private static String cut(long amount, long unit) {
        return String.format(Locale.ROOT, "%d.%02d", amount / unit, amount % unit * 100 / unit);
    }

    //Starts at the largest unit there is: 56m, 2h 24m, 3d 0h 5m
    static String age(long ms) {
        long minutes = Math.max(0, ms) / MS_PER_MINUTE;
        String text = minutes % MINUTES_PER_HOUR + "m";
        if (minutes >= MINUTES_PER_HOUR) text = minutes % MINUTES_PER_DAY / MINUTES_PER_HOUR + "h " + text;
        if (minutes >= MINUTES_PER_DAY) text = minutes / MINUTES_PER_DAY + "d " + text;
        return text;
    }
}
