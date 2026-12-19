package com.qtutils.client.gui.model;

import java.util.Locale;

/**
 * The rule the search box uses: every word typed must appear somewhere in the text, in any order
 * and any case. No game code.
 */
public final class SearchMatcher {

    private SearchMatcher() {
    }

    /**
     * Tells whether some text matches what was typed.
     *
     * @param query  what the player typed; empty matches everything
     * @param fields the texts to search, such as a name and a description
     * @return {@code true} if every word of the query is found
     */
    public static boolean matches(String query, String... fields) {
        if (query == null || query.isBlank()) return true;
        StringBuilder joined = new StringBuilder();
        for (String field : fields) {
            if (field != null) joined.append(field).append('\n');
        }
        String haystack = joined.toString().toLowerCase(Locale.ROOT);
        for (String word : query.toLowerCase(Locale.ROOT).trim().split("\\s+")) {
            if (!haystack.contains(word)) return false;
        }
        return true;
    }
}
