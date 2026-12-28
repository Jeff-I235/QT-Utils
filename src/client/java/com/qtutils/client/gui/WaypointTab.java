package com.qtutils.client.gui;

import com.qtutils.client.features.lists.ListStore;
import com.qtutils.client.features.lists.Waypoint;
import com.qtutils.client.features.lists.Waypoints;
import com.qtutils.client.features.warp.WarpIslands;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.SearchMatcher;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/**
 * The Waypoints tab: a name, a place and a color, and what shows in the world. A drop-down picks the island.
 */
final class WaypointTab extends ListTab {

    private static final String ALL = "All Islands";
    private static final int LONGEST_NUMBER = 9;
    private static final List<Column> COLUMNS = List.of(new Column("", 30, true), new Column("Name", 0, false), new Column("X", 46, false),
            new Column("Y", 36, false), new Column("Z", 46, false), new Column("Color", 36, true), new Column("Show Name", 62, true),
            new Column("Beam", 34, true), new Column("", 22, true));

    //The island the player is on, or null if it is not known
    private final String here = Waypoints.currentIsland();
    private final List<String> islands = new ArrayList<>();
    private final Runnable onIslandChanged;
    //0 is every island
    private int chosen;

    WaypointTab(UiContext ui, ListHost host, Runnable onIslandChanged) {
        super(ui, host);
        this.onIslandChanged = onIslandChanged;
        islands.addAll(WarpIslands.names());
        for (Waypoint waypoint : ListStore.shared().waypoints()) include(waypoint.island);
        if (here != null) include(here);
        islands.sort(String.CASE_INSENSITIVE_ORDER);
        if (here != null) chosen = indexOf(here) + 1;
    }

    private void include(String island) {
        if (!island.isEmpty() && indexOf(island) < 0) islands.add(island);
    }

    private int indexOf(String island) {
        for (int i = 0; i < islands.size(); i++) {
            if (Waypoints.isSameIsland(islands.get(i), island)) return i;
        }
        return -1;
    }

    //Keeps the island picked before the window was laid out again
    int chosen() {
        return chosen;
    }

    void choose(int index) {
        if (index >= 0 && index <= islands.size()) chosen = index;
    }

    //Goes to a waypoint's island
    void show(Waypoint waypoint) {
        choose(indexOf(waypoint.island) + 1);
    }

    @Override
    String filterLabel() {
        return "Island";
    }

    @Override
    ListCell filter() {
        List<String> options = new ArrayList<>();
        options.add(ALL);
        for (String island : islands) options.add(Waypoints.isSameIsland(island, here) ? island + " (here)" : island);
        return new ListCell.Drop(ui, host, options, () -> chosen, index -> {
            chosen = index;
            onIslandChanged.run();
        }, () -> false);
    }

    @Override
    List<Column> columns() {
        return COLUMNS;
    }

    @Override
    List<Line> lines(String query) {
        List<Line> lines = new ArrayList<>();
        for (int i = 0; i < islands.size(); i++) {
            if (chosen != 0 && chosen != i + 1) continue;
            //With every island shown, each has its name above its waypoints
            String heading = chosen == 0 ? islands.get(i) : null;
            for (Waypoint waypoint : ListStore.shared().waypoints()) {
                if (!Waypoints.isSameIsland(waypoint.island, islands.get(i))) continue;
                if (!SearchMatcher.matches(query, waypoint.name, waypoint.island)) continue;
                lines.add(line(waypoint, heading));
                heading = null;
            }
        }
        return lines;
    }

    private Line line(Waypoint waypoint, String heading) {
        BooleanSupplier off = () -> !waypoint.on;
        return new Line(waypoint, heading, List.of(
                new ListCell.Switch(ui, () -> waypoint.on, on -> waypoint.on = on),
                new ListCell.Text(ui, Waypoint.MAX_NAME, waypoint.name, typed -> waypoint.name = Waypoint.clean(typed), off),
                number(waypoint.x, value -> waypoint.x = value, off),
                number(waypoint.y, value -> waypoint.y = value, off),
                number(waypoint.z, value -> waypoint.z = value, off),
                new ListCell.Swatch(ui, waypoint.name, () -> 0xFF000000 | waypoint.color, color -> waypoint.color = color & 0xFFFFFF,
                        () -> 0xFF000000 | GuiTheme.current().accent()),
                new ListCell.Switch(ui, () -> waypoint.showName, on -> waypoint.showName = on),
                new ListCell.Switch(ui, () -> waypoint.beam, on -> waypoint.beam = on),
                new ListCell.Delete(ui, host, waypoint)));
    }

    private ListCell number(int start, IntConsumer setter, BooleanSupplier off) {
        int[] value = {start};
        ListCell.Text cell = new ListCell.Text(ui, LONGEST_NUMBER, String.valueOf(start), typed -> {
            try {
                value[0] = Waypoint.limit(Long.parseLong(typed.trim()));
                setter.accept(value[0]);
            } catch (NumberFormatException e) {
                //Not a number: the old one stays
            }
            return String.valueOf(value[0]);
        }, off);
        cell.field().numeric();
        return cell;
    }

    private boolean isHere() {
        return here != null && (chosen == 0 || Waypoints.isSameIsland(islands.get(chosen - 1), here));
    }

    //On another island a new waypoint cannot go where the player is, so its place has to be typed
    @Override
    String addLabel() {
        if (isHere()) return "+ Add Here";
        return chosen == 0 ? null : "+ Add";
    }

    @Override
    Object add() {
        Minecraft client = Minecraft.getInstance();
        boolean here = isHere() && client.player != null;
        return Waypoints.add(here ? this.here : islands.get(chosen - 1), here ? client.player.getOnPos() : BlockPos.ZERO);
    }

    @Override
    void remove(Object entry) {
        ListStore.shared().waypoints().removeIf(waypoint -> waypoint == entry);
    }

    @Override
    String emptyText() {
        return chosen == 0 ? "No waypoints yet. Pick an island to add one." : "No waypoints on this island yet.";
    }
}
