package com.qtutils.client.features.end.dragon;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads what the tab list says about the lobby's dragon: "Eyes placed: x/8" while the altar fills,
 * "Dragon spawned!" from the eighth eye until the dragon is up, then "Dragon: (Type)". No game code.
 */
public final class DragonTab {

    /**
     * What the tab list showed.
     *
     * @param eyes     the eyes placed, or {@code -1} if there was no eyes line
     * @param spawning whether the "Dragon spawned!" line was there
     * @param type     the dragon named by the "Dragon: (Type)" line, or {@code null}
     */
    public record Reading(int eyes, boolean spawning, DragonType type) {

        /**
         * Tells whether the tab list showed nothing about a dragon.
         *
         * @return {@code true} if it did not
         */
        public boolean isEmpty() {
            return eyes < 0 && !spawning && type == null;
        }
    }

    /**
     * A reading with nothing in it.
     */
    public static final Reading NONE = new Reading(-1, false, null);

    private static final Pattern EYES = Pattern.compile("(?i)^Eyes placed:\\s*(\\d)\\s*/\\s*8$");
    private static final Pattern SPAWNING = Pattern.compile("(?i)^Dragon spawned!?$");
    private static final Pattern TYPE = Pattern.compile("(?i)^Dragon:\\s*\\((\\w+)\\)$");

    private DragonTab() {
    }

    /**
     * Reads the tab list's lines.
     *
     * @param lines the lines as plain text
     * @return what they said about the dragon
     */
    public static Reading read(List<String> lines) {
        int eyes = -1;
        boolean spawning = false;
        DragonType type = null;
        for (String line : lines) {
            if (line == null) continue;
            String text = line.trim();
            Matcher eye = EYES.matcher(text);
            if (eye.matches()) {
                eyes = Integer.parseInt(eye.group(1));
                continue;
            }
            if (SPAWNING.matcher(text).matches()) {
                spawning = true;
                continue;
            }
            Matcher kind = TYPE.matcher(text);
            if (kind.matches()) {
                DragonType found = DragonType.fromName(kind.group(1));
                if (found != null) type = found;
            }
        }
        return new Reading(eyes, spawning, type);
    }
}
