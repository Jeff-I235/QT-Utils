package com.qtutils.client.features.players;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the server answered about each player, so the same name is not asked about in every lobby.
 */
public final class KnownPlayers {

    //The most names the server takes at once
    public static final int MOST_NAMES = 100;

    //After this a name is asked about again with the next regular check-in, which comes every 2 minutes
    private static final long FRESH_MS = 110_000;
    //After this an answer no longer counts
    private static final long FORGET_MS = 300_000;
    private static final int CLEAN_ABOVE = 1_000;

    private record Answer(boolean online, long at) {}

    private final Map<String, Answer> answers = new HashMap<>();

    //Whether a player was online with the mod, as far as is known
    public boolean isOnline(String name, long now) {
        Answer answer = answers.get(key(name));
        return answer != null && answer.online() && now - answer.at() < FORGET_MS;
    }

    //Whether any of the names was never asked about, or too long ago to count
    public boolean hasUnknown(Collection<String> names, long now) {
        for (String name : names) {
            Answer answer = answers.get(key(name));
            if (answer == null || now - answer.at() >= FORGET_MS) return true;
        }
        return false;
    }

    //The names worth asking about now, at most what the server takes
    public List<String> toAsk(Collection<String> names, long now) {
        List<String> asked = new ArrayList<>();
        for (String name : names) {
            Answer answer = answers.get(key(name));
            if (answer != null && now - answer.at() < FRESH_MS) continue;
            asked.add(name);
            if (asked.size() == MOST_NAMES) break;
        }
        return asked;
    }

    /**
     * Keeps an answer of the server.
     *
     * @param asked  the names it was asked about
     * @param online the ones that are online with the mod
     * @param now    the time
     */
    public void answered(Collection<String> asked, Collection<String> online, long now) {
        if (answers.size() > CLEAN_ABOVE) answers.values().removeIf(answer -> now - answer.at() >= FORGET_MS);
        for (String name : asked) answers.put(key(name), new Answer(false, now));
        for (String name : online) answers.put(key(name), new Answer(true, now));
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
