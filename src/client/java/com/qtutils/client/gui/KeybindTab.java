package com.qtutils.client.gui;

import com.qtutils.client.features.lists.Keybind;
import com.qtutils.client.features.lists.ListStore;
import com.qtutils.client.gui.model.SearchMatcher;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * The Keybinds tab: a command, its key, whether it is sent or typed, and when.
 */
final class KeybindTab extends ListTab {

    private static final List<Column> COLUMNS = List.of(new Column("", 30, true), new Column("Command", 0, false),
            new Column("Key", 74, false), new Column("Action", 60, false), new Column("When", 90, false), new Column("", 22, true));

    KeybindTab(UiContext ui, ListHost host) {
        super(ui, host);
    }

    @Override
    List<Column> columns() {
        return COLUMNS;
    }

    @Override
    List<Line> lines(String query) {
        List<Line> lines = new ArrayList<>();
        for (Keybind bind : ListStore.shared().keybinds()) {
            if (!SearchMatcher.matches(query, bind.text)) continue;
            BooleanSupplier off = () -> !bind.on;
            lines.add(new Line(bind, null, List.of(
                    new ListCell.Switch(ui, () -> bind.on, on -> bind.on = on),
                    new ListCell.Text(ui, Keybind.MAX_TEXT, bind.text, typed -> bind.text = typed.stripLeading(), off).hint("/command"),
                    new ListCell.Key(ui, host, bind),
                    new ListCell.Drop(ui, host, List.of("Send", "Type"), () -> bind.action.ordinal(),
                            index -> bind.action = Keybind.Action.values()[index], off),
                    new ListCell.Drop(ui, host, List.of("On Press", "On Release"), () -> bind.moment.ordinal(),
                            index -> bind.moment = Keybind.Moment.values()[index], off),
                    new ListCell.Delete(ui, host, bind))));
        }
        return lines;
    }

    @Override
    String addLabel() {
        return "+ Add";
    }

    @Override
    Object add() {
        Keybind bind = new Keybind();
        ListStore.shared().keybinds().add(bind);
        return bind;
    }

    @Override
    void remove(Object entry) {
        ListStore.shared().keybinds().removeIf(bind -> bind == entry);
    }

    @Override
    String emptyText() {
        return "No keybinds yet.";
    }
}
