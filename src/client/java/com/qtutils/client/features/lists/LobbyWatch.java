package com.qtutils.client.features.lists;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Notices who comes into the lobby and who leaves it, from the names in the tab list. No game code.
 */
public final class LobbyWatch {

    //The tab list fills up over a few seconds after joining, so whoever shows up in that time was already there
    static final long FILLING_MS = 15_000;
    //A row can be missing for a moment while the server changes the tab list
    static final long GONE_MS = 6_000;

    public enum Kind { ALREADY_HERE, JOINED, LEFT }

    //What happened to one player
    public record Change(String name, Kind kind) {}

    private record Seen(String name, long at) {}

    private final Map<String, Seen> here = new HashMap<>();
    private String lobby;
    private long arrivedAt;
    private boolean looked;

    /**
     * Forgets everyone, because the player is on the way to another lobby.
     *
     * @param now the time in milliseconds
     */
    public void lobbyChanged(long now) {
        here.clear();
        lobby = null;
        looked = false;
        arrivedAt = now;
    }

    /**
     * Takes in who is in the tab list.
     *
     * @param id    the lobby's id from the tab list, or {@code null} while it is loading
     * @param names every player's name in it
     * @param now   the time in milliseconds
     * @return what changed since the last time
     */
    public List<Change> look(String id, Collection<String> names, long now) {
        List<Change> changes = new ArrayList<>();
        if (id == null) return changes;
        if (lobby != null && !lobby.equals(id)) lobbyChanged(now);
        lobby = id;
        boolean filling = now - arrivedAt < FILLING_MS;
        for (String name : names) {
            Seen before = here.put(key(name), new Seen(name, now));
            if (before != null) continue;
            if (filling) changes.add(new Change(name, Kind.ALREADY_HERE));
            //The first look long after arriving is because the list was empty until now: nobody has just joined
            else if (looked) changes.add(new Change(name, Kind.JOINED));
        }
        here.values().removeIf(seen -> {
            if (now - seen.at() < GONE_MS) return false;
            changes.add(new Change(seen.name(), Kind.LEFT));
            return true;
        });
        looked = true;
        return changes;
    }

    //Whether a player is in the lobby
    public boolean isHere(String name) {
        return here.containsKey(key(name));
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
