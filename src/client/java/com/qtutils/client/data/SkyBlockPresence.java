package com.qtutils.client.data;

/**
 * Whether the player is on SkyBlock, for something that also has to know while a lobby is still
 * loading and shows no sidebar yet. The last answer stands for a while then.
 */
public final class SkyBlockPresence {

    private static final long LOADING_MS = 15_000;

    private boolean onSkyBlock;
    private long lastSidebar;

    /**
     * Takes in what the sidebar shows. Call every tick.
     *
     * @param shown      whether there is a sidebar
     * @param isSkyBlock whether its title says SkyBlock
     * @param now        the time in milliseconds
     */
    public void update(boolean shown, boolean isSkyBlock, long now) {
        if (shown) {
            onSkyBlock = isSkyBlock;
            lastSidebar = now;
        } else if (now - lastSidebar >= LOADING_MS) {
            onSkyBlock = false;
        }
    }

    public boolean isOnSkyBlock() {
        return onSkyBlock;
    }
}
