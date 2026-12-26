package com.qtutils.client.features.end.slayer;

/**
 * Watches whether the player's own boss is still being hurt. Other bosses are only hidden while it
 * is: if the wrong boss was taken for the player's own, the real one would be hidden and could kill
 * them. Once the damage stops for too long, the boss is not trusted again. Times are server ticks.
 * No game code.
 */
public final class DamageWatch {

    //How long the boss may go without damage (5 seconds)
    public static final int LIMIT_TICKS = 100;

    private int bossId;
    private long lastDamage;
    private double lastHealth;
    private int lastHits;
    private boolean trusted;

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
        } else if (beams || health < lastHealth || (hits >= 0 && hits < lastHits)) {
            lastDamage = now;
        }
        lastHealth = health;
        lastHits = hits;
        if (now - lastDamage >= LIMIT_TICKS) trusted = false;
    }

    //Whether the damage never stopped for too long, so this must be the player's boss
    public boolean isTrusted() {
        return trusted;
    }

    //Forgets the boss, for another lobby, where ids start over
    public void reset() {
        bossId = 0;
        trusted = false;
    }
}
