package com.qtutils.client.features.chat;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Decides whether a warp command may be sent. Hypixel refuses a warp made right after joining a
 * lobby and then restarts the wait, so a warp sent too early is held back instead. No game code.
 */
public final class WarpGate {

    //"warp hub", "/warp drag", with any spacing; a warp with no place is not held back
    private static final Pattern WARP = Pattern.compile("^/?warp\\s+\\S.*$", Pattern.CASE_INSENSITIVE);
    private static final long NEVER = Long.MIN_VALUE / 2;

    private long joinedAt = NEVER;

    /**
     * Notes that a lobby was just joined.
     *
     * @param nowMillis the current time in milliseconds
     */
    public void onJoin(long nowMillis) {
        joinedAt = nowMillis;
    }

    /**
     * Tells whether a command is a warp to a place.
     *
     * @param command the command, with or without its slash
     * @return {@code true} for {@code /warp <place>}
     */
    public static boolean isWarp(String command) {
        return command != null && WARP.matcher(command.trim().toLowerCase(Locale.ROOT)).matches();
    }

    /**
     * Returns how long a warp must still wait.
     *
     * @param nowMillis      the current time in milliseconds
     * @param cooldownMillis how long after joining a warp is held back
     * @return the wait in milliseconds, 0 if a warp may go
     */
    public long remaining(long nowMillis, long cooldownMillis) {
        return Math.max(0, joinedAt + cooldownMillis - nowMillis);
    }

    /**
     * Tells whether a command must be held back.
     *
     * @param command        the command
     * @param nowMillis      the current time in milliseconds
     * @param cooldownMillis how long after joining a warp is held back
     * @param inSkyBlock     whether the player is on SkyBlock
     * @return {@code true} to hold the command back
     */
    public boolean blocks(String command, long nowMillis, long cooldownMillis, boolean inSkyBlock) {
        return inSkyBlock && isWarp(command) && remaining(nowMillis, cooldownMillis) > 0;
    }
}
