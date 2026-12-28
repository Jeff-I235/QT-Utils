package com.qtutils.client.features.lists;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Reads what was typed after {@code /qt wp add}: {@code [x y z] [name] [name=on|off] [beam=on|off]}, each of which can be
 * left out. The two switches can be anywhere, and the name can have spaces. No game code.
 *
 * @param place    the coordinates, or {@code null} if left out
 * @param name     the name, or an empty text if left out
 * @param showName whether the name shows in the world
 * @param beam     whether it has a beam
 * @param error    what is wrong with it, or {@code null}
 */
public record WaypointInput(int[] place, String name, boolean showName, boolean beam, String error) {

    private static final Pattern NUMBER = Pattern.compile("[+-]?\\d{1,9}(?:\\.\\d+)?,?");

    /**
     * Reads the text.
     *
     * @param text what was typed after {@code add}
     * @return what it says, with an error if it can't be used
     */
    public static WaypointInput read(String text) {
        boolean showName = true;
        boolean beam = true;
        List<String> words = new ArrayList<>();
        for (String word : text.trim().split("\\s+")) {
            String lower = word.toLowerCase(Locale.ROOT);
            boolean isName = lower.startsWith("name=");
            if (isName || lower.startsWith("beam=")) {
                String value = lower.substring(5);
                if (!value.equals("on") && !value.equals("off")) return wrong("Use " + lower.substring(0, 5) + "on or " + lower.substring(0, 5) + "off.");
                if (isName) showName = value.equals("on");
                else beam = value.equals("on");
            } else if (!word.isEmpty()) {
                words.add(word);
            }
        }
        int numbers = 0;
        while (numbers < 3 && numbers < words.size() && NUMBER.matcher(words.get(numbers)).matches()) numbers++;
        int[] place = null;
        if (numbers == 3) {
            place = new int[] {number(words.get(0)), number(words.get(1)), number(words.get(2))};
            words = words.subList(3, words.size());
        } else if (numbers == 2 || numbers == 1 && words.size() == 1) {
            //One number and then words is a name, such as "4 eye spot"
            return wrong("Coordinates need three numbers: x, y and z.");
        }
        return new WaypointInput(place, Waypoint.clean(String.join(" ", words)), showName, beam, null);
    }

    //The block a coordinate is in: -1.5 is in block -2
    private static int number(String word) {
        String text = word.endsWith(",") ? word.substring(0, word.length() - 1) : word;
        return Waypoint.limit((long) Math.floor(Double.parseDouble(text)));
    }

    private static WaypointInput wrong(String error) {
        return new WaypointInput(null, "", true, true, error);
    }
}
