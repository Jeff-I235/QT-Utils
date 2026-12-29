package com.qtutils.client.features.lists;

import java.util.List;

/**
 * One line of the Waypoints list: a block on an island. Plain data that the lists menu edits and {@link ListStore} saves. No game code.
 */
public final class Waypoint {

    public static final int MAX_NAME = 32;
    //As far as a Minecraft world goes
    private static final int FARTHEST = 30_000_000;
    private static final int RGB = 0xFFFFFF;

    public boolean on = true;
    public String name = "";
    //The island as the tab list's Area line names it
    public String island = "";
    public int x;
    public int y;
    public int z;
    public int color = RGB;
    public boolean showName = true;
    public boolean beam = true;

    //Puts a value that was missing or damaged in the saved file back to its default
    void repair() {
        name = clean(name);
        if (island == null) island = "";
        x = limit(x);
        y = limit(y);
        z = limit(z);
        color &= RGB;
    }

    //A coordinate kept inside the world
    public static int limit(long coordinate) {
        return (int) Math.max(-FARTHEST, Math.min(FARTHEST, coordinate));
    }

    //A name without spaces around it and not too long
    public static String clean(String name) {
        String text = name == null ? "" : name.trim();
        return text.length() > MAX_NAME ? text.substring(0, MAX_NAME).trim() : text;
    }

    /**
     * Returns the name of a waypoint that was not given one: "waypoint" and its number.
     *
     * @param waypoints the list it goes in
     * @return a name none of them has
     */
    public static String nextName(List<Waypoint> waypoints) {
        int number = waypoints.size() + 1;
        while (isTaken(waypoints, "waypoint " + number)) number++;
        return "waypoint " + number;
    }

    private static boolean isTaken(List<Waypoint> waypoints, String name) {
        for (Waypoint waypoint : waypoints) {
            if (waypoint.name.equalsIgnoreCase(name)) return true;
        }
        return false;
    }
}
