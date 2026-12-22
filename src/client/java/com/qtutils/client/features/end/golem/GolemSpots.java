package com.qtutils.client.features.end.golem;

import java.util.EnumMap;
import java.util.Map;

/**
 * Where each of the six spots is, and which one a position belongs to.
 * <p>
 * The six spots are fixed places in The End, with coordinates recorded in game.
 */
public final class GolemSpots {

    //How far across (blocks) a position may be from a spot and still count as it
    public static final double RADIUS = 6.0;
    //How far above or below (blocks), since the body rises out of the ground as the stages go on
    public static final double HEIGHT = 12.0;
    //How far across (blocks) from a spot the golem's head block is looked for
    public static final int HEAD_RADIUS = 4;
    //The lowest and highest height (block y) the head block is at, from the first stage to the last
    public static final int HEAD_MIN_Y = 4;
    public static final int HEAD_MAX_Y = 11;

    private final Map<GolemSpot, double[]> positions = new EnumMap<>(GolemSpot.class);

    /**
     * Creates the table with the six known coordinates.
     *
     * @return the table
     */
    public static GolemSpots withStart() {
        GolemSpots spots = new GolemSpots();
        //Recorded in game at the golem's head block; the y is a few blocks above the ground
        spots.positions.put(GolemSpot.LEFT, new double[] {-648, 6, -219});
        spots.positions.put(GolemSpot.MIDDLE_FRONT, new double[] {-643, 9, -269});
        spots.positions.put(GolemSpot.MIDDLE, new double[] {-688, 9, -272});
        spots.positions.put(GolemSpot.MIDDLE_BACK, new double[] {-726, 8, -284});
        spots.positions.put(GolemSpot.RIGHT_FRONT, new double[] {-638, 8, -328});
        spots.positions.put(GolemSpot.RIGHT_BACK, new double[] {-678, 7, -332});
        return spots;
    }

    /**
     * Sets where a spot is.
     *
     * @param spot the spot
     * @param x    the x position
     * @param y    the y position
     * @param z    the z position
     */
    public void put(GolemSpot spot, double x, double y, double z) {
        positions.put(spot, new double[] {x, y, z});
    }

    /**
     * Returns where a spot is.
     *
     * @param spot the spot
     * @return x, y, z, or {@code null} if nothing is known about it
     */
    public double[] position(GolemSpot spot) {
        double[] at = positions.get(spot);
        return at == null ? null : at.clone();
    }

    /**
     * Returns the blocks to look through for the golem's head at a spot.
     *
     * @param spot the spot
     * @return min x, max x, min y, max y, min z, max z (all included), or {@code null} if the spot
     *         has no position
     */
    public int[] searchBox(GolemSpot spot) {
        double[] at = position(spot);
        if (at == null) return null;
        int x = (int) Math.floor(at[0]);
        int z = (int) Math.floor(at[2]);
        return new int[] {x - HEAD_RADIUS, x + HEAD_RADIUS, HEAD_MIN_Y, HEAD_MAX_Y, z - HEAD_RADIUS, z + HEAD_RADIUS};
    }

    /**
     * Finds the spot a position belongs to: the nearest one within reach.
     *
     * @param x the x position
     * @param y the y position
     * @param z the z position
     * @return the spot, or {@code null} if none is close enough
     */
    public GolemSpot classify(double x, double y, double z) {
        return nearest(x, y, z, RADIUS);
    }

    /**
     * Finds the nearest spot within a wider reach, for the risen golem, which walks away from
     * where it rose.
     *
     * @param x        the x position
     * @param y        the y position
     * @param z        the z position
     * @param maxReach how far across (blocks) a spot may be
     * @return the spot, or {@code null} if none is close enough
     */
    public GolemSpot nearest(double x, double y, double z, double maxReach) {
        GolemSpot best = null;
        double bestDistance = Double.MAX_VALUE;
        for (GolemSpot spot : GolemSpot.values()) {
            double[] at = position(spot);
            if (at == null) continue;
            if (Math.abs(y - at[1]) > HEIGHT) continue;
            double dx = x - at[0];
            double dz = z - at[2];
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance <= maxReach && distance < bestDistance) {
                bestDistance = distance;
                best = spot;
            }
        }
        return best;
    }
}
