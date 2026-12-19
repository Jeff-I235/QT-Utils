package com.qtutils.client.gui.model;

/**
 * Where the parts of the settings window go for a given screen size. The window grows with the
 * screen between a smallest and a largest size and stays centered. No game code.
 *
 * @param panel   the whole window
 * @param bar     the top bar
 * @param tab     the slanted title tab at the left of the bar
 * @param search  the search box in the bar
 * @param sidebar the list of features at the left
 * @param page    the area for the open page
 */
public record ScreenLayout(Rect panel, Rect bar, Rect tab, Rect search, Rect sidebar, Rect page) {

    /** Height of the top bar. */
    public static final int BAR_HEIGHT = 24;
    /** Space between the page edge and its content. */
    public static final int PAGE_PADDING = 14;
    /** Space above the page title. */
    public static final int PAGE_TOP = 12;
    /** Space below the scrolling content. */
    public static final int PAGE_BOTTOM = 8;
    /** How far the right edge of the title tab leans. */
    public static final int TAB_SLANT = 8;

    private static final int MIN_WIDTH = 420;
    private static final int MAX_WIDTH = 760;
    private static final int MIN_HEIGHT = 260;
    private static final int MAX_HEIGHT = 520;
    private static final int SCREEN_MARGIN = 8;
    private static final int MIN_SIDEBAR = 100;
    private static final int MAX_SIDEBAR = 240;

    /**
     * Works out the layout.
     *
     * @param screenWidth  the screen width in GUI pixels
     * @param screenHeight the screen height in GUI pixels
     * @param sidebarWidth the width the sidebar needs for its longest entry
     * @return the layout
     */
    public static ScreenLayout of(int screenWidth, int screenHeight, int sidebarWidth) {
        int width = fit(Math.round(screenWidth * 0.60f), MIN_WIDTH, MAX_WIDTH, screenWidth);
        int height = fit(Math.round(screenHeight * 0.65f), MIN_HEIGHT, MAX_HEIGHT, screenHeight);
        Rect panel = new Rect((screenWidth - width) / 2, (screenHeight - height) / 2, width, height);

        int sidebarMax = Math.max(MIN_SIDEBAR, Math.min(MAX_SIDEBAR, width * 2 / 5));
        sidebarWidth = Math.max(MIN_SIDEBAR, Math.min(sidebarMax, sidebarWidth));
        Rect bar = new Rect(panel.x(), panel.y(), width, BAR_HEIGHT);
        Rect tab = new Rect(panel.x(), panel.y(), sidebarWidth + 2 * TAB_SLANT, BAR_HEIGHT);

        int searchWidth = Math.max(90, Math.min(150, width / 4));
        int searchHeight = BAR_HEIGHT - 8;
        Rect search = new Rect(panel.right() - 8 - searchWidth, panel.y() + 4, searchWidth, searchHeight);

        int bodyTop = panel.y() + BAR_HEIGHT;
        int bodyHeight = height - BAR_HEIGHT;
        Rect sidebar = new Rect(panel.x(), bodyTop, sidebarWidth, bodyHeight);
        Rect page = new Rect(panel.x() + sidebarWidth, bodyTop, width - sidebarWidth, bodyHeight);
        return new ScreenLayout(panel, bar, tab, search, sidebar, page);
    }

    private static int fit(int wanted, int min, int max, int available) {
        int size = Math.max(min, Math.min(max, wanted));
        return Math.max(100, Math.min(size, available - 2 * SCREEN_MARGIN));
    }

    /**
     * Returns the area where the page title is written.
     *
     * @return the header's left, top and width, with no height
     */
    public Rect pageHeader() {
        return new Rect(page.x() + PAGE_PADDING, page.y() + PAGE_TOP, Math.max(0, page.w() - 2 * PAGE_PADDING), 0);
    }

    /**
     * Returns the area where the page rows scroll.
     *
     * @param headerHeight the height of the title and description above it
     * @return the scrolling area
     */
    public Rect content(int headerHeight) {
        return page.inset(PAGE_PADDING, PAGE_TOP + headerHeight, PAGE_PADDING, PAGE_BOTTOM);
    }

    /**
     * Returns the area where the sidebar entries scroll.
     *
     * @return the sidebar list area
     */
    public Rect sidebarList() {
        return sidebar.inset(0, 8, 0, 8);
    }
}
