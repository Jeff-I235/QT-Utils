package com.qtutils.client.gui.model;

/**
 * The scroll position of a list taller than its view, and the size of its scroll bar. No game
 * code.
 */
public final class ScrollState {

    private static final int MIN_THUMB = 16;

    private int offset;
    private int contentHeight;
    private int viewHeight;

    /**
     * Sets the sizes and keeps the position inside them.
     *
     * @param contentHeight the height of everything in the list
     * @param viewHeight    the height of the visible part
     */
    public void setSizes(int contentHeight, int viewHeight) {
        this.contentHeight = Math.max(0, contentHeight);
        this.viewHeight = Math.max(0, viewHeight);
        offset = clamp(offset);
    }

    /**
     * Returns how far the list is scrolled.
     *
     * @return the offset in pixels, 0 at the top
     */
    public int offset() {
        return offset;
    }

    /**
     * Returns the largest offset.
     *
     * @return the furthest the list can scroll
     */
    public int max() {
        return Math.max(0, contentHeight - viewHeight);
    }

    /**
     * Tells whether the list is taller than its view.
     *
     * @return {@code true} if there is anything to scroll
     */
    public boolean isScrollable() {
        return max() > 0;
    }

    /**
     * Moves the list.
     *
     * @param delta pixels to move down, negative to move up
     */
    public void scrollBy(int delta) {
        offset = clamp(offset + delta);
    }

    /**
     * Jumps to a position.
     *
     * @param newOffset the new offset, kept inside the range
     */
    public void scrollTo(int newOffset) {
        offset = clamp(newOffset);
    }

    /**
     * Returns the height of the scroll bar's thumb.
     *
     * @param trackHeight the height of the bar's track
     * @return the thumb height, or the whole track when nothing scrolls
     */
    public int thumbHeight(int trackHeight) {
        if (!isScrollable() || contentHeight == 0) return trackHeight;
        int proportional = Math.round((float) trackHeight * viewHeight / contentHeight);
        return Math.max(Math.min(MIN_THUMB, trackHeight), Math.min(trackHeight, proportional));
    }

    /**
     * Returns where the thumb starts.
     *
     * @param trackHeight the height of the bar's track
     * @return the thumb's top, counted from the top of the track
     */
    public int thumbTop(int trackHeight) {
        if (!isScrollable()) return 0;
        int travel = trackHeight - thumbHeight(trackHeight);
        return Math.round((float) travel * offset / max());
    }

    /**
     * Sets the position from where the thumb was dragged to.
     *
     * @param thumbTop    the thumb's wanted top, counted from the top of the track
     * @param trackHeight the height of the bar's track
     */
    public void scrollToThumb(int thumbTop, int trackHeight) {
        int travel = trackHeight - thumbHeight(trackHeight);
        if (travel <= 0) {
            offset = 0;
            return;
        }
        int clamped = Math.max(0, Math.min(travel, thumbTop));
        offset = clamp(Math.round((float) max() * clamped / travel));
    }

    private int clamp(int value) {
        return Math.max(0, Math.min(max(), value));
    }
}
