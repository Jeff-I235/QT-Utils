package com.qtutils.client.gui;

import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.SearchMatcher;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * One line of a page. Rows are placed in content coordinates, which are the page's coordinates
 * before it is scrolled; the screen moves them as one. A row answers the search and the mouse.
 */
abstract class Row {

    protected final UiContext ui;
    protected Rect bounds = Rect.EMPTY;

    Row(UiContext ui) {
        this.ui = ui;
    }

    /**
     * Returns the name the search looks in.
     *
     * @return the row's name
     */
    abstract String name();

    /**
     * Returns the description the search looks in.
     *
     * @return the row's description, possibly empty
     */
    String description() {
        return "";
    }

    /**
     * Works out how tall the row is at a width.
     *
     * @param width the width the row will have
     * @return the height
     */
    abstract int measure(int width);

    /**
     * Places the row and its controls.
     *
     * @param area the row's rectangle in content coordinates
     */
    void layout(Rect area) {
        this.bounds = area;
    }

    /**
     * Returns where the row is.
     *
     * @return the rectangle in content coordinates
     */
    Rect bounds() {
        return bounds;
    }

    /**
     * Draws the row.
     *
     * @param graphics the graphics, already moved for scrolling
     * @param mouseX   the cursor x in content coordinates
     * @param mouseY   the cursor y in content coordinates
     */
    abstract void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY);

    /**
     * Handles a mouse press.
     *
     * @param event       the press in content coordinates
     * @param doubleClick whether it is a double click
     * @return {@code true} if the row used it
     */
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return false;
    }

    /**
     * Handles the mouse moving with a button held.
     *
     * @param event the position in content coordinates
     */
    void mouseDragged(MouseButtonEvent event) {
    }

    /**
     * Handles the mouse button coming up.
     *
     * @param event the position in content coordinates
     */
    void mouseReleased(MouseButtonEvent event) {
    }

    /**
     * Tells whether the row fits what was typed in the search box.
     *
     * @param query the search text
     * @return {@code true} if it matches
     */
    boolean matches(String query) {
        return SearchMatcher.matches(query, name(), description());
    }
}
