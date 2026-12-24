package com.qtutils.client.features.end.boss;

/**
 * Tells whether a boss dropped something rare on two kills in a row. Only the player's own kills
 * count, since a boss they did not hit gives them no loot. No game code.
 */
public final class RareStreak {

    private boolean lastKill;
    private boolean thisKill;

    //Call when a boss the player damaged dies, before its loot is found
    public void onKill() {
        lastKill = thisKill;
        thisKill = false;
    }

    /**
     * Counts a rare drop from the last kill.
     *
     * @return {@code true} if the kill before it had one too
     */
    public boolean onRareDrop() {
        thisKill = true;
        return lastKill;
    }
}
