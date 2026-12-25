package com.qtutils.client.features.end.golem;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The six steps of the End Stone Protector, as the tab list names them. Each 1,000 Zealots killed
 * in the lobby moves it one step on; at stage 5 it spawns 20 seconds later.
 */
public enum GolemStage {
    RESTING(0, "Resting"),
    DORMANT(1, "Dormant"),
    AGITATED(2, "Agitated"),
    DISTURBED(3, "Disturbed"),
    AWAKENING(4, "Awakening"),
    SUMMONED(5, "Summoned");

    private static final String TAB_NAME = "Protector";
    private static final Pattern TAB_LINE = Pattern.compile("(?i)^Protector\\s*:\\s*([A-Za-z]+)\\s*$");

    private final int index;
    private final String label;

    GolemStage(int index, String label) {
        this.index = index;
        this.label = label;
    }

    /**
     * Returns the stage number, 0 to 5.
     *
     * @return the number
     */
    public int index() {
        return index;
    }

    /**
     * Returns the name the tab list shows.
     *
     * @return the name
     */
    public String label() {
        return label;
    }

    /**
     * Tells whether the golem's body is in the ground at this stage.
     *
     * @return {@code true} from stage 1 on
     */
    public boolean hasBody() {
        return index >= 1;
    }

    /**
     * Finds a stage by its name.
     *
     * @param name the name, in any case
     * @return the stage, or {@code null} if the name is not one
     */
    public static GolemStage fromName(String name) {
        if (name == null) return null;
        String wanted = name.trim().toLowerCase(Locale.ROOT);
        for (GolemStage stage : values()) {
            if (stage.label.toLowerCase(Locale.ROOT).equals(wanted)) return stage;
        }
        return null;
    }

    //Reads the stage from the rows of the tab list, or null if none of them is the golem's
    public static GolemStage find(Iterable<String> rows) {
        for (String row : rows) {
            if (row.regionMatches(true, 0, TAB_NAME, 0, TAB_NAME.length())) return fromTabLine(row);
        }
        return null;
    }

    /**
     * Reads the stage from one tab list line, like {@code Protector: Awakening}.
     *
     * @param line the line, color codes allowed
     * @return the stage, or {@code null} if the line is not the golem's
     */
    public static GolemStage fromTabLine(String line) {
        if (line == null) return null;
        String plain = line.replaceAll("\u00A7.", "").trim();
        Matcher matcher = TAB_LINE.matcher(plain);
        if (!matcher.matches()) return null;
        return fromName(matcher.group(1));
    }
}
