package com.qtutils.client.chat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * The one place QTUtils sends something to the server as the player. Everything else in
 * {@link QtChat} only shows text locally. Every send in the mod goes through here, so a feature
 * never touches the connection itself and a missing connection is handled once.
 */
public final class ServerChat {

    private ServerChat() {
    }

    /**
     * Sends a command to the server as if the player typed it.
     *
     * @param command the command without its leading slash, such as {@code ac Hello}
     * @return {@code true} if it was sent, {@code false} when there is no connection
     */
    public static boolean sendCommand(String command) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.connection == null) return false;
        player.connection.sendCommand(command);
        return true;
    }

    /**
     * Tells whether commands can be sent right now.
     *
     * @return {@code true} when the player is connected
     */
    public static boolean isConnected() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.connection != null;
    }
}
