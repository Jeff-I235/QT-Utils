package com.qtutils.client.features.end;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The player's own rare drops to tell the lobby, and which ones of others were shown. Times are in milliseconds on any
 * one clock. No game code.
 */
public final class SharedDrops {

    //A drop goes along with every check-in for this long, in case one gets lost. The server counts it once
    private static final long TELL_MS = 60_000;
    //When others who fought the same boss have found their loot and told the server
    private static final long ASK_AFTER_MS = 16_000;
    //The most the server takes at once
    private static final int MOST = 5;
    private static final long NEVER = Long.MAX_VALUE;

    /**
     * A drop of the player's.
     *
     * @param number tells it from the player's other drops
     * @param item   the item's id
     * @param at     when it dropped
     */
    public record Own(long number, String item, long at) {}

    private final List<Own> own = new ArrayList<>();
    private final Set<Long> shown = new HashSet<>();
    private long nextNumber;
    private long joinedAt;
    private boolean untold;
    private long askAt = NEVER;

    /**
     * Creates it.
     *
     * @param firstNumber the first drop's number, a random one so that a restarted game does not repeat them
     */
    public SharedDrops(long firstNumber) {
        this.nextNumber = firstNumber;
    }

    //What was found in one lobby is not for the next
    public void lobbyChanged(long now) {
        own.clear();
        shown.clear();
        joinedAt = now;
        untold = false;
        askAt = NEVER;
    }

    //The player got a rare drop
    public void found(String item, long now) {
        own.add(new Own(nextNumber++, item, now));
        if (own.size() > MOST) own.removeFirst();
        untold = true;
    }

    //A boss died near the player, so others may have a drop to tell soon
    public void bossDied(long now) {
        askAt = now + ASK_AFTER_MS;
    }

    //Whether to check in now instead of with the next regular check-in
    public boolean hasNews(long now) {
        return untold || now >= askAt;
    }

    //The drops to send, which also counts as asking for the others'
    public List<Own> tell(long now) {
        own.removeIf(drop -> now - drop.at() >= TELL_MS);
        untold = false;
        if (now >= askAt) askAt = NEVER;
        return List.copyOf(own);
    }

    /**
     * Takes in a drop of someone else.
     *
     * @param id  the server's number for it
     * @param age how long ago it dropped
     * @param now the time
     * @return whether to show it: once, and only if the player was in the lobby
     */
    public boolean hear(long id, long age, long now) {
        return now - age >= joinedAt && shown.add(id);
    }
}
