package com.qtutils.client.features.end.golem;

/**
 * The six places the golem's body can be. Left, right, front and back are as seen standing at the
 * Dragon's Gate and facing the egg; front is the side nearest the gate.
 */
public enum GolemSpot {
    LEFT("left", "Left"),
    MIDDLE_FRONT("middle_front", "Middle Front"),
    MIDDLE("middle", "Middle"),
    MIDDLE_BACK("middle_back", "Middle Back"),
    RIGHT_FRONT("right_front", "Right Front"),
    RIGHT_BACK("right_back", "Right Back");

    private final String id;
    private final String label;

    GolemSpot(String id, String label) {
        this.id = id;
        this.label = label;
    }

    /**
     * Returns the name used in commands and in the saved file.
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
     * Finds a spot by its id.
     *
     * @param id the id
     * @return the spot, or {@code null}
     */
    public static GolemSpot fromId(String id) {
        for (GolemSpot spot : values()) {
            if (spot.id.equals(id)) return spot;
        }
        return null;
    }
}
