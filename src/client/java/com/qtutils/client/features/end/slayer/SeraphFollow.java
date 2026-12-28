package com.qtutils.client.features.end.slayer;

/**
 * Follows the player's own boss from when it is found to a moment after its death, through times it is out of sight. {@link SeraphWatch}
 * feeds it what the game shows. Times are server ticks. No game code.
 */
public final class SeraphFollow {

    //How long a boss stays the current one after it died, and after it went out of sight (client ticks)
    static final int DEAD_TICKS = 60;
    static final int UNSEEN_TICKS = 100;

    //What a tick brought
    public enum Event { NONE, MINUTE_LEFT, KILLED }

    private final BossClock clock = new BossClock();
    private int bossId;
    private int tier;
    private boolean dead;
    private int unseen;

    //The boss's entity id, or 0 without one; it keeps its id when it goes out of sight and comes back
    public int bossId() {
        return bossId;
    }

    //1 to 4, or 0 while it is not known
    public int tier() {
        return tier;
    }

    public boolean isDead() {
        return dead;
    }

    //For how many ticks the boss has been out of sight or dead
    public int unseen() {
        return unseen;
    }

    //How long the boss has been alive in seconds, or -1 if it was not seen from its start
    public double seconds(long now) {
        return clock.seconds(now);
    }

    //Whether to look for a boss: a new one replaces one that is dead or out of sight
    public boolean wantsSearch(boolean bossIsUp, boolean visible) {
        return bossIsUp && (!visible || dead);
    }

    //Takes a boss that was found
    public void found(int id, long now) {
        if (id == bossId) return;
        drop();
        bossId = id;
        clock.follow(id, now);
    }

    /**
     * Takes one tick's look at the boss.
     *
     * @param visible     whether the client has it
     * @param readTier    the tier on its name tag, or 0
     * @param secondsLeft the time on its timer, or -1
     * @param dying       whether it is in its death animation
     * @return what that means, each only once for a boss
     */
    public Event onTick(boolean visible, int readTier, int secondsLeft, boolean dying) {
        if (bossId == 0) return Event.NONE;
        unseen = !visible || dead ? unseen + 1 : 0;
        if (unseen > (dead ? DEAD_TICKS : UNSEEN_TICKS)) drop();
        if (bossId == 0 || dead || !visible) return Event.NONE;
        if (readTier > 0) tier = readTier;
        boolean minuteLeft = clock.update(secondsLeft);
        if (dying) {
            dead = true;
            return Event.KILLED;
        }
        return minuteLeft ? Event.MINUTE_LEFT : Event.NONE;
    }

    //For another lobby, where ids start over
    public void reset() {
        drop();
        clock.reset();
    }

    //The clock keeps going, as the boss may come back
    private void drop() {
        bossId = 0;
        tier = 0;
        dead = false;
        unseen = 0;
    }
}
