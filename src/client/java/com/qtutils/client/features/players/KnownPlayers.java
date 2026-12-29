package com.qtutils.client.features.players;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Which players in the lobby use the mod, as the server last answered, and who joined since. The
 * names in the tab list are only compared here and are never sent.
 */
public final class KnownPlayers {

    //After this the answer no longer counts
    private static final long FORGET_MS = 300_000;
    //The server knows a player a few seconds after they join, so asking sooner misses them
    private static final long ARRIVE_MS = 5_000;

    private Map<String, PlayerLook> online = Map.of();
    private long answeredAt;
    //When each player in the lobby was first seen in the tab list
    private final Map<String, Long> firstSeen = new HashMap<>();
    //The ones an answer covers
    private final Set<String> covered = new HashSet<>();

    //The answer is kept, for players who changed lobby together
    public void lobbyChanged() {
        firstSeen.clear();
        covered.clear();
    }

    //Takes in the names in the tab list now
    public void look(Collection<String> names, long now) {
        Set<String> here = new HashSet<>();
        for (String name : names) here.add(key(name));
        firstSeen.keySet().retainAll(here);
        covered.retainAll(here);
        for (String name : here) firstSeen.putIfAbsent(name, now);
    }

    //Whether someone joined whom no check-in covers yet
    public boolean hasNewcomer(long now) {
        for (Map.Entry<String, Long> player : firstSeen.entrySet()) {
            if (hasArrived(player.getValue(), now) && !covered.contains(player.getKey())) return true;
        }
        return false;
    }

    //The answer to this check-in covers everyone the server can know by now
    public void checkedIn(long now) {
        firstSeen.forEach((name, since) -> {
            if (hasArrived(since, now)) covered.add(name);
        });
    }

    //Keeps the server's answer: the players in the lobby with the mod, and their looks
    public void answered(Map<String, PlayerLook> players, long now) {
        Map<String, PlayerLook> byKey = new HashMap<>();
        players.forEach((name, look) -> byKey.put(key(name), look));
        online = byKey;
        answeredAt = now;
    }

    //How to show a player who is in the lobby with the mod, or null for one who is not as far as is known
    public PlayerLook lookOf(String name, long now) {
        return now - answeredAt < FORGET_MS ? online.get(key(name)) : null;
    }

    //Whether anyone else in the lobby has the mod
    public boolean hasCompany(long now) {
        return now - answeredAt < FORGET_MS && !online.isEmpty();
    }

    private static boolean hasArrived(long since, long now) {
        return now - since >= ARRIVE_MS;
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
