package com.qtutils.client.features.render;

/**
 * Checks what counts as an autostep and how the camera glides after one.
 */
public final class StepSmootherTest {

    private static final double DURATION = 3;
    private static final double EXACT = 1.0E-9;

    private static int passed;
    private static int failed;

    private StepSmootherTest() {
    }

    public static void main(String[] args) {
        detection();
        oneStep();
        hills();
        System.out.println((passed + failed) + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void detection() {
        check("a full block", StepSmoother.isAutostep(true, true, 1.0));
        check("a block and a trapdoor", StepSmoother.isAutostep(true, true, 1.1875));
        check("a slab is normal", !StepSmoother.isAutostep(true, true, 0.5));
        check("the highest normal step", !StepSmoother.isAutostep(true, true, 0.6000000238418579));
        check("walking down or level", !StepSmoother.isAutostep(true, true, -1.0) && !StepSmoother.isAutostep(true, true, 0));
        check("a jump", !StepSmoother.isAutostep(true, false, 0.42));
        check("a jump with a boost", !StepSmoother.isAutostep(true, false, 1.02));
        check("a jump against a block", !StepSmoother.isAutostep(true, false, 1.0));
        check("landing on a block", !StepSmoother.isAutostep(false, true, 1.0));
    }

    private static void oneStep() {
        StepSmoother smoother = new StepSmoother();
        check("nothing to do", !smoother.isActive() && smoother.below(0, 0.5f, DURATION) == 0);
        smoother.add(1.0, 100);
        check("starts where the game does", smoother.below(100, 0, DURATION) == 0);
        double last = -1;
        boolean rises = true;
        boolean gentle = true;
        for (int i = 0; i <= 300; i++) {
            int tick = 100 + i / 100;
            float partial = i % 100 / 100f;
            //The game's own camera is up after one tick
            double height = Math.min(1, i / 100.0) - smoother.below(tick, partial, DURATION);
            rises &= height >= last - EXACT;
            gentle &= last < 0 || height - last < 0.0051;
            last = height;
        }
        check("only goes up", rises);
        check("no jolt", gentle);
        check("ends at the real height", Math.abs(last - 1) < EXACT && !smoother.isActive());
        smoother.add(1.0, 100);
        smoother.clear();
        check("cleared", smoother.below(101, 0, DURATION) == 0);
        smoother.add(1.0, 100);
        check("another world's ticks", smoother.below(5, 0, DURATION) == 0 && !smoother.isActive());
    }

    private static void hills() {
        for (int gap = 1; gap <= 6; gap++) {
            for (double duration : new double[]{2, 3, 5, 8}) {
                StepSmoother smoother = new StepSmoother();
                boolean inRange = true;
                for (int tick = 0; tick < 60; tick++) {
                    if (tick % gap == 0) smoother.add(1.0, tick);
                    for (float partial = 0; partial < 1; partial += 0.1f) {
                        double below = smoother.below(tick, partial, duration);
                        inRange &= below >= 0 && below <= 1.0;
                    }
                }
                check("a step every " + gap + " ticks over " + duration, inRange);
            }
        }
    }

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else {
            failed++;
            System.out.println("FAILED: " + name);
        }
    }
}
