package com.qtutils.client.features.render;

//Checks for which particles are too close to be drawn
public final class CloseParticlesTest {

    private static final double WIDTH = 0.6;
    private static final double HEIGHT = 1.8;
    private static final double SNEAKING = 1.5;

    private static int passed;
    private static int failed;

    public static void main(String[] args) {
        check("in the face", CloseParticles.isClose(0, 1.62, 0.3, WIDTH, HEIGHT));
        check("inside the body", CloseParticles.isClose(0, 0.9, 0, WIDTH, HEIGHT));
        for (int side : new int[]{-1, 1}) {
            check("just within half a block along x", CloseParticles.isClose(side * 0.79, 1, 0, WIDTH, HEIGHT));
            check("just beyond along x", !CloseParticles.isClose(side * 0.81, 1, 0, WIDTH, HEIGHT));
            check("just within along z", CloseParticles.isClose(0, 1, side * 0.79, WIDTH, HEIGHT));
            check("just beyond along z", !CloseParticles.isClose(0, 1, side * 0.81, WIDTH, HEIGHT));
        }
        check("just above the head", CloseParticles.isClose(0, 2.29, 0, WIDTH, HEIGHT));
        check("too far above", !CloseParticles.isClose(0, 2.31, 0, WIDTH, HEIGHT));
        check("the same place while sneaking", !CloseParticles.isClose(0, 2.29, 0, WIDTH, SNEAKING));
        check("just below the feet", CloseParticles.isClose(0, -0.49, 0, WIDTH, HEIGHT));
        check("too far below", !CloseParticles.isClose(0, -0.51, 0, WIDTH, HEIGHT));
        check("off a corner, measured straight", !CloseParticles.isClose(0.75, 1, 0.75, WIDTH, HEIGHT));
        check("nearer that corner", CloseParticles.isClose(0.6, 1, 0.6, WIDTH, HEIGHT));
        System.out.println((passed + failed) + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else {
            failed++;
            System.out.println("FAILED: " + name);
        }
    }
}
