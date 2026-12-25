package com.qtutils.client.features.players;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads which lobby this is from the tab list, such as {@code Server: mini22CN}. No game code.
 */
public final class LobbyId {

    private static final Pattern ROW = Pattern.compile("^\\s*Server: *([A-Za-z0-9]{2,20})\\s*$");

    private LobbyId() {
    }

    //The id, or null if none of the rows has it
    public static String find(Iterable<String> rows) {
        for (String row : rows) {
            Matcher matcher = ROW.matcher(row);
            if (matcher.matches()) return matcher.group(1);
        }
        return null;
    }
}
