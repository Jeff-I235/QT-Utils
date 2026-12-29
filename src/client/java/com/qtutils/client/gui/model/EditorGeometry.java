package com.qtutils.client.gui.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the small parts of the GUI editor go: the color square next to an element and the color
 * panel it opens. No game code.
 */
public final class EditorGeometry {

    private EditorGeometry() {}

    /**
     * Returns the color square of an element. It goes just right of the element; if that would leave
     * the screen it goes just left; if neither fits, inside the element's top-right corner.
     *
     * @param element the element's rectangle on the screen
     * @param screenW the screen width
     * @param size    the square's side
     * @param gap     the space between the element and the square
     * @return the square's rectangle
     */
    public static Rect swatch(Rect element, int screenW, int size, int gap) {
        int top = Math.max(0, element.y());
        int right = element.right() + gap;
        if (right + size <= screenW) return new Rect(right, top, size, size);
        int left = element.x() - gap - size;
        if (left >= 0) return new Rect(left, top, size, size);
        return new Rect(Math.max(0, element.right() - size - 2), top + 2, size, size);
    }

    /**
     * Returns the buttons at the bottom of the screen, centered. They go in one row, or in more when
     * the screen is too narrow for that.
     *
     * @param count   how many buttons
     * @param width   a button's width
     * @param height  a button's height
     * @param gap     the space between two buttons, and the least space beside a row
     * @param margin  the space under the last row
     * @param screenW the screen width
     * @param screenH the screen height
     * @return the rectangles, in order
     */
    public static List<Rect> buttons(int count, int width, int height, int gap, int margin, int screenW, int screenH) {
        int perRow = Math.max(1, Math.min(count, (screenW - gap) / (width + gap)));
        int rows = (count + perRow - 1) / perRow;
        List<Rect> buttons = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            int row = index / perRow;
            int inRow = Math.min(perRow, count - row * perRow);
            int left = (screenW - (inRow * (width + gap) - gap)) / 2;
            int top = screenH - margin - (rows - row) * (height + gap) + gap;
            buttons.add(new Rect(left + (index % perRow) * (width + gap), top, width, height));
        }
        return buttons;
    }

    /**
     * Returns the color panel's rectangle next to its square, kept inside the screen. It opens to the
     * right of the square, or to the left when there is no room.
     *
     * @param anchor  the square the panel belongs to
     * @param width   the panel's width
     * @param height  the panel's height
     * @param screenW the screen width
     * @param screenH the screen height
     * @return the panel's rectangle
     */
    public static Rect panel(Rect anchor, int width, int height, int screenW, int screenH) {
        int x = anchor.right() + 4;
        if (x + width > screenW) x = anchor.x() - 4 - width;
        x = Math.max(0, Math.min(x, Math.max(0, screenW - width)));
        int y = Math.max(0, Math.min(anchor.y(), Math.max(0, screenH - height)));
        return new Rect(x, y, width, height);
    }
}
