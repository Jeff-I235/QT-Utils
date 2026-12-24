package com.qtutils.client.features.render;

/**
 * Checks what counts as a step up and how the camera glides after one.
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
        check("a full block", kind(true, true, 1.0) == StepSmoother.Kind.FULL);
        check("a block and a trapdoor", kind(true, true, 1.1875) == StepSmoother.Kind.FULL);
        check("a slab or a stair", kind(true, true, 0.5) == StepSmoother.Kind.HALF);
        check("the highest normal step", kind(true, true, 0.6000000238418579) == StepSmoother.Kind.HALF);
        check("a carpet", kind(true, true, 0.0625) == StepSmoother.Kind.NONE);
        check("a trapdoor", kind(true, true, 0.1875) == StepSmoother.Kind.NONE);
        check("level", kind(true, true, 0) == StepSmoother.Kind.NONE);
        check("down a slab or a block", kind(true, true, -0.5) == StepSmoother.Kind.NONE && kind(true, true, -1.0) == StepSmoother.Kind.NONE);
        check("a jump", kind(true, false, 0.42) == StepSmoother.Kind.NONE);
        check("a jump with a boost", kind(true, false, 1.02) == StepSmoother.Kind.NONE);
        check("a jump against a block", kind(true, false, 1.0) == StepSmoother.Kind.NONE);
        check("landing on a slab or a block", kind(false, true, 0.5) == StepSmoother.Kind.NONE && kind(false, true, 1.0) == StepSmoother.Kind.NONE);
    }

    private static StepSmoother.Kind kind(boolean groundBefore, boolean groundAfter, double rise) {
        return StepSmoother.kindOf(groundBefore, groundAfter, rise);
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
                for (double rise : new double[]{0.5, 1.0}) {
                    StepSmoother smoother = new StepSmoother();
                    boolean inRange = true;
                    for (int tick = 0; tick < 60; tick++) {
                        if (tick % gap == 0) smoother.add(rise, tick);
                        for (float partial = 0; partial < 1; partial += 0.1f) {
                            double below = smoother.below(tick, partial, duration);
                            inRange &= below >= 0 && below <= 1.0;
                        }
                    }
                    check("a step every " + gap + " ticks over " + duration + ", " + rise + " high", inRange);
                }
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
