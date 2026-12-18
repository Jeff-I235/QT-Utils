package com.qtutils.client.config;

/**
 * The global debug mode, switched with {@code /qt debug}. Off by default, so ordinary players only
 * see what they need; when on, debug commands, recording and extra HUD lines are shown. The state
 * is saved with the config.
 */
public final class DebugMode {

    private static boolean enabled;

    private DebugMode() {
    }

    /**
     * Tells whether debug mode is on.
     *
     * @return {@code true} if debug commands and HUD lines should be shown
     */
    public static boolean isEnabled() {
        return enabled;
    }

    /**
     * Turns debug mode on or off.
     *
     * @param on {@code true} to turn it on
     */
    public static void setEnabled(boolean on) {
        enabled = on;
    }
}
