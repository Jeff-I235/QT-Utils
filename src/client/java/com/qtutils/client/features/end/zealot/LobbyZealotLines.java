package com.qtutils.client.features.end.zealot;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The lines Lobby Zealots writes to a recording, from which {@code harness/pool-zealots.sh} works out what
 * two players in one lobby know together. No game code.
 */
public final class LobbyZealotLines {

    //A Zealot that began to die
    public static final String KILL = "LZKILL";
    //Where the player is, once a second
    public static final String AT = "LZAT";
    //A stage that was just reached
    public static final String STAGE = "LZSTAGE";

    private static final Pattern PLACE = Pattern.compile("lobby=(\\S+) clock=(\\d+) id=(-?\\d+) x=(-?[\\d.]+) z=(-?[\\d.]+)");
    private static final Pattern REACHED = Pattern.compile("lobby=(\\S+) clock=(\\d+) from=(-?\\d+) complete=(true|false)");

    /**
     * Something at a place.
     *
     * @param lobby the lobby's id, or {@code ?} while it is not known
     * @param clock the lobby's clock, in ticks
     * @param id    the Zealot's entity id, or 0 for the player
     */
    public record Place(String lobby, long clock, int id, double x, double z) {

        public String write() {
            return String.format(Locale.ROOT, "lobby=%s clock=%d id=%d x=%.1f z=%.1f", lobby, clock, id, x, z);
        }

        //Reads a line's details, or gives null if they are not a place
        public static Place read(String text) {
            Matcher found = PLACE.matcher(text);
            if (!found.matches()) return null;
            return new Place(found.group(1), Long.parseLong(found.group(2)), Integer.parseInt(found.group(3)),
                    Double.parseDouble(found.group(4)), Double.parseDouble(found.group(5)));
        }
    }

    /**
     * The end of a stage.
     *
     * @param from     the stage that is over, or -1 if it was not known
     * @param complete whether it was watched from its beginning
     */
    public record Reached(String lobby, long clock, int from, boolean complete) {

        public String write() {
            return "lobby=" + lobby + " clock=" + clock + " from=" + from + " complete=" + complete;
        }

        //Reads a line's details, or gives null if they are not a stage
        public static Reached read(String text) {
            Matcher found = REACHED.matcher(text);
            if (!found.matches()) return null;
            return new Reached(found.group(1), Long.parseLong(found.group(2)), Integer.parseInt(found.group(3)),
                    Boolean.parseBoolean(found.group(4)));
        }
    }

    private LobbyZealotLines() {
    }
}
