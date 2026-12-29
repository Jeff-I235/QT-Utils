package com.qtutils.client.features.warp;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Decides whether a command that moves the player to another server may be sent. Hypixel refuses
 * such a move within 3 seconds of joining a lobby and then restarts the wait, so one sent too early
 * is held back, and can be queued to go out just after the wait. No game code.
 */
public final class WarpGate {

    //Hypixel's wait after joining a lobby before the player can be moved again
    public static final long COOLDOWN_MILLIS = 3_000L;
    //When a queued command goes out, counted from the join
    public static final long QUEUE_DELAY_MILLIS = 3_200L;
    //How far a queued command may go out before or after that time; the late side leaves room for a tick
    public static final long QUEUE_EARLIEST_OFFSET = -100L;
    public static final long QUEUE_LATEST_OFFSET = 150L;
    //A lobby joined this soon after a warp went out is the one it leads to
    private static final long ARRIVE_MILLIS = 5_000L;

    //"warp hub", "/warp drag": a warp to a place; a bare "/warp" only opens the menu
    private static final Pattern WARP = Pattern.compile("^/?warp\\s+\\S.*$");
    //The commands that move the player without /warp
    private static final Pattern SHORTCUT = Pattern.compile("^/?(?:hub|is|island)$");
    private static final long NEVER = Long.MIN_VALUE / 2;

    private long joinedAt = NEVER;
    private String queued;
    private long queuedFor = NEVER;
    //The last warp to another lobby that went out
    private String sent;
    private long sentAt = NEVER;
    //The warp that led to this lobby, or null
    private String arrivedBy;

    /**
     * Notes that a lobby was just joined, and which warp led to it. A command queued for the last lobby is dropped.
     *
     * @param nowMillis the current time in milliseconds
     */
    public void onJoin(long nowMillis) {
        joinedAt = nowMillis;
        arrivedBy = nowMillis - sentAt <= ARRIVE_MILLIS ? sent : null;
        sent = null;
        sentAt = NEVER;
        cancelQueue();
    }

    /**
     * Notes a command that is going out, to know where the player is before the tab list says so.
     *
     * @param command   the command
     * @param nowMillis the current time in milliseconds
     * @param area      the tab list's Area line without "Area:", or {@code null} if it is not known
     */
    public void onSent(String command, long nowMillis, String area) {
        if (!isWarp(command) || staysHere(command, area)) return;
        sent = command;
        sentAt = nowMillis;
    }

    /**
     * Tells whether a command moves the player to another server.
     *
     * @param command the command, with or without its slash
     * @return {@code true} for {@code /warp <place>}, {@code /hub}, {@code /is} and {@code /island}
     */
    public static boolean isWarp(String command) {
        if (command == null) return false;
        String text = command.trim().toLowerCase(Locale.ROOT);
        return WARP.matcher(text).matches() || SHORTCUT.matcher(text).matches();
    }

    /**
     * Returns how long a warp must still wait.
     *
     * @param nowMillis the current time in milliseconds
     * @return the wait in milliseconds, 0 if a warp may go
     */
    public long remaining(long nowMillis) {
        return Math.max(0, joinedAt + COOLDOWN_MILLIS - nowMillis);
    }

    /**
     * Tells whether a command must be held back. A warp to a place on the island the player is
     * already on never is, since it does not move them to another server.
     *
     * @param command    the command
     * @param nowMillis  the current time in milliseconds
     * @param inSkyBlock whether the player is on SkyBlock
     * @param area       the tab list's Area line without "Area:", or {@code null} if it is not known
     * @return {@code true} to hold the command back
     */
    public boolean blocks(String command, long nowMillis, boolean inSkyBlock, String area) {
        return inSkyBlock && isWarp(command) && remaining(nowMillis) > 0
                && !staysHere(command, area);
    }

    //The tab list names the island only about a second after the join; until then, the warp that led here tells
    private boolean staysHere(String command, String area) {
        return WarpIslands.staysOnIsland(command, area) || WarpIslands.leadsBack(command, arrivedBy, area);
    }

    /**
     * Queues a held-back command to go out 3.2 seconds after the join, moved by a small offset.
     * A later queued command replaces an earlier one.
     *
     * @param command the command, without its slash
     * @param offset  the offset in milliseconds, kept within -100 and +150
     * @return when it will go out, in milliseconds
     */
    public long queue(String command, long offset) {
        long kept = Math.max(QUEUE_EARLIEST_OFFSET, Math.min(QUEUE_LATEST_OFFSET, offset));
        queued = command;
        queuedFor = joinedAt + QUEUE_DELAY_MILLIS + kept;
        return queuedFor;
    }

    /**
     * Takes the queued command once its time has come.
     *
     * @param nowMillis the current time in milliseconds
     * @return the command, or {@code null} if there is none or it is not time yet
     */
    public String takeDue(long nowMillis) {
        if (queued == null || nowMillis < queuedFor) return null;
        String command = queued;
        cancelQueue();
        return command;
    }

    /**
     * Tells whether a command is waiting.
     *
     * @return {@code true} if one is queued
     */
    public boolean hasQueued() {
        return queued != null;
    }

    /**
     * Drops the queued command.
     */
    public void cancelQueue() {
        queued = null;
        queuedFor = NEVER;
    }
}
