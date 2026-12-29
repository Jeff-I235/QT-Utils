package com.qtutils.client.features.price;

import com.qtutils.client.server.PriceNews;

/**
 * When to download a price list. While the server tells of new versions: once something needs a newer one, and now and
 * then regardless, so that the prices are never very old when they are first shown. Otherwise once a minute. Times are in
 * milliseconds on any one clock. No game code.
 */
final class PriceTimer {

    private static final long REFRESH_MS = 60_000;
    //Well before the prices count as old
    private static final long UNUSED_MS = 300_000;

    private boolean downloading;
    //The version there is, or 0 without one
    private long version;
    private long downloadedAt = Long.MIN_VALUE / 2;
    private long notBefore = Long.MIN_VALUE;

    /**
     * Tells whether to download now.
     *
     * @param latest the server's latest version, or null if it does not tell
     * @param needed whether prices are or may soon be on screen
     * @param now    the time
     * @return {@code true} to download
     */
    synchronized boolean isDue(PriceNews.Version latest, boolean needed, long now) {
        if (downloading || now < notBefore) return false;
        if (latest == null) return now - downloadedAt >= REFRESH_MS;
        return latest.number() > version && now >= latest.from() && (needed || now - downloadedAt >= UNUSED_MS);
    }

    synchronized void started() {
        downloading = true;
    }

    //The list is here. The number is of the version asked for or received, whichever is higher
    synchronized void finished(long number, long now) {
        version = Math.max(version, number);
        downloadedAt = now;
        downloading = false;
    }

    synchronized void failed(long now, long wait) {
        notBefore = now + wait;
        downloading = false;
    }
}
