package com.qtutils.client.features.players;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the player's name in a row of SkyBlock's tab list, such as {@code [508] JeffQT}. The other
 * rows, such as {@code Area: Hub}, have none.
 */
public final class PlayerRow {

    //What is put behind the name of a QTUtils player
    static final String TAG = "QT";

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

    //A name with the tag behind it. The level can be missing or look different, another mod may have changed it
    private static final Pattern TAGGED = Pattern.compile("(?:^|[\\s\\]])([A-Za-z0-9_]{1,16}) " + TAG + "(?=\\s|$)");

    /**
     * Where a tag is in a row that has one.
     *
     * @param name    the name in front of it
     * @param nameEnd the index after the name
     * @param end     the index after the tag
     */
    public record Tag(String name, int nameEnd, int end) {}

    private PlayerRow() {
    }

    //The name in a row, or null if it is not a player's
    public static Found find(String row) {
        Matcher matcher = PLAYER.matcher(row);
        return matcher.matches() ? new Found(matcher.group(1), matcher.start(1), matcher.end(1)) : null;
    }

    //The tag in a row, or null if there is none
    public static Tag findTag(String row) {
        Matcher matcher = TAGGED.matcher(row);
        return matcher.find() ? new Tag(matcher.group(1), matcher.end(1), matcher.end()) : null;
    }
}
