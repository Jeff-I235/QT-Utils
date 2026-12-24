package com.qtutils.client.features.render;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Works out how far below its real place to draw the camera after the player was stepped up a
 * block, so that it glides up instead. Times are in ticks, whole ones plus the part of a tick
 * already drawn.
 */
public final class StepSmoother {

    //Slabs and stairs are stepped up without any help and stay as they are
    private static final double HIGHEST_NORMAL_STEP = 0.6;
    private static final double ROUNDING = 1.0E-4;
    //Keeps the camera well above the ground when steps follow each other faster than they are smoothed
    private static final double MOST_BELOW = 1.0;

    private record Step(double rise, int tick) {}

    private final Deque<Step> steps = new ArrayDeque<>();

    /**
     * Tells whether a move was a step up a block. A jump never is, because it ends its first tick
     * in the air.
     *
     * @param groundBefore whether the player stood on the ground before the move
     * @param groundAfter  whether they do after it
     * @param rise         how far up they went
     * @return {@code true} for a step only a raised step height allows
     */
    public static boolean isAutostep(boolean groundBefore, boolean groundAfter, double rise) {
        return groundBefore && groundAfter && rise > HIGHEST_NORMAL_STEP + ROUNDING;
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
