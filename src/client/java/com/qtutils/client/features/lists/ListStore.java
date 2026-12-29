package com.qtutils.client.features.lists;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.qtutils.QTUtils;
import com.qtutils.client.config.ConfigFolder;
import com.qtutils.client.config.SafeFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The player's keybinds, waypoints and players, kept in {@code config/qtutils-lists.json}. Used on the game thread only.
 */
public final class ListStore {

    //What the file holds
    private static final class Lists {
        private List<Keybind> keybinds = new ArrayList<>();
        private List<Waypoint> waypoints = new ArrayList<>();
        private List<WatchedPlayer> players = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ListStore SHARED = new ListStore();

    private final Path file = ConfigFolder.file("qtutils-lists.json");
    private final Lists lists = read();

    private ListStore() {
    }

    public static ListStore shared() {
        return SHARED;
    }

    public List<Keybind> keybinds() {
        return lists.keybinds;
    }

    public List<Waypoint> waypoints() {
        return lists.waypoints;
    }

    public List<WatchedPlayer> players() {
        return lists.players;
    }

    private Lists read() {
        Lists[] read = new Lists[1];
        SafeFile.read(file, text -> read[0] = GSON.fromJson(text, Lists.class));
        Lists found = read[0] == null ? new Lists() : read[0];
        found.keybinds = whole(found.keybinds);
        found.waypoints = whole(found.waypoints);
        found.players = whole(found.players);
        found.keybinds.forEach(Keybind::repair);
        found.waypoints.forEach(Waypoint::repair);
        found.players.forEach(WatchedPlayer::repair);
        return found;
    }

    private static <T> List<T> whole(List<T> list) {
        List<T> whole = new ArrayList<>();
        if (list != null) list.stream().filter(Objects::nonNull).forEach(whole::add);
        return whole;
    }

    //Removes the lines that were added in the menu and never filled in
    public void dropBlank() {
        lists.keybinds.removeIf(Keybind::isBlank);
        lists.players.removeIf(player -> player.name.isEmpty());
        save();
    }

    public void save() {
        try {
            SafeFile.write(file, GSON.toJson(lists));
        } catch (IOException e) {
            QTUtils.LOGGER.warn("Failed to save the lists: {}", e.getMessage());
        }
    }
}
