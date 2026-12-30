package com.qtutils.client.features.end.dragon;

import com.qtutils.client.features.end.dragon.DragonAim.Point;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Compares where the aim marker expected the dragon with where it then was, to tell how good the marker is. No game code.
 */
public final class AimCheck {

    //Dragon Tracer V turns an arrow that comes this close
    private static final double NEAR = 10.0;
    //From the middle of the body to its side
    private static final double ON_BODY = 2.5;

    private record Expected(long tick, Point at) {}

    private final List<Expected> waiting = new ArrayList<>();
    private long now;
    private int count;
    private int near;
    private int onBody;
    private double total;

    /**
     * Notes where the dragon should be drawn after some ticks.
     *
     * @param at    the point
     * @param ticks how many ticks from now
     */
    public void expect(Point at, double ticks) {
        waiting.add(new Expected(now + Math.round(ticks), at));
    }

    /**
     * Takes in where the dragon is drawn now. Call once a tick, before {@link #expect}.
     *
     * @param dragon the same point of it
     */
    public void tick(Point dragon) {
        now++;
        for (Iterator<Expected> it = waiting.iterator(); it.hasNext(); ) {
            Expected expected = it.next();
            if (expected.tick() > now) continue;
            it.remove();
            if (expected.tick() < now) continue;
            double off = expected.at().distance(dragon);
            count++;
            total += off;
            if (off <= NEAR) near++;
            if (off <= ON_BODY) onBody++;
        }
    }

    //Drops what was expected of a dragon that is gone
    public void stopWaiting() {
        waiting.clear();
    }

    /**
     * Tells how far off the marker was, and starts over.
     *
     * @return the text, or {@code null} if nothing was compared
     */
    public String takeReport() {
        String text = count == 0 ? null : String.format(Locale.ROOT, "Aim marker: %.1f blocks off on average, %d%% on the body, %d%% within 10 blocks",
                total / count, 100 * onBody / count, 100 * near / count);
        waiting.clear();
        count = 0;
        near = 0;
        onBody = 0;
        total = 0;
        return text;
    }
}
