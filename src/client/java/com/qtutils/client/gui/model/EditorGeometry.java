package com.qtutils.client.gui.model;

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
