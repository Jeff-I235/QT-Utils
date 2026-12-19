package com.qtutils.client.gui.model;

/**
 * A rectangle in screen or content pixels. No game code.
 *
 * @param x left edge
 * @param y top edge
 * @param w width
 * @param h height
 */
public record Rect(int x, int y, int w, int h) {

    /** A rectangle with no size. */
    public static final Rect EMPTY = new Rect(0, 0, 0, 0);

    /**
     * Returns the x of the right edge, which is one past the last pixel.
     *
     * @return the right edge
     */
    public int right() {
        return x + w;
    }

    /**
     * Returns the y of the bottom edge, which is one past the last pixel.
     *
     * @return the bottom edge
     */
    public int bottom() {
        return y + h;
    }

    /**
     * Tells whether a point is inside the rectangle.
     *
     * @param px the point's x
     * @param py the point's y
     * @return {@code true} if inside
     */
    public boolean contains(double px, double py) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }

    /**
     * Returns a smaller rectangle with each side moved in.
     *
     * @param left   pixels to remove on the left
     * @param top    pixels to remove at the top
     * @param right  pixels to remove on the right
     * @param bottom pixels to remove at the bottom
     * @return the smaller rectangle, never with a negative size
     */
    public Rect inset(int left, int top, int right, int bottom) {
        return new Rect(x + left, y + top, Math.max(0, w - left - right), Math.max(0, h - top - bottom));
    }

    /**
     * Returns the same rectangle moved to another top edge.
     *
     * @param newY the new top edge
     * @return the moved rectangle
     */
    public Rect withY(int newY) {
        return new Rect(x, newY, w, h);
    }

    /**
     * Returns the same rectangle with another height.
     *
     * @param newH the new height
     * @return the resized rectangle
     */
    public Rect withHeight(int newH) {
        return new Rect(x, y, w, newH);
    }
}
