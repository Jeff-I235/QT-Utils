package com.qtutils.client.features.skyblock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Compares the tracker's count with Hypixel's Special Zealot pity widget on the tab list
 * ({@code Special Zealots: 99/400}). The widget counts Zealots towards a guaranteed Special Zealot
 * and does not update live, but every value it shows is the server's own count, so the change
 * between two values says how many Zealots really died in between, apart from Special Zealots,
 * which it does not count. No game code.
 *
 * <p>A single value is a few seconds behind, so it can disagree with the tracker by a kill or two
 * while kills are coming in. Real mistakes show as a lasting step instead: the median gap over the
 * last 12 values moves away from where it started, and stays there for 8 values in a row (about
 * half a minute). That step is the correction.
 *
 * <p>A Special Zealot resets the widget, and the kills between its last value before the reset and
 * its first after are never shown. Rather than start over, the comparison assumes the tracker was
 * right over that one gap and carries on, then looks at the next 8 values: if they sit a kill or
 * two away from before the reset, the bridge was wrong and the difference is taken out. Values
 * right after a pause in the widget, such as while a menu was open, can run several kills off for
 * a while, so the 6 values after a pause of over 6 seconds are not compared.
 */
final class PityCheck {

    //Values in the moving median, about 36 seconds at one value every 3 seconds
    private static final int WINDOW = 12;
    //Values in a row the median must stay off before correcting
    private static final int STREAK = 8;
    private static final Pattern PITY = Pattern.compile("^Special Zealots:\\s*([\\d,]+)\\s*/\\s*([\\d,]+)");

    private int lastPity = -1;
    private int basePity = -1;
    private int baseTracker;
    private int drift;
    private int readings;
    private int trackerAtLast;
    private boolean resetExpected;
    private final List<Integer> recent = new ArrayList<>();
    private double reference = Double.NaN;
    private int streak;
    private int pendingCorrection;
    private boolean correcting = true;
    private int specialsTotal;
    private int anchorLeft;
    private long lastTime = Long.MIN_VALUE;
    private int settleLeft;
    //A gap this long between values, such as with a menu open, can leave the next few values behind
    private static final long PAUSE_MS = 6000L;
    //Values after such a pause that are not compared
    private static final int SETTLE_VALUES = 6;
    private final List<Integer> anchor = new ArrayList<>();
    //Values looked at after a reset to settle the bridged gap; -1 starts the comparison over instead
    private static int bridgeCheck = 8;

    /**
     * Reads a tab line, if it is the pity line.
     *
     * @param text the tab line without formatting
     * @return the pity count, or {@code -1} if the line is not the pity line
     */
    static int parse(String text) {
        Matcher matcher = PITY.matcher(text.trim());
        if (!matcher.lookingAt()) return -1;
        return Integer.parseInt(matcher.group(1).replace(",", ""));
    }

    /**
     * Takes a pity value shown on the tab list. A smaller value than before, or any value after a
     * Special spawned, means the pity may have reset: once the comparison is settled it carries on
     * across the reset, otherwise it starts again from there.
     * The widget does not count Special Zealot kills; see {@link #onSpecialKilled}.
     *
     * @param pity    the pity count shown
     * @param tracker the tracker's Zealot count now
     * @return {@code true} if the value was new
     */
    boolean onPity(int pity, int tracker) {
        return onPity(pity, tracker, Long.MIN_VALUE);
    }

    /**
     * Takes a pity value with the time it was read; values right after a pause in the widget are
     * not trusted for a while.
     *
     * @param pity    the pity count shown
     * @param tracker the tracker's Zealot count now
     * @param now     the time the value was read
     * @return {@code true} if the value was new
     */
    boolean onPity(int pity, int tracker, long now) {
        if (pity == lastPity) return false;
        if (now != Long.MIN_VALUE && lastTime != Long.MIN_VALUE && now - lastTime > PAUSE_MS) {
            settleLeft = SETTLE_VALUES;
        }
        lastTime = now;
        int counted = tracker - specialsTotal;
        boolean reset = basePity >= 0 && (pity < lastPity || resetExpected);
        if (reset && bridgeCheck >= 0 && !Double.isNaN(reference)) {
            //Keep comparing through the reset: assume the tracker was right over the one unseen gap
            resetExpected = false;
            basePity = pity;
            baseTracker = counted - drift;
            anchorLeft = bridgeCheck;
            anchor.clear();
        } else if (basePity < 0 || reset) {
            resetExpected = false;
            basePity = pity;
            baseTracker = counted;
            drift = 0;
            readings = 0;
            recent.clear();
            reference = Double.NaN;
            streak = 0;
        } else {
            drift = (counted - baseTracker) - (pity - basePity);
            readings++;
            if (settleLeft > 0) {
                settleLeft--;
            } else if (anchorLeft > 0) {
                anchor.add(drift);
                if (--anchorLeft == 0 && !recent.isEmpty()) {
                    //A short look after the reset absorbs a kill or two the bridge got wrong
                    int shift = (int) Math.round(median(anchor) - median(recent));
                    baseTracker += shift;
                    drift -= shift;
                }
            } else if (correcting) {
                checkStep();
            }
        }
        lastPity = pity;
        trackerAtLast = tracker;
        return true;
    }

    /**
     * Looks for a lasting step in the gap. The first full window sets where the gap sits, which
     * includes the kill or two the widget was ahead when the comparison started.
     */
    private void checkStep() {
        recent.add(drift);
        if (recent.size() > WINDOW) recent.remove(0);
        if (recent.size() < WINDOW) return;
        double median = median(recent);
        if (Double.isNaN(reference)) {
            reference = median;
            return;
        }
        double off = median - reference;
        streak = (Math.abs(off) >= 1) ? streak + 1 : 0;
        if (streak < STREAK) return;
        int correction = (int) -Math.round(off);
        pendingCorrection += correction;
        //The tracker's count will include the correction, so the gaps seen so far move with it
        recent.replaceAll(gap -> gap + correction);
        drift += correction;
        streak = 0;
    }

    /**
     * Returns the median of some gaps.
     *
     * @param gaps the gaps
     * @return the median, halfway between the middle two for an even count
     */
    private static double median(List<Integer> gaps) {
        List<Integer> sorted = new ArrayList<>(gaps);
        Collections.sort(sorted);
        int middle = sorted.size() / 2;
        if (sorted.size() % 2 == 1) return sorted.get(middle);
        return (sorted.get(middle - 1) + sorted.get(middle)) / 2.0;
    }

    /**
     * Returns the kills to add to the tracker's count, negative to take away, and clears them. Each
     * is a lasting difference from the widget.
     *
     * @return the correction, usually 0
     */
    int takeCorrection() {
        int correction = pendingCorrection;
        pendingCorrection = 0;
        return correction;
    }

    /**
     * Turns the corrections on or off. While off, the gap is still shown.
     *
     * @param on {@code true} to look for corrections
     */
    void setCorrecting(boolean on) {
        if (on == correcting) return;
        correcting = on;
        recent.clear();
        reference = Double.NaN;
        streak = 0;
        pendingCorrection = 0;
    }

    /**
     * Sets how many values after a reset settle the bridged gap, for replays that compare settings.
     *
     * @param values the values, or -1 to start the comparison over at every reset
     */
    static void setBridgeCheck(int values) {
        bridgeCheck = values;
    }

    /**
     * Returns how many values after a reset settle the bridged gap.
     *
     * @return the values, or -1 if the comparison starts over at every reset
     */
    static int bridgeCheck() {
        return bridgeCheck;
    }

    /**
     * Notes Special Zealot kills. The widget leaves them out while the tracker counts them, as the
     * Bestiary does, so they are taken out of the comparison. A kill before the comparison restarts
     * is already in its starting count.
     *
     * @param kills the Special Zealots killed since the last call
     */
    void onSpecialKilled(int kills) {
        trackerAtLast += kills;
        specialsTotal += kills;
    }

    /**
     * Notes a Special Zealot spawn. If it was the player's own, the widget reset, possibly between
     * two refreshes where the drop cannot be seen, so the next value starts a new comparison.
     */
    void onSpecialSpawned() {
        resetExpected = true;
    }

    /**
     * Returns how far the tracker has run ahead of the widget since the widget's last reset:
     * positive means extra kills, negative missed ones. A widget value lags the server, so a kill
     * or two made just before the value changed can show as a temporary +1 or +2.
     *
     * @return the drift in kills
     */
    int drift() {
        return drift;
    }

    /**
     * Tells whether the widget has changed at least once since the comparison started.
     *
     * @return {@code true} once there is a drift to show
     */
    boolean hasDrift() {
        return readings > 0;
    }

    /**
     * Returns the last pity value shown.
     *
     * @return the pity count, or {@code -1} before any
     */
    int lastPity() {
        return lastPity;
    }

    /**
     * Returns the Zealots killed since the last Special Zealot: the widget's last value plus the
     * kills counted since, as the widget lags a few seconds. The spawn message also shows for other
     * players' Specials, which do not reset the widget, so this is more exact than counting from it.
     *
     * @param tracker  the tracker's Zealot count now
     * @param fallback the count to use while no widget value has been seen
     * @return the Zealots since the last Special
     */
    int sinceSpecial(int tracker, int fallback) {
        if (lastPity < 0) return fallback;
        return lastPity + Math.max(0, tracker - trackerAtLast);
    }

    /** Forgets everything, for a new session. */
    void reset() {
        lastPity = -1;
        basePity = -1;
        resetExpected = false;
        recent.clear();
        reference = Double.NaN;
        streak = 0;
        pendingCorrection = 0;
        drift = 0;
        readings = 0;
    }
}
