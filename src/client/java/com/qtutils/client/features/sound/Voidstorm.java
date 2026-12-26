package com.qtutils.client.features.sound;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * When a Voidstorm is going on in The End. The tab list says {@code Voidstorm: for 4m 25s} during one and
 * {@code Voidstorm: in 28m} before it. A tab list without the weather leaves the clock: the weather starts at
 * 35 minutes past every hour and lasts 20 minutes, and every third one is a Voidstorm, at 2:35, 5:35, 8:35 and
 * so on in UTC. No game code.
 */
public final class Voidstorm {

    //The island it is on, as the tab list names it
    public static final String AREA = "The End";

    //The weather going on, or the next one
    private static final Pattern WEATHER = Pattern.compile("(Voidstorm|Wispfall): (for|in) \\d.*");

    private static final long MINUTE = 60_000;
    private static final long PERIOD = 180 * MINUTE;
    private static final long START = 155 * MINUTE;
    private static final long LENGTH = 20 * MINUTE;
    //The player's clock can be a little off
    private static final long SLACK = 15_000;

    private Voidstorm() {}

    /**
     * Tells whether one is going on.
     *
     * @param now  the time in milliseconds since 1970
     * @param area the area the tab list names, or {@code null} if it names none
     * @param tab  the tab list's rows
     * @return {@code false} on another island; with neither weather nor area to go by, only the time counts
     */
    public static boolean isActive(long now, String area, List<String> tab) {
        if (area != null && !area.equals(AREA)) return false;
        for (String row : tab) {
            Matcher weather = WEATHER.matcher(row.trim());
            if (weather.matches()) return weather.group(1).equals("Voidstorm") && weather.group(2).equals("for");
        }
        long since = Math.floorMod(now - START + SLACK, PERIOD);
        return since < LENGTH + 2 * SLACK;
    }
}
