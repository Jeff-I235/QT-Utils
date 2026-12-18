package com.qtutils.client.features.chat.history;

import java.util.Locale;
import java.util.Set;

/**
 * Decides which lines the player typed are written to the history. Messages and ordinary commands
 * are kept so the up-arrow history can come back in the order they were typed. Commands that carry
 * a password are never kept. No game code.
 */
public final class SentFilter {

    private static final Set<String> SECRET_COMMANDS = Set.of(
            "login", "log", "register", "reg", "unregister", "password", "passwd",
            "changepassword", "changepass", "2fa", "totp", "authme");

    private SentFilter() {
    }

    /**
     * Tells whether a typed line may be saved.
     *
     * @param line the line as sent, with a leading slash for a command
     * @return {@code false} for a blank line or a command that carries a password
     */
    public static boolean shouldSave(String line) {
        if (line == null || line.isBlank()) return false;
        if (!line.startsWith("/")) return true;
        String name = line.substring(1).trim();
        int space = name.indexOf(' ');
        if (space >= 0) name = name.substring(0, space);
        //A namespaced command such as minecraft:login is the same command
        int colon = name.indexOf(':');
        if (colon >= 0) name = name.substring(colon + 1);
        return !SECRET_COMMANDS.contains(name.toLowerCase(Locale.ROOT));
    }
}
