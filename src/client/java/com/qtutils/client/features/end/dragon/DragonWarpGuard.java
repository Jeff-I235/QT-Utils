package com.qtutils.client.features.end.dragon;

/**
 * The dragon's two rules for a queued warp: drop it if the dragon started to spawn while it waited,
 * and drop it if a Summoning Eye was placed while it waited or more than 5 eyes are in. A warp
 * queued when the dragon was already spawning or up was meant and stays. No game code.
 */
public final class DragonWarpGuard {

    /**
     * Eyes that may be in the altar without a queued warp being dropped for it. Many players put in
     * four and wait for others, so only more than this many drop a warp.
     */
    public static final int SAFE_EYES = 5;

    /**
     * What the lobby's dragon looked like at one moment.
     *
     * @param active whether a dragon is spawning (all 8 eyes in) or alive
     * @param eyes   how many Summoning Eyes are in the altar, 0 to 8
     */
    public record State(boolean active, int eyes) {}

    private DragonWarpGuard() {
    }

    /**
     * Tells whether a queued warp should be dropped because the dragon started to spawn or spawned.
     *
     * @param whenQueued the state when the warp was queued
     * @param now        the state now
     * @return {@code true} to drop it
     */
    public static boolean spawnCancels(State whenQueued, State now) {
        return now.active() && !whenQueued.active();
    }

    /**
     * Tells whether a queued warp should be dropped because an eye was placed while it waited, or
     * because more than {@link #SAFE_EYES} eyes are in.
     *
     * @param whenQueued the state when the warp was queued
     * @param now        the state now
     * @return {@code true} to drop it
     */
    public static boolean eyeCancels(State whenQueued, State now) {
        return eyePlaced(whenQueued, now) || !whenQueued.active() && now.eyes() >= SAFE_EYES;
    }

    /**
     * Tells whether an eye went in after the warp was queued.
     *
     * @param whenQueued the state when the warp was queued
     * @param now        the state now
     * @return {@code true} if one did
     */
    public static boolean eyePlaced(State whenQueued, State now) {
        return now.eyes() > whenQueued.eyes();
    }
}
