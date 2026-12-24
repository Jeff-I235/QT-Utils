package com.qtutils.client.features.players;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the player's name in a row of SkyBlock's tab list, such as {@code [508] JeffQT}. The other
 * rows, such as {@code Area: Hub}, have none.
 */
public final class PlayerRow {

    //The level, for some a rank such as [YOUTUBE], the name, then sometimes emblems
    private static final Pattern PLAYER = Pattern.compile("^\\s*\\[\\d+] (?:\\[[^\\]]+] )?([A-Za-z0-9_]{1,16})(?:\\s.*)?$");

    /**
     * Where a name is in its row.
     *
     * @param name  the name
     * @param start the index of its first letter
     * @param end   the index after its last letter
     */
    public record Found(String name, int start, int end) {}

    private PlayerRow() {
    }

    //The name in a row, or null if it is not a player's
    public static Found find(String row) {
        Matcher matcher = PLAYER.matcher(row);
        return matcher.matches() ? new Found(matcher.group(1), matcher.start(1), matcher.end(1)) : null;
    }
}
