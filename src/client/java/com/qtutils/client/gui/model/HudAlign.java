package com.qtutils.client.gui.model;

/**
 * How the lines of an element sit inside it: against the left edge, in the middle, or against the
 * right edge. No game code.
 */
public enum HudAlign {
    LEFT("left", "Left"),
    CENTER("center", "Center"),
    RIGHT("right", "Right");

    private final String id;
    private final String label;

    HudAlign(String id, String label) {
        this.id = id;
        this.label = label;
    }

    /**
     * Returns the name used in the saved file.
     *
     * @return the id
     */
    public String id() {
        return id;
    }

    /**
     * Returns the name shown to the player.
     *
     * @return the label
     */
    public String label() {
        return label;
    }

    /**
     * Returns the next alignment, going around: left, center, right, left.
     *
     * @return the next one
     */
    public HudAlign next() {
        HudAlign[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    /**
     * Works out how far from the left edge of the text area a line starts.
     *
     * @param contentWidth the width of the text area
     * @param lineWidth    the width of the line
     * @return the offset, never below 0
     */
    public int offset(int contentWidth, int lineWidth) {
        int room = Math.max(0, contentWidth - lineWidth);
        return switch (this) {
            case LEFT -> 0;
            case CENTER -> room / 2;
            case RIGHT -> room;
        };
    }

    /**
     * Finds an alignment by its saved name.
     *
     * @param id the name
     * @return the alignment, or {@code null} if unknown
     */
    public static HudAlign fromId(String id) {
        for (HudAlign align : values()) {
            if (align.id.equals(id)) return align;
        }
        return null;
    }
}
