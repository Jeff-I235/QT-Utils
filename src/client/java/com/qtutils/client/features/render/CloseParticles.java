package com.qtutils.client.features.render;

/**
 * Tells which particles are too close to the player to be drawn. No game code.
 */
public final class CloseParticles {

    //How far from the player's body particles are hidden, in blocks
    private static final double DISTANCE = 0.5;

    private CloseParticles() {
    }

    /**
     * Tells whether a place is within half a block of the player's body, which is a box.
     *
     * @param x      how far the place is from the middle of the player's feet, along x
     * @param y      how far above their feet
     * @param z      how far along z
     * @param width  how wide the player is
     * @param height how tall, less while sneaking
     */
    public static boolean isClose(double x, double y, double z, double width, double height) {
        double besideX = Math.max(0, Math.abs(x) - width / 2);
        double besideZ = Math.max(0, Math.abs(z) - width / 2);
        double aboveOrBelow = Math.max(0, Math.max(-y, y - height));
        return besideX * besideX + besideZ * besideZ + aboveOrBelow * aboveOrBelow <= DISTANCE * DISTANCE;
    }
}
