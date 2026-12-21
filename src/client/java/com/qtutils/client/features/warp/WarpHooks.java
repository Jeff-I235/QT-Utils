package com.qtutils.client.features.warp;

/**
 * The one place a command the game is about to send is checked before it goes: the warp rules
 * features have registered first, such as Golem Tools' stage 4 confirmation, then the Warp
 * Cooldown. Any can hold it back; none sends anything in its place.
 */
public final class WarpHooks {

    private WarpHooks() {
    }

    /**
     * Asks whether a command must be held back.
     *
     * @param command the command with or without its slash
     * @return {@code true} to drop it instead of sending it
     */
    public static boolean intercept(String command) {
        if (!WarpGate.isWarp(command)) return false;
        return WarpRules.holdsBack(command) || WarpCooldownFeature.intercept(command);
    }
}
