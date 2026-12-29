package com.qtutils.client.features.end.boss;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads a boss's health from the text the game shows, and keeps the most it was seen with so a
 * bar can be filled. Two sources: the name tag above a mob, like {@code End Stone Protector
 * 4.9M/5M❤}, which has the current and the maximum health, and a scoreboard or tab list line,
 * like {@code Dragon HP: 4.2M}. No game code.
 */
public final class BossHealth {

    private static final String NUMBER = "(\\d[\\d.,]*\\s?[KkMmBbTt]?)";
    //Current and maximum health, then the heart
    private static final Pattern TAG = Pattern.compile(NUMBER + "\\s*/\\s*" + NUMBER + "\\s*\u2764");
    //A line that names health: "HP: 4.2M", "Dragon HP: 4.2M / 9M", "Health: 4.2M"
    private static final Pattern LINE = Pattern.compile(
            "(?i)^(?:[a-z' ]+\\s)?(?:hp|health)\\s*:?\\s*" + NUMBER + "(?:\\s*/\\s*" + NUMBER + ")?");

    /**
     * What was read.
     *
     * @param current the health now
     * @param max     the most it can have, or {@code 0} if the text did not say
     */
    public record Reading(double current, double max) {}

    private double current;
    private double max;
    private boolean known;
    private String source = "";

    /**
     * Turns text like {@code 4.9M}, {@code 13,000} or {@code 148.2k} into a number.
     *
     * @param text the text
     * @return the number, or {@code -1} if it is not one
     */
    public static double parseAmount(String text) {
        if (text == null) return -1;
        String clean = text.trim().replace(",", "").replace(" ", "");
        if (clean.isEmpty()) return -1;
        double factor = 1;
        char last = Character.toUpperCase(clean.charAt(clean.length() - 1));
        if (last == 'K') factor = 1e3;
        else if (last == 'M') factor = 1e6;
        else if (last == 'B') factor = 1e9;
        else if (last == 'T') factor = 1e12;
        if (factor != 1) clean = clean.substring(0, clean.length() - 1);
        try {
            return Double.parseDouble(clean) * factor;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Reads a name tag.
     *
     * @param text the tag without formatting
     * @return the health, or {@code null} if the tag has none
     */
    public static Reading fromNameTag(String text) {
        if (text == null) return null;
        Matcher matcher = TAG.matcher(text);
        if (!matcher.find()) return null;
        double current = parseAmount(matcher.group(1));
        double max = parseAmount(matcher.group(2));
        if (current < 0 || max <= 0) return null;
        return new Reading(Math.min(current, max), max);
    }

    /**
     * Reads a dragon's health from the scoreboard and the tab list. A scoreboard line that names
     * health counts; a tab list line counts only if it also names a dragon, since the tab list
     * has other health figures.
     *
     * @param sidebar the scoreboard lines without formatting
     * @param tab     the tab list lines without formatting
     * @return the health, or {@code null} if no line has one
     */
    public static Reading fromLines(List<String> sidebar, List<String> tab) {
        for (String line : sidebar) {
            Reading reading = fromLine(line, false);
            if (reading != null) return reading;
        }
        for (String line : tab) {
            Reading reading = fromLine(line, true);
            if (reading != null) return reading;
        }
        return null;
    }

    private static Reading fromLine(String line, boolean needsDragon) {
        if (line == null) return null;
        String text = line.trim();
        boolean dragon = text.toLowerCase(Locale.ROOT).contains("dragon");
        if (needsDragon && !dragon) return null;
        Matcher matcher = LINE.matcher(text);
        if (matcher.find()) {
            double current = parseAmount(matcher.group(1));
            double max = matcher.group(2) == null ? 0 : parseAmount(matcher.group(2));
            if (current >= 0) return new Reading(current, Math.max(max, 0));
        }
        //The same current/max form a name tag has, but only on a line that names a dragon
        return dragon ? fromNameTag(text) : null;
    }

    /**
     * Shortens a number: 4,900,000 becomes 4.9M, 1,250 becomes 1.3K, 800 stays 800.
     *
     * @param value the number
     * @return the short text
     */
    public static String format(double value) {
        double abs = Math.abs(value);
        if (abs >= 1e9) return trim(value / 1e9) + "B";
        if (abs >= 1e6) return trim(value / 1e6) + "M";
        if (abs >= 1e3) return trim(value / 1e3) + "K";
        return String.valueOf(Math.round(value));
    }

    //One decimal, and none when it is a whole number
    private static String trim(double value) {
        String text = String.format(Locale.ROOT, "%.1f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }

    /**
     * Takes a reading. The maximum is the one the text gave, or the most health seen when it gave none.
     *
     * @param reading the reading
     * @param from    where it came from, for the debug view
     */
    public void feed(Reading reading, String from) {
        if (reading == null) return;
        current = reading.current();
        double stated = reading.max();
        max = stated > 0 ? stated : Math.max(max, current);
        known = true;
        source = from;
    }

    /**
     * Takes the health of the boss's own entity. The game caps the maximum health of any entity,
     * and when the boss comes into view it lowers the health to that cap too, which stays wrong until
     * the server sends the next change. A health of exactly the cap is therefore not believed: the
     * name tag is used instead, else what was known before, else a full bar.
     *
     * @param shown the entity's health
     * @param cap   the maximum health the game made of it
     * @param full  the maximum health the server gave
     * @param tag   the name tag's reading, or {@code null} if it shows none
     */
    public void feedEntity(double shown, double cap, double full, Reading tag) {
        if (full <= cap || shown != cap) feed(new Reading(shown, Math.max(full, shown)), "entity");
        else if (tag != null) feed(tag, "name tag");
        else if (!known) feed(new Reading(full, full), "assumed full");
    }

    /**
     * Takes only a fraction, when no health number is available, such as the fill of a boss bar.
     *
     * @param fraction 0 to 1
     * @param from     where it came from
     */
    public void feedFraction(double fraction, String from) {
        double clamped = Math.max(0, Math.min(1, fraction));
        max = 1;
        current = clamped;
        known = true;
        source = from;
    }

    /**
     * Sets the health to zero, keeping the maximum, when the boss has died. Does nothing if no
     * health was ever read, so a boss that was never seen does not get a bar.
     */
    public void markDead() {
        if (known) current = 0;
    }

    /**
     * Forgets everything, for a new fight.
     */
    public void reset() {
        current = 0;
        max = 0;
        known = false;
        source = "";
    }

    /**
     * Tells whether anything has been read.
     *
     * @return {@code true} once a reading came
     */
    public boolean isKnown() {
        return known;
    }

    /**
     * Returns how full the bar is.
     *
     * @return 0 to 1
     */
    public double fraction() {
        if (!known || max <= 0) return 0;
        return Math.max(0, Math.min(1, current / max));
    }

    //The maximum health, or 1 while only a fraction is known
    public double max() {
        return max;
    }

    /**
     * Returns the text under the bar: {@code 4.2M / 9M (47%)}, or just {@code 47%} when only a
     * fraction is known.
     *
     * @return the text
     */
    public String valueText() {
        int percent = (int) Math.round(fraction() * 100);
        if (max <= 1) return percent + "%";
        return format(current) + " / " + format(max) + " (" + percent + "%)";
    }

    /**
     * Returns where the last reading came from.
     *
     * @return the source, empty before any
     */
    public String source() {
        return source;
    }
}
