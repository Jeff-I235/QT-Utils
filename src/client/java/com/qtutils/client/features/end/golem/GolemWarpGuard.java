package com.qtutils.client.features.end.golem;

import java.util.Locale;

/**
 * The golem's two warp rules. At stage 4 a warp out of the lobby is held back once and goes only
 * when the same command is sent again within 5 seconds, so the lobby is not left by accident. A
 * queued warp is dropped when the golem reaches stage 4 or 5 while it waits, since the player
 * queued it before knowing. No game code.
 */
public final class GolemWarpGuard {

    //How long after a held-back warp sending it again confirms it
    public static final long CONFIRM_MILLIS = 5_000L;
    //The stage the confirmation is asked at
    public static final int CONFIRM_STAGE = 4;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private String armed;
    private long armedUntil = NEVER;
    //A warp confirmed in this lobby, which goes freely after that, such as when it was queued
    private String confirmed;

    /**
     * Tells whether a warp must be held back for confirmation.
     *
     * @param command   the warp, with or without its slash
     * @param stage     the golem's stage, 0 to 5, or -1 if not known
     * @param nowMillis the current time in milliseconds
     * @return {@code true} to hold it back and ask for it again
     */
    public boolean holdBack(String command, int stage, long nowMillis) {
        if (stage != CONFIRM_STAGE) return false;
        String warp = normalize(command);
        if (warp.equals(confirmed)) return false;
        if (warp.equals(armed) && nowMillis <= armedUntil) {
            confirmed = warp;
            armed = null;
            return false;
        }
        armed = warp;
        armedUntil = nowMillis + CONFIRM_MILLIS;
        return true;
    }

    /**
     * Forgets any warp held back or confirmed, for a new lobby.
     */
    public void reset() {
        armed = null;
        armedUntil = NEVER;
        confirmed = null;
    }

    /**
     * Tells whether a queued warp should be dropped: the golem has reached stage 4 or 5 since it
     * was queued. One queued while the stage was already known to be 4 or 5 was meant, and stays.
     *
     * @param stageWhenQueued the stage when the warp was queued, -1 if not known then
     * @param stageNow        the stage now, -1 if not known
     * @return {@code true} to drop it
     */
    public static boolean cancelsQueued(int stageWhenQueued, int stageNow) {
        return (stageNow == 4 || stageNow == 5) && stageNow != stageWhenQueued;
    }

    //"/WARP  Hub " and "warp hub" are the same warp
    private static String normalize(String command) {
        if (command == null) return "";
        String text = command.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        return text.startsWith("/") ? text.substring(1) : text;
    }
}
