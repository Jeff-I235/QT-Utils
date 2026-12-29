package com.qtutils.client.gui;

import com.qtutils.client.features.lists.Keybind;
import com.qtutils.client.gui.model.Rect;

import java.util.List;
import java.util.function.IntConsumer;

/**
 * What the cells of the lists window ask of it. Rectangles are in content coordinates, before scrolling.
 */
interface ListHost {

    /**
     * Opens a drop-down list under a cell.
     *
     * @param anchor   the cell
     * @param options  what can be picked
     * @param selected the index of the one picked now
     * @param pick     takes the index of the one the player picks
     */
    void openMenu(Rect anchor, List<String> options, int selected, IntConsumer pick);

    //Gives the next key or mouse button pressed to a keybind
    void capture(Keybind bind);

    //Whether a keybind is waiting for its key
    boolean isCapturing(Keybind bind);

    //Removes a line from its list
    void remove(Object entry);
}
