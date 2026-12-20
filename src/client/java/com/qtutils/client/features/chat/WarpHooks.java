package com.qtutils.client.features.chat;

import com.qtutils.client.features.golem.GolemFeature;

/**
 * The one place a command the game is about to send is checked before it goes: Golem Tools'
 * stage 4 confirmation first, then the Warp Cooldown. Either can hold it back; neither sends
 * anything in its place.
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
        return GolemFeature.interceptWarp(command) || WarpCooldownFeature.intercept(command);
    }
}
