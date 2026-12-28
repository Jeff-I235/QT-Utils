package com.qtutils.client.features.end.slayer;

/**
 * Watches whether the player's own boss is still being hurt. Other bosses are only hidden while it
 * is: if the wrong boss was taken for the player's own, the real one would be hidden and could kill
 * them. When the damage stops for too long they show, until the boss is hurt again. Times are server
 * ticks. No game code.
 */
public final class DamageWatch {

    //How long the boss may go without damage (5 seconds)
    public static final int LIMIT_TICKS = 100;

    private int bossId;
    private long lastDamage;
    private double lastHealth;
    private int lastHits;
    private boolean trusted;
    //The server tick since when the player's boss is up but not found, or -1
    private long missingSince = -1;
    //Whether the player's boss went undamaged or unfound for too long, until it is hurt or gone
    private boolean gaveUp;

    /**
     * Takes one tick's look at the boss. Another boss starts over; the same one, seen again, does not.
     *
     * @param boss   the boss's entity id
     * @param now    the server tick
     * @param health its share of health left, 0 to 1
     * @param hits   the shield hits left, or -1 without a shield
     * @param beams  whether the laser's beams are out, when nothing can hurt it, so the time stands still
     */
    public void update(int boss, long now, double health, int hits, boolean beams) {
        if (boss != bossId) {
            bossId = boss;
            trusted = true;
            lastDamage = now;
        } else if (health < lastHealth || (hits >= 0 && hits < lastHits)) {
            trusted = true;
            lastDamage = now;
        } else if (beams && trusted) {
            lastDamage = now;
        }
        lastHealth = health;
        lastHits = hits;
        if (now - lastDamage >= LIMIT_TICKS) trusted = false;
    }

    /**
     * Notes whether the player has a boss, after {@link #update} if it is followed. One that is not found in time counts
     * as not damaged, since then nothing tells it from the others.
     *
     * @param up       whether the game says the player's boss is up
     * @param followed whether it was found
     * @param now      the server tick
     */
    public void expect(boolean up, boolean followed, long now) {
        if (!up) {
            missingSince = -1;
            gaveUp = false;
            return;
        }
        if (followed) {
            missingSince = -1;
            gaveUp = !trusted;
            return;
        }
        if (missingSince < 0) missingSince = now;
        if (now - missingSince >= LIMIT_TICKS) gaveUp = true;
    }

    /**
     * Tells whether other bosses may be hidden.
     *
     * @param followed whether the player's own boss was found and is alive
     * @return {@code false} from 5 seconds without damage until that boss is hurt again or gone
     */
    public boolean mayHide(boolean followed) {
        return !gaveUp && (!followed || trusted);
    }

    //Forgets the boss, for another lobby, where ids start over
    public void reset() {
        bossId = 0;
        trusted = false;
        missingSince = -1;
        gaveUp = false;
    }
}
