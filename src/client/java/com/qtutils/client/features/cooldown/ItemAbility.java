package com.qtutils.client.features.cooldown;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An ability with a cooldown, as an item's lore describes it.
 *
 * @param name     the ability's name, or empty for an item that is used without a named one
 * @param button   the mouse button that uses it
 * @param sneaking whether the player has to sneak
 * @param millis   the cooldown
 */
public record ItemAbility(String name, Button button, boolean sneaking, long millis) {

    //A mouse button
    public enum Button { LEFT, RIGHT }

    private static final String MARKER = "Ability: ";
    //Behind the name stands how it is used, such as RIGHT CLICK or SNEAK RIGHT CLICK
    private static final Pattern CLICK = Pattern.compile("(.+?) +((?:[A-Z]+ )*)(LEFT|RIGHT) CLICK");
    //The line has to start with it: "Shot Cooldown" is how fast a bow shoots
    private static final Pattern COOLDOWN = Pattern.compile("Cooldown: (?:(\\d+)m ?)?(?:(\\d+(?:\\.\\d+)?)s)?");
    private static final long MILLIS_PER_SECOND = 1000;
    private static final long SECONDS_PER_MINUTE = 60;

    /**
     * Reads the abilities a click uses. One that works by itself, such as an armor set's, is left out.
     *
     * @param lore the item's lore without color codes
     * @return the abilities that have a cooldown
     */
    public static List<ItemAbility> read(List<String> lore) {
        List<ItemAbility> found = new ArrayList<>();
        //An item without a named ability, such as one that is thrown, is used with a right click
        ItemAbility current = new ItemAbility("", Button.RIGHT, false, 0);
        for (String raw : lore) {
            String line = raw.trim();
            int marker = line.indexOf(MARKER);
            if (marker >= 0) {
                current = readHeading(line.substring(marker + MARKER.length()));
                continue;
            }
            Matcher cooldown = COOLDOWN.matcher(line);
            if (current == null || !cooldown.matches()) continue;
            long millis = millis(cooldown.group(1), cooldown.group(2));
            if (millis > 0) found.add(new ItemAbility(current.name, current.button, current.sneaking, millis));
            current = null;
        }
        return List.copyOf(found);
    }

    //What tells its cooldown apart from others: two items with the same ability share one
    public String key(String itemId) {
        return name.isEmpty() ? "item " + itemId : name;
    }

    private static ItemAbility readHeading(String text) {
        Matcher click = CLICK.matcher(text);
        if (!click.matches()) return null;
        return new ItemAbility(click.group(1), Button.valueOf(click.group(3)), click.group(2).contains("SNEAK"), 0);
    }

    private static long millis(String minutes, String seconds) {
        long whole = minutes == null ? 0 : Long.parseLong(minutes) * SECONDS_PER_MINUTE * MILLIS_PER_SECOND;
        return whole + (seconds == null ? 0 : Math.round(Double.parseDouble(seconds) * MILLIS_PER_SECOND));
    }
}
