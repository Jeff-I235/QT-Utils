package com.qtutils.client.features.skyblock;

import com.qtutils.client.features.util.ChatObserver;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Works out the skill XP boost from the messages Hypixel shows on joining SkyBlock from another
 * Hypixel lobby, such as {@code HOLIDAYS! Temporarily earn 30% more skill AND dungeon experience!}.
 * The boost is not always a holiday: Hypixel also gives one for other events or to make up for
 * unexpected maintenance, so any line naming a percent of more skill XP counts. These messages only come with that join, not when changing SkyBlock lobbies, so
 * the result is only known right after one.
 *
 * <p>The lines {@code Welcome to Hypixel SkyBlock!} and {@code Latest update: SkyBlock v...} mark
 * such a join; the boost line comes between them, and only lines in that burst are read. A join
 * with no boost line means no boost is running. No game code, so it can be tested on recorded chat.
 */
final class EventXpWatcher implements ChatObserver {

    /** Returned by {@link #poll(long)} while no join has been seen or it is still being read. */
    static final int PENDING = -1;

    //Any line giving a percent of extra skill XP; the boost may come from an event or from
    //compensation for unexpected maintenance, so the wording before it is not relied on
    private static final Pattern EVENT_LINE = Pattern.compile(
            "^(?:([^!]{1,40})!\\s+)?.*?(\\d+)% more skill", Pattern.CASE_INSENSITIVE);
    private static final String WELCOME_LINE = "Welcome to Hypixel SkyBlock!";
    private static final String UPDATE_LINE = "Latest update: SkyBlock";
    //The join messages arrive together; wait this long after the first before deciding
    private static final long JOIN_WINDOW_MS = 5_000L;

    private long joinMillis = PENDING;
    private int announcedPercent;
    private String eventName = "";

    /** Creates a watcher that has seen no join yet. */
    EventXpWatcher() {
    }

    /**
     * Notes the join messages.
     *
     * @param text   the message without formatting
     * @param now    the current time
     * @param hidden {@code true} if another mod cancelled it
     */
    @Override
    public void onChat(String text, long now, boolean hidden) {
        String trimmed = text.trim();
        if (trimmed.startsWith(WELCOME_LINE) || trimmed.startsWith(UPDATE_LINE)) {
            if (joinMillis == PENDING) joinMillis = now;
            return;
        }
        //Only lines in the join burst count, so a player typing about an XP boost is ignored
        if (joinMillis == PENDING || now - joinMillis > JOIN_WINDOW_MS) return;
        Matcher event = EVENT_LINE.matcher(trimmed);
        if (!event.find()) return;
        announcedPercent = Integer.parseInt(event.group(2));
        eventName = (event.group(1) == null) ? "" : event.group(1).trim();
    }

    /**
     * Returns the event bonus once the join messages have all arrived, then forgets the join.
     *
     * @param now the current time
     * @return the announced skill XP bonus in percent, {@code 0} if the join announced none, or
     *         {@link #PENDING}
     */
    int poll(long now) {
        if (joinMillis == PENDING || now - joinMillis < JOIN_WINDOW_MS) return PENDING;
        int result = announcedPercent;
        joinMillis = PENDING;
        announcedPercent = 0;
        return result;
    }

    /**
     * Returns the name the last boost message started with, such as {@code HOLIDAYS}.
     *
     * @return the name, or an empty string if the message had none
     */
    String eventName() {
        return eventName;
    }
}
