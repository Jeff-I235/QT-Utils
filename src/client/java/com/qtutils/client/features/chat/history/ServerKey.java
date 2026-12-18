package com.qtutils.client.features.chat.history;

import java.util.Locale;

/**
 * Turns a server address into the name of its history folder, so each server keeps its own chat
 * history. No game code.
 */
public final class ServerKey {

    private static final String HYPIXEL = "hypixel.net";
    private static final int MAX_LENGTH = 80;

    private ServerKey() {
    }

    /**
     * Makes a folder name from a server address. Case, a trailing dot and the default port do not
     * matter, every {@code *.hypixel.net} address is one server, and anything that is not safe in
     * a file name becomes an underscore.
     *
     * @param address the address as typed in the server list, or {@code null}
     * @return the folder name, never empty
     */
    public static String of(String address) {
        if (address == null) return "unknown";
        String host = address.trim().toLowerCase(Locale.ROOT);
        if (host.endsWith(":25565")) host = host.substring(0, host.length() - ":25565".length());
        while (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        if (host.equals(HYPIXEL) || host.endsWith("." + HYPIXEL)) return HYPIXEL;
        StringBuilder safe = new StringBuilder();
        for (int i = 0; i < host.length() && safe.length() < MAX_LENGTH; i++) {
            char c = host.charAt(i);
            boolean allowed = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '.' || c == '-';
            safe.append(allowed ? c : '_');
        }
        //A name made only of dots could point at a parent folder
        String name = safe.toString();
        if (name.isEmpty() || name.chars().allMatch(ch -> ch == '.')) return "unknown";
        return name;
    }
}
