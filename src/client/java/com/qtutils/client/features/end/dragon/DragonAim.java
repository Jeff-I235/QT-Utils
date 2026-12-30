package com.qtutils.client.features.end.dragon;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Works out where to shoot an arrow so that it meets the dragon. It follows the dragon's own speed and turning over
 * the last ticks, so fast and slow dragons need nothing special, and flies the arrow as the game does. No game code.
 */
public final class DragonAim {

    //How long the dragon must have been up before anything is shown (2 seconds)
    public static final int MIN_AGE_TICKS = 40;
    //How far the dragon on the screen is behind the server, besides the ping: its moves come every 3 ticks and are drawn over the next 3
    public static final double DRAWN_LATE_TICKS = 3.0;
    //A full shot's speed in blocks per tick, as recorded with a Terminator
    public static final double ARROW_SPEED = 3.0;

    private static final double ARROW_DRAG = 0.99;
    private static final double ARROW_GRAVITY = 0.05;
    //Longer flights are too far off to say anything about
    private static final int MAX_FLIGHT_TICKS = 60;
    //How many ticks the speed and the turning are taken over, in two halves
    private static final int HALF = 3;
    //How much of the turning and of the climbing is left after each tick ahead, as the dragon straightens out
    private static final double TURN_KEPT = 0.9;
    private static final double CLIMB_KEPT = 0.97;
    //Further than any dragon flies in a tick, so it was moved
    private static final double JUMP = 10.0;

    /**
     * A point in the world.
     */
    public record Point(double x, double y, double z) {

        double distance(Point other) {
            return Math.sqrt((x - other.x) * (x - other.x) + (y - other.y) * (y - other.y) + (z - other.z) * (z - other.z));
        }
    }

    /**
     * Where to shoot.
     *
     * @param aim    the point to put the crosshair on, above where the arrow meets the dragon
     * @param meet   where the arrow meets the dragon
     * @param flight how many ticks the arrow flies
     */
    public record Shot(Point aim, Point meet, double flight) {}

    //Newest last
    private final Deque<Point> path = new ArrayDeque<>();
    private int age;

    /**
     * Takes in where the dragon is. Call once a tick while it is alive.
     *
     * @param at the point to hit
     */
    public void track(Point at) {
        Point last = path.peekLast();
        if (last != null && last.distance(at) > JUMP) path.clear();
        path.addLast(at);
        if (path.size() > 2 * HALF + 1) path.removeFirst();
        age++;
    }

    /**
     * Forgets the dragon.
     */
    public void reset() {
        path.clear();
        age = 0;
    }

    /**
     * Tells whether the dragon has been up for long enough.
     *
     * @return {@code true} if a shot can be worked out
     */
    public boolean isReady() {
        return age > MIN_AGE_TICKS && path.size() == 2 * HALF + 1;
    }

    /**
     * Tells where the dragon will be. Its turning and climbing are carried on, less and less.
     *
     * @param ticks how many ticks from now
     * @return the point
     */
    public Point after(double ticks) {
        Point[] points = path.toArray(new Point[0]);
        Point old = points[0];
        Point middle = points[HALF];
        Point now = points[2 * HALF];
        double vx = (now.x() - middle.x()) / HALF;
        double vz = (now.z() - middle.z()) / HALF;
        double speed = Math.hypot(vx, vz);
        double before = Math.atan2(middle.z() - old.z(), middle.x() - old.x());
        double heading = Math.atan2(vz, vx);
        boolean moved = speed > 0.05 && Math.hypot(middle.x() - old.x(), middle.z() - old.z()) > 0.05 * HALF;
        double turn = moved ? Math.IEEEremainder(heading - before, 2 * Math.PI) / HALF : 0;
        //The heading is that of the middle of the newer half
        heading += turn * HALF / 2;
        double climb = (now.y() - middle.y()) / HALF;
        double x = now.x();
        double y = now.y();
        double z = now.z();
        for (double left = ticks; left > 0; left--) {
            double step = Math.min(1, left);
            turn *= TURN_KEPT;
            climb *= CLIMB_KEPT;
            heading += turn * step;
            x += Math.cos(heading) * speed * step;
            z += Math.sin(heading) * speed * step;
            y += climb * step;
        }
        return new Point(x, y, z);
    }

    /**
     * Works out the shot that meets the dragon.
     *
     * @param from  where the arrow starts
     * @param delay how many ticks later than on the screen the arrow leaves, see {@link #delay}
     * @return the shot, or {@code null} if no arrow gets there in time
     */
    public Shot shot(Point from, double delay) {
        double early = 0;
        for (int late = 1; late <= MAX_FLIGHT_TICKS; late++) {
            if (gap(from, delay, late) > 0) {
                early = late;
                continue;
            }
            double end = late;
            for (int i = 0; i < 12; i++) {
                double half = (early + end) / 2;
                if (gap(from, delay, half) > 0) early = half;
                else end = half;
            }
            Point meet = after(delay + end);
            return new Shot(new Point(meet.x(), meet.y() + drop(end), meet.z()), meet, end);
        }
        return null;
    }

    /**
     * Returns how far the dragon on the screen is behind the one an arrow shot now flies at.
     *
     * @param pingMillis the time to the server and back
     * @return the delay in ticks
     */
    public static double delay(double pingMillis) {
        return DRAWN_LATE_TICKS + pingMillis / 50.0;
    }

    //How many blocks an arrow is short of the dragon after some ticks
    private double gap(Point from, double delay, double flight) {
        Point there = after(delay + flight);
        return from.distance(new Point(there.x(), there.y() + drop(flight), there.z())) - ARROW_SPEED * reach(flight);
    }

    //How far an arrow that starts at 1 block per tick flies: each tick it moves, then slows down
    static double reach(double ticks) {
        return (1 - Math.pow(ARROW_DRAG, ticks)) / (1 - ARROW_DRAG);
    }

    //How far an arrow has dropped by then
    static double drop(double ticks) {
        return ARROW_GRAVITY / (1 - ARROW_DRAG) * (ticks - reach(ticks));
    }
}
