package com.qtutils.client.gui;

import com.qtutils.client.features.lists.ListStore;
import com.qtutils.client.features.lists.PlayerAlerts;
import com.qtutils.client.features.lists.WatchedPlayer;
import com.qtutils.client.gui.model.SearchMatcher;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * The Players tab: who to tell the player about, for what, and how.
 */
final class PlayerTab extends ListTab {

    private static final List<Column> COLUMNS = List.of(new Column("", 30, true), new Column("", 12, true), new Column("Player", 0, false),
            new Column("Note", 0, false), new Column("Join", 34, true), new Column("Leave", 38, true), new Column("Alert", 54, false),
            new Column("Sound", 42, true), new Column("", 22, true));

    PlayerTab(UiContext ui, ListHost host) {
        super(ui, host);
    }

    @Override
    List<Column> columns() {
        return COLUMNS;
    }

    @Override
    int firstCell() {
        return 2;
    }

    @Override
    List<Line> lines(String query) {
        List<Line> lines = new ArrayList<>();
        for (WatchedPlayer player : ListStore.shared().players()) {
            if (!SearchMatcher.matches(query, player.name, player.note)) continue;
            BooleanSupplier off = () -> !player.on;
            lines.add(new Line(player, null, List.of(
                    new ListCell.Switch(ui, () -> player.on, on -> player.on = on),
                    new ListCell.Mark(ui, () -> PlayerAlerts.isHere(player), "In your lobby"),
                    new ListCell.Text(ui, WatchedPlayer.MAX_NAME, player.name, typed -> rename(player, typed.trim()), off).hint("name"),
                    new ListCell.Text(ui, WatchedPlayer.MAX_NOTE, player.note, typed -> player.note = typed.trim(), off),
                    new ListCell.Switch(ui, () -> player.join, on -> player.join = on),
                    new ListCell.Switch(ui, () -> player.leave, on -> player.leave = on),
                    new ListCell.Drop(ui, host, List.of("Chat", "Title", "Both"), () -> player.alert.ordinal(),
                            index -> player.alert = WatchedPlayer.Alert.values()[index], off),
                    new ListCell.Switch(ui, () -> player.sound, on -> player.sound = on),
                    new ListCell.Delete(ui, host, player))));
        }
        return lines;
    }

    //Keeps the old name if the new one is not a name or is on the list already
    private static String rename(WatchedPlayer player, String name) {
        WatchedPlayer same = WatchedPlayer.find(ListStore.shared().players(), name);
        if (WatchedPlayer.isName(name) && (same == null || same == player)) player.name = name;
        return player.name;
    }

    @Override
    String addLabel() {
        return "+ Add";
    }

    @Override
    Object add() {
        WatchedPlayer player = new WatchedPlayer();
        ListStore.shared().players().add(player);
        return player;
    }

    @Override
    void remove(Object entry) {
        ListStore.shared().players().removeIf(player -> player == entry);
    }

    @Override
    String emptyText() {
        return "No players yet.";
    }
}
