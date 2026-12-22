package com.qtutils.client.features.end.zealot;

/**
 * Tells whether a tab list widget the tracker needs is missing. The tab list is read about once a
 * second; a widget counts as missing once it has been absent for several reads in a row in The End,
 * so the moments after joining a lobby, while the tab list fills in, do not count. No game code.
 */
final class MissingWidget {

    //Reads in a row without the widget before it counts as missing, about 5 seconds
    static final int MISSING_READS = 5;

    private int absent;

    /**
     * Takes one read of the tab list.
     *
     * @param found whether the widget's line was on the tab list
     * @param inEnd whether the player is in The End, the only place the widgets show
     */
    void read(boolean found, boolean inEnd) {
        absent = (found || !inEnd) ? 0 : absent + 1;
    }

    /**
     * Tells whether the widget has been absent long enough to remind the player.
     *
     * @return {@code true} if it is missing
     */
    boolean isMissing() {
        return absent >= MISSING_READS;
    }

    //Forgets what was read, such as when joining a new lobby
    void reset() {
        absent = 0;
    }
}
