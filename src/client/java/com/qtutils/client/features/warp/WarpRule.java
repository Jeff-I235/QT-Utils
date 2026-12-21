package com.qtutils.client.features.warp;

/**
 * A rule about warps that a feature can add to the Warp Cooldown without the warp code knowing
 * the feature: it may hold a warp back before it is sent, and it may watch a warp that was queued
 * and say when it should be dropped. A feature implements this and registers itself with
 * {@link WarpRules}. No game code.
 */
public interface WarpRule {

    /**
     * Watches one queued warp from the moment it was queued.
     */
    @FunctionalInterface
    interface QueuedWatch {

        /**
         * Tells whether the queued warp should be dropped now.
         *
         * @return what happened, in words that fit "Queued warp cancelled: ...", or {@code null} to keep it
         */
        String cancelReason();
    }

    /**
     * Tells whether a warp must be held back before it is sent. The rule may tell the player why.
     *
     * @param command the warp, with or without its slash
     * @return {@code true} to drop it instead of sending it
     */
    default boolean holdsBack(String command) {
        return false;
    }

    /**
     * Starts watching a warp that was just queued. The watch keeps what it needs from this moment,
     * such as the state of the boss, to tell later whether something changed.
     *
     * @return the watch, or {@code null} if this rule never drops a queued warp
     */
    default QueuedWatch watchQueued() {
        return null;
    }
}
