package com.qtutils.client.server;

import java.util.HashMap;
import java.util.Map;
import java.util.function.DoubleSupplier;

/**
 * Which version of each price list the server has, as it says over the live connection. Only for the game thread. No game code.
 */
public final class PriceNews {

    //Everyone hears of a new version at once, so they don't all download it in the same moment
    private static final long SPREAD_MS = 2_000;

    /**
     * A version of a list.
     *
     * @param number what to ask for it with; newer ones are higher
     * @param from   when it may be downloaded
     */
    public record Version(long number, long from) {}

    private final DoubleSupplier random;
    private final Map<String, Version> versions = new HashMap<>();

    /**
     * Knows no version yet.
     *
     * @param random numbers from 0 to 1
     */
    public PriceNews(DoubleSupplier random) {
        this.random = random;
    }

    //The server has this version of a list. It names both lists each time, also the one that did not change
    public void heard(String list, long number, long now) {
        Version known = versions.get(list);
        if (known != null && known.number() == number) return;
        versions.put(list, new Version(number, now + (long) (random.getAsDouble() * SPREAD_MS)));
    }

    //Without a live connection nobody tells of new versions
    public void forget() {
        versions.clear();
    }

    //The latest version of a list, or null if the server does not tell about it now
    public Version of(String list) {
        return versions.get(list);
    }
}
