package com.qtutils.client.features.price;

import java.util.Map;

/**
 * One download of the price list. Never changes, so any thread can read it.
 *
 * @param <T>    what is known about each item
 * @param prices the price of each item, by its {@link PriceKey}
 * @param gone   the last price of the items that are not for sale now
 * @param asOf   when Hypixel published the auctions, on the caller's own millisecond clock
 */
public record PriceTable<T>(Map<String, T> prices, Map<String, LastSeen> gone, long asOf) {

    //Older than this and the player is told
    private static final long OLD_MS = 600_000;
    private static final long MS_PER_MINUTE = 60_000;

    //The price of an item, or null if none is listed
    public T get(String key) {
        return prices.get(key);
    }

    //The last price of an item, or null if it is listed now or was not seen in a long time
    public LastSeen lastSeen(String key) {
        return gone.get(key);
    }

    //How many minutes old the prices are if that is worth a warning, otherwise 0
    public long minutesOld(long now) {
        long age = now - asOf;
        return age < OLD_MS ? 0 : age / MS_PER_MINUTE;
    }
}
