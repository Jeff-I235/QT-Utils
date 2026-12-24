package com.qtutils.client.features.render;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Works out how far below its real place to draw the camera after the player stepped up a
 * block or a slab, so that it glides up instead. Times are in ticks, whole ones plus the part of a tick
 * already drawn.
 */
public final class StepSmoother {

    //Everyone steps up this high; more takes a raised step height, such as the Autostep Talisman's
    private static final double HIGHEST_NORMAL_STEP = 0.6;
    //Slabs and stairs are 0.5. Lower things, such as carpets and thin snow, are hardly felt
    private static final double LOWEST_HALF_STEP = 0.4;
    private static final double ROUNDING = 1.0E-4;
    //Keeps the camera well above the ground when steps follow each other faster than they are smoothed
    private static final double MOST_BELOW = 1.0;

    //What a move was
    public enum Kind {
        //Not a step, or too small to matter
        NONE,
        //Up a slab or a stair
        HALF,
        //Up a block, which only a raised step height allows
        FULL
    }

    private record Step(double rise, int tick) {}

    private final Deque<Step> steps = new ArrayDeque<>();

    /**
     * Tells whether a move was a step up. A jump never is, because it ends its first tick in the
     * air, and neither is going down.
     *
     * @param groundBefore whether the player stood on the ground before the move
     * @param groundAfter  whether they do after it
     * @param rise         how far up they went
     * @return the kind of step
     */
    public static Kind kindOf(boolean groundBefore, boolean groundAfter, double rise) {
        if (!groundBefore || !groundAfter || rise < LOWEST_HALF_STEP) return Kind.NONE;
        return rise > HIGHEST_NORMAL_STEP + ROUNDING ? Kind.FULL : Kind.HALF;
    }

    //Starts smoothing a step made in this tick
    public void add(double rise, int tick) {
        steps.addLast(new Step(rise, tick));
    }

    public void clear() {
        steps.clear();
    }

    public boolean isActive() {
        return !steps.isEmpty();
    }

    /**
     * Returns how far to lower the camera now. Minecraft itself moves it up over the first tick, so
     * this is the difference between that and the slower glide.
     *
     * @param tick     the current tick
     * @param partial  how much of the tick has passed, 0 to 1
     * @param duration how many ticks the glide up one step takes, at least 2
     * @return the distance in blocks, never negative
     */
    public double below(int tick, float partial, double duration) {
        steps.removeIf(step -> tick - step.tick() >= duration || tick < step.tick());
        double below = 0;
        for (Step step : steps) {
            double age = tick - step.tick() + partial;
            below += step.rise() * (Math.min(1, age) - ease(Math.min(1, age / duration)));
        }
        return Math.clamp(below, 0, MOST_BELOW);
    }

    //Slow at both ends
    private static double ease(double progress) {
        return progress * progress * (3 - 2 * progress);
    }
}
