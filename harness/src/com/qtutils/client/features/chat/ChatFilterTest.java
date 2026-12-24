package com.qtutils.client.features.chat;

import com.qtutils.client.features.chat.search.ChatFilter;

/**
 * Checks what the chat search shows.
 */
public final class ChatFilterTest {

    private static int passed;
    private static int failed;

    private ChatFilterTest() {
    }

    public static void main(String[] args) {
        ChatFilter filter = new ChatFilter();
        check("shows everything at first", filter.matches("Party > hello"));
        check("new text changes the view", filter.set("PARTY"));
        check("ignores case", filter.matches("party > hello"));
        check("hides other messages", !filter.matches("Guild > hello"));
        check("same text is no change", !filter.set("party"));
        filter.set("rare drop");
        check("ignores color codes", filter.matches("\u00a76\u00a7lRARE \u00a7eDROP! Sword"));
        check("clearing changes the view", filter.set(""));
        check("shows everything again", filter.matches("Guild > hello"));
        System.out.println((passed + failed) + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else {
            failed++;
            System.out.println("FAILED: " + name);
        }
    }
}
