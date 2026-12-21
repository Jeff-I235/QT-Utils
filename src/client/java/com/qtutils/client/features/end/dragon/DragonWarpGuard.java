package com.qtutils.client.features.end.dragon;

/**
 * The dragon's two rules for a queued warp: drop it if the dragon spawned while it waited, and
 * drop it if a Summoning Eye was placed while it waited. A warp queued when the dragon was already
 * up, or the eyes already going, was meant and stays. No game code.
 */
public final class DragonWarpGuard {

    /**
     * What the lobby's dragon looked like at one moment.
     *
     * @param alive whether a dragon has spawned and not died
     * @param eyes  how many Summoning Eyes are in the altar, 0 to 8
     */
    public record State(boolean alive, int eyes) {}

    private DragonWarpGuard() {
    }

    /**
     * Tells whether a queued warp should be dropped because the dragon spawned.
     *
     * @param whenQueued the state when the warp was queued
     * @param now        the state now
     * @return {@code true} to drop it
     */
    public static boolean spawnCancels(State whenQueued, State now) {
        return now.alive() && !whenQueued.alive();
    }

    /**
     * Tells whether a queued warp should be dropped because an eye was placed.
     *
     * @param whenQueued the state when the warp was queued
     * @param now        the state now
     * @return {@code true} to drop it
     */
    public static boolean eyeCancels(State whenQueued, State now) {
        return now.eyes() > whenQueued.eyes();
    }
}
