package com.qtutils.client.features.chat.search;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The text chat is being searched for. Matching ignores case and color codes. Uses no game code.
 */
public final class ChatFilter {

    private static final Pattern COLOR_CODE = Pattern.compile("\u00a7.");

    private String query = "";

    /**
     * Changes what is searched for.
     *
     * @param text the text, empty to show everything
     * @return {@code true} if the messages shown can differ now
     */
    public boolean set(String text) {
        String next = text.toLowerCase(Locale.ROOT);
        if (next.equals(query)) return false;
        query = next;
        return true;
    }

    /**
     * Returns whether a message is shown.
     *
     * @param message the plain text of the message
     * @return {@code true} if it contains the searched text, or nothing is searched for
     */
    public boolean matches(String message) {
        if (query.isEmpty()) return true;
        return COLOR_CODE.matcher(message).replaceAll("").toLowerCase(Locale.ROOT).contains(query);
    }
}
