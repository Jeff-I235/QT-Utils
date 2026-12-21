package com.qtutils.client.features.end.golem;

/**
 * When the beacon over the golem shows: all through stage 4, and from stage 5 on only while the
 * player is farther than 10 blocks from it, so it is not in the way during the fight. No game code.
 */
public final class GolemWaypoint {

    //Within this many blocks of the golem at stage 5 the beacon is hidden
    public static final double NEAR = 10.0;

    private GolemWaypoint() {
    }

    /**
     * Tells whether the beacon shows.
     *
     * @param stage    the stage from the tab list, or {@code null}
     * @param spawned  whether the golem has risen
     * @param dead     whether it was killed and the lobby has not moved on yet
     * @param distance the player's distance from the golem in blocks
     * @return {@code true} if it shows
     */
    public static boolean visible(GolemStage stage, boolean spawned, boolean dead, double distance) {
        if (dead) return false;
        if (spawned || stage == GolemStage.SUMMONED) return distance > NEAR;
        return stage == GolemStage.AWAKENING;
    }
}
