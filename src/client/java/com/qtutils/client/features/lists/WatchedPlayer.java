package com.qtutils.client.features.lists;

import java.util.List;
import java.util.regex.Pattern;

/**
 * One line of the Players list: who to tell the player about, and how. Plain data that the lists menu edits and
 * {@link ListStore} saves. No game code.
 */
public final class WatchedPlayer {

    public static final int MAX_NAME = 16;
    public static final int MAX_NOTE = 48;
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    //Where the notice shows
    public enum Alert {
        CHAT, TITLE, BOTH;

        public boolean inChat() {
            return this != TITLE;
        }

        public boolean asTitle() {
            return this != CHAT;
        }
    }

    public boolean on = true;
    public String name = "";
    public String note = "";
    public boolean join = true;
    public boolean leave;
    public Alert alert = Alert.CHAT;
    public boolean sound;

    //Puts a value that was missing or damaged in the saved file back to its default
    void repair() {
        if (name == null || !isName(name)) name = "";
        note = note == null ? "" : note.trim();
        if (note.length() > MAX_NOTE) note = note.substring(0, MAX_NOTE);
        if (alert == null) alert = Alert.CHAT;
    }

    //Whether a text can be a Minecraft name
    public static boolean isName(String text) {
        return NAME.matcher(text).matches();
    }

    /**
     * Finds a player on the list.
     *
     * @param players the list
     * @param name    the name, in any case
     * @return the player, or {@code null}
     */
    public static WatchedPlayer find(List<WatchedPlayer> players, String name) {
        for (WatchedPlayer player : players) {
            if (!player.name.isEmpty() && player.name.equalsIgnoreCase(name)) return player;
        }
        return null;
    }
}
