package com.qtutils.client.gui;

import com.qtutils.client.gui.model.Rect;

import java.util.List;

/**
 * One tab of the lists window: the columns of its table and the lines in it.
 */
abstract class ListTab {

    /**
     * One column.
     *
     * @param title    what is written above it
     * @param width    its width, or 0 to share what the others leave
     * @param centered whether the title is in the middle
     */
    record Column(String title, int width, boolean centered) {}

    /**
     * One line.
     *
     * @param entry   what it is about
     * @param heading the heading above it, or {@code null}
     * @param cells   one cell for each column
     */
    record Line(Object entry, String heading, List<ListCell> cells) {}

    protected final UiContext ui;
    protected final ListHost host;

    ListTab(UiContext ui, ListHost host) {
        this.ui = ui;
        this.host = host;
    }

    abstract List<Column> columns();

    /**
     * Makes the lines that fit a search, in order.
     *
     * @param query the search text
     * @return the lines
     */
    abstract List<Line> lines(String query);

    //What the button under the table says
    abstract String addLabel();

    //Adds a line and returns what it is about
    abstract Object add();

    abstract void remove(Object entry);

    //Which cell of a new line gets the keyboard
    int firstCell() {
        return 1;
    }

    //A drop-down above the table, or null
    ListCell filter() {
        return null;
    }

    String filterLabel() {
        return "";
    }

    //What is said when there are no lines
    abstract String emptyText();

    /**
     * Works out where each column goes.
     *
     * @param area the table's left, top and width
     * @return one rectangle for each column, with no height
     */
    final Rect[] places(Rect area) {
        List<Column> columns = columns();
        int left = area.w();
        int sharing = 0;
        for (Column column : columns) {
            left -= column.width();
            if (column.width() == 0) sharing++;
        }
        Rect[] places = new Rect[columns.size()];
        int x = area.x();
        for (int i = 0; i < places.length; i++) {
            int width = columns.get(i).width();
            if (width == 0) {
                width = left / sharing;
                left -= width;
                sharing--;
            }
            places[i] = new Rect(x, area.y(), width, 0);
            x += width;
        }
        return places;
    }
}
