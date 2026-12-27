package com.qtutils.client.features.end.zealot;

import com.qtutils.client.features.end.zealot.LobbyZealotLines.Place;
import com.qtutils.client.features.end.zealot.LobbyZealotLines.Reached;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Tries community Zealot tracking on the recordings two players made in one lobby: how close each comes to the
 * 1,000 of a stage alone, and how close they come together.
 */
public final class PoolZealots {

    //The End's clock jumps by this much, for everyone at once, so it cuts time into the same pieces for all
    private static final double SLOT_TICKS = 1_000;
    private static final double SECONDS = 60;
    //Within this distance of both players a kill should be in both recordings
    private static final double SURELY_SEEN = 100;

    //One player's stage: from the end of the one before, or their arrival, to its own end
    static final class Stage {
        String lobby;
        int from;
        boolean complete;
        long endSlot;
        final List<Place> kills = new ArrayList<>();
        final List<Place> places = new ArrayList<>();
    }

    //What came out for a stage: the kills seen and the estimate of those that were not
    record Result(int seen, int unseen) {
        int total() {
            return seen + unseen;
        }
    }

    private PoolZealots() {
    }

    static long slot(Place place) {
        return Math.round(place.clock() / SLOT_TICKS);
    }

    //Reads the stages that came to an end in a recording
    static List<Stage> read(Path file) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return read(reader.lines().toList());
        }
    }

    static List<Stage> read(List<String> lines) {
        List<Stage> stages = new ArrayList<>();
        Stage now = new Stage();
        for (String line : lines) {
            String[] parts = line.split("\t", 3);
            if (parts.length < 3) continue;
            if (parts[1].equals(LobbyZealotLines.STAGE)) {
                Reached reached = Reached.read(parts[2]);
                if (reached == null) continue;
                now.lobby = reached.lobby();
                now.from = reached.from();
                now.complete = reached.complete() && !now.places.isEmpty();
                now.endSlot = Math.round(reached.clock() / SLOT_TICKS);
                stages.add(now);
                now = new Stage();
                continue;
            }
            boolean kill = parts[1].equals(LobbyZealotLines.KILL);
            if (!kill && !parts[1].equals(LobbyZealotLines.AT)) continue;
            Place place = Place.read(parts[2]);
            if (place == null) continue;
            //Another lobby, so the stage was left before its end
            if (now.lobby != null && !now.lobby.equals(place.lobby()) && !now.lobby.equals("?")) now = new Stage();
            now.lobby = place.lobby();
            (kill ? now.kills : now.places).add(place);
        }
        return stages;
    }

    static boolean isSame(Stage one, Stage other) {
        return one.lobby.equals(other.lobby) && Math.abs(one.endSlot - other.endSlot) <= 1
                && (one.from == other.from || one.from < 0 || other.from < 0);
    }

    /**
     * Counts a stage from what one or more players saw. In each piece of time each square is taken from whoever saw it
     * best, never added up, so that no kill counts twice.
     */
    static Result pool(List<Stage> players) {
        Set<Long> slots = new HashSet<>();
        List<Map<Long, List<Place>>> places = new ArrayList<>();
        List<Map<Long, Map<Long, Integer>>> kills = new ArrayList<>();
        for (Stage player : players) {
            Map<Long, List<Place>> placesBySlot = new HashMap<>();
            for (Place place : player.places) placesBySlot.computeIfAbsent(slot(place), key -> new ArrayList<>()).add(place);
            Map<Long, Map<Long, Integer>> killsBySlot = new HashMap<>();
            for (Place kill : player.kills) {
                killsBySlot.computeIfAbsent(slot(kill), key -> new HashMap<>())
                        .merge(UnseenKills.squareAt(kill.x(), kill.z()), 1, Integer::sum);
            }
            slots.addAll(placesBySlot.keySet());
            slots.addAll(killsBySlot.keySet());
            places.add(placesBySlot);
            kills.add(killsBySlot);
        }
        UnseenKills unseen = new UnseenKills();
        Set<Long> map = UnseenKills.mapSquares();
        int seen = 0;
        for (long slot : slots) {
            Set<Long> squares = new HashSet<>(map);
            for (Map<Long, Map<Long, Integer>> bySlot : kills) squares.addAll(bySlot.getOrDefault(slot, Map.of()).keySet());
            double minutes = 0;
            for (Map<Long, List<Place>> bySlot : places) {
                minutes = Math.max(minutes, bySlot.getOrDefault(slot, List.of()).size() / SECONDS);
            }
            for (long square : squares) {
                double bestShare = -1;
                int best = 0;
                for (int player = 0; player < players.size(); player++) {
                    double share = 0;
                    for (Place place : places.get(player).getOrDefault(slot, List.of())) {
                        share += UnseenKills.seenFrom(square, place.x(), place.z());
                    }
                    //Time away counts as not seen, so whoever was there longer is better
                    if (minutes > 0) share /= minutes * SECONDS;
                    int count = kills.get(player).getOrDefault(slot, Map.of()).getOrDefault(square, 0);
                    if (share > bestShare || share == bestShare && count > best) {
                        bestShare = share;
                        best = count;
                    }
                }
                seen += best;
                if (map.contains(square)) unseen.note(square, minutes, Math.min(1, bestShare), best);
            }
        }
        return new Result(seen, (int) Math.round(unseen.estimate()));
    }

    //Counts every Zealot either player saw once, by its entity id
    static int byId(Stage one, Stage other) {
        int both = 0;
        for (Place kill : one.kills) {
            if (find(other, kill) != null) both++;
        }
        return one.kills.size() + other.kills.size() - both;
    }

    //The same Zealot in the other player's recording. Ids are used again, but not within a minute
    private static Place find(Stage in, Place kill) {
        for (Place other : in.kills) {
            if (other.id() == kill.id() && Math.abs(slot(other) - slot(kill)) <= 1) return other;
        }
        return null;
    }

    //Says how many kills near both players are in both recordings, and whether their clocks jumped together
    private static String agreement(Stage one, Stage other) {
        int near = 0;
        int found = 0;
        int sameSlot = 0;
        for (Place kill : one.kills) {
            if (!isNear(one, kill) || !isNear(other, kill)) continue;
            near++;
            Place match = find(other, kill);
            if (match == null) continue;
            found++;
            if (slot(match) == slot(kill)) sameSlot++;
        }
        if (near == 0) return "no kills were close to both players";
        return String.format(Locale.ROOT, "%d kills were close to both players: %d with the same id in both recordings, %d of them in the same piece of time",
                near, found, sameSlot);
    }

    private static boolean isNear(Stage player, Place kill) {
        for (Place place : player.places) {
            if (slot(place) == slot(kill) && Math.hypot(place.x() - kill.x(), place.z() - kill.z()) > SURELY_SEEN) return false;
        }
        return player.places.stream().anyMatch(place -> slot(place) == slot(kill));
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.out.println("Give the recordings of two players in the same lobby.");
            System.exit(1);
        }
        List<Stage> first = read(Path.of(args[0]));
        List<Stage> second = read(Path.of(args[1]));
        System.out.println("Stages that ended: " + first.size() + " in the first recording, " + second.size() + " in the second");
        int shared = 0;
        for (Stage one : first) {
            for (Stage other : second) {
                if (!isSame(one, other)) continue;
                shared++;
                boolean whole = one.complete || other.complete;
                System.out.println("\nStage " + Math.max(one.from, other.from) + " in " + one.lobby
                        + (whole ? ", should be 1000" : ", nobody saw it begin, so nothing to compare with"));
                print("First" + (one.complete ? "" : ", joined late"), pool(List.of(one)));
                print("Second" + (other.complete ? "" : ", joined late"), pool(List.of(other)));
                print("Together, by square", pool(List.of(one, other)));
                System.out.printf(Locale.ROOT, "  %-26s %5d seen%n", "Together, by id", byId(one, other));
                System.out.println("  " + agreement(one, other));
            }
        }
        if (shared == 0) System.out.println("No stage ended in both recordings in the same lobby.");
    }

    private static void print(String who, Result result) {
        System.out.printf(Locale.ROOT, "  %-26s %5d seen + %4d estimated = %5d%n", who, result.seen(), result.unseen(), result.total());
    }
}
