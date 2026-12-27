package com.qtutils.client.features.end.slayer;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Follows the shield and the laser of one Voidgloom Seraph from what it does, never from an
 * expected order: with enough damage a laser starts right before a shield and runs on under it.
 * Times are server ticks. No game code.
 */
public final class VoidgloomFight {

    /**
     * What the laser is doing.
     */
    public enum Laser {
        NONE,
        //The boss sits, but has no beams yet and can still be hurt
        WINDUP,
        //The beams are out: neither damage nor shield hits count
        BEAMS
    }

    //From the boss first sitting down to the beams (1.9 seconds)
    public static final int WINDUP_TICKS = 38;
    //From the boss first sitting down to the end of the laser (8.3 seconds)
    public static final int LASER_TICKS = 166;
    //A shield makes the boss stand up for up to 1.3 seconds; any longer and the laser is over
    private static final int STANDING_TICKS = 40;
    //How far back the hit speed looks, and how much it needs before it says anything
    private static final int SPEED_TICKS = 20;
    private static final int MIN_SPEED_TICKS = 10;
    //Shields start at two thirds and one third of the health in every tier
    private static final List<Double> SHIELDS = List.of(2 / 3.0, 1 / 3.0);
    //Lasers start halfway between the shields, in tier 4 only
    private static final List<Double> LASERS = List.of(5 / 6.0, 1 / 2.0, 1 / 6.0);
    private static final int LASER_TIER = 4;
    //A little over the last laser's sixth, for rounding
    private static final double LAST_LASER = 1 / 6.0 + 0.005;

    //The maximum health of each tier
    private static final List<Double> HEALTHS = List.of(300_000.0, 12_000_000.0, 50_000_000.0, 210_000_000.0);

    //The guardians that make the beams sit on their boss, seen from above (blocks)
    private static final double BEAM_REACH = 1.5;
    //A beam this close to the player's own boss could be its own
    private static final double OWN_BEAM_REACH = 3;

    //How many hits were left at a tick
    private record Hits(long tick, int left) {}

    private final Deque<Hits> recent = new ArrayDeque<>();
    private long tick;
    private double fraction = 1;
    private int hits = -1;
    private long laserStart = -1;
    private long lastSat;

    //The shares of health at which a shield goes up
    public static List<Double> shieldMarks() {
        return SHIELDS;
    }

    //The shares of health at which a laser starts, for a tier
    public static List<Double> laserMarks(int tier) {
        return tier == LASER_TIER ? LASERS : List.of();
    }

    //Whether an enderman with this maximum health is a Voidgloom Seraph. While Derpy is mayor it is doubled
    public static boolean isBossHealth(double max) {
        return HEALTHS.contains(max) || HEALTHS.contains(max / 2);
    }

    /**
     * Tells whether a beam belongs to another player's boss. When in doubt it does not.
     *
     * @param toOther how far it is from the nearest other boss, seen from above
     * @param toOwn   how far it is from the player's own boss, seen from above
     * @return {@code true} if it is another boss's
     */
    public static boolean isOthersBeam(double toOther, double toOwn) {
        return toOther <= BEAM_REACH && toOwn > OWN_BEAM_REACH;
    }

    /**
     * Takes one tick's look at the boss.
     *
     * @param now      the server tick
     * @param health   its share of health left, 0 to 1
     * @param hitsLeft the shield hits left, or -1 without a shield
     * @param sitting  whether it is sitting on something, which it only does for the laser
     */
    public void update(long now, double health, int hitsLeft, boolean sitting) {
        tick = now;
        fraction = health;
        hits = hitsLeft;
        if (sitting) {
            if (laserStart < 0) laserStart = now;
            lastSat = now;
        } else if (laserStart >= 0 && (now - laserStart >= LASER_TICKS || now - lastSat > STANDING_TICKS)) {
            laserStart = -1;
        }
        //Hits do not count under the beams, so the speed starts over after them
        if (hits < 0 || laser() == Laser.BEAMS) {
            recent.clear();
            return;
        }
        recent.addLast(new Hits(now, hits));
        while (now - recent.getFirst().tick() > SPEED_TICKS) recent.removeFirst();
    }

    //Whether the shield is up
    public boolean isShielded() {
        return hits >= 0;
    }

    //The shield hits left, or -1 without a shield
    public int hitsLeft() {
        return hits;
    }

    //Shield hits a second over the last second, or 0 while that is not known
    public double hitsPerSecond() {
        if (recent.isEmpty()) return 0;
        Hits first = recent.getFirst();
        long ticks = tick - first.tick();
        return ticks < MIN_SPEED_TICKS ? 0 : Math.max(0, (first.left() - hits) * 20.0 / ticks);
    }

    //The seconds until the shield breaks at this speed, or -1 while that is not known
    public double secondsToBreak() {
        double speed = hitsPerSecond();
        return speed <= 0 ? -1 : hits / speed;
    }

    //What the laser is doing
    public Laser laser() {
        if (laserStart < 0) return Laser.NONE;
        return tick - laserStart < WINDUP_TICKS ? Laser.WINDUP : Laser.BEAMS;
    }

    //The ticks until the beams start or, once they are out, until they end
    public long laserTicksLeft() {
        return switch (laser()) {
            case NONE -> 0;
            case WINDUP -> laserStart + WINDUP_TICKS - tick;
            case BEAMS -> Math.max(0, laserStart + LASER_TICKS - tick);
        };
    }

    //The ticks until the whole laser is over, counted from when the boss sits down
    public long laserEndTicks() {
        return laserStart < 0 ? 0 : Math.max(0, laserStart + LASER_TICKS - tick);
    }

    //Whether this is the last laser and the boss can still be killed before its beams start
    public boolean isLastChance() {
        return laser() == Laser.WINDUP && !isShielded() && fraction > 0 && fraction <= LAST_LASER;
    }
}
