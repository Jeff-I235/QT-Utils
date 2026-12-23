package com.qtutils.client.features.end.golem;

/**
 * Tells when the golem fight's clutter is hidden, such as explosion sounds and damage numbers: from
 * stage 5 through the spawn and the fight, and for a moment after the golem dies. No game code.
 */
final class GolemFightWindow {

    //Client ticks it goes on after the golem died (2 seconds)
    static final int LINGER_TICKS = 40;

    private GolemFightWindow() {}

    /**
     * Tells whether the fight window is open now.
     *
     * @param stage       the golem's stage, or {@code null} if unknown
     * @param spawned     whether the golem has risen and is alive
     * @param dead        whether it was killed in this lobby
     * @param fighting    whether the fight clock is running
     * @param tick        the current client tick
     * @param lingerUntil the tick it runs until after a death, or 0
     * @return {@code true} if it is
     */
    static boolean active(GolemStage stage, boolean spawned, boolean dead, boolean fighting, int tick, int lingerUntil) {
        if (tick < lingerUntil) return true;
        if (dead) return false;
        return stage == GolemStage.SUMMONED || spawned || fighting;
    }
}
