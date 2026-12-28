package com.qtutils.client.features.chat;

import net.minecraft.client.multiplayer.chat.GuiMessage;

/**
 * The few calls the chat mixins make into the chat history feature. Static, because a mixin has
 * no way to be handed the feature. Every method does nothing, or returns Minecraft's own value,
 * while the feature is off or not yet created.
 */
public final class ChatHistoryHooks {

    private static ChatHistoryFeature feature;

    private ChatHistoryHooks() {
    }

    /**
     * Connects the hooks to the feature. Called once by the feature's constructor.
     *
     * @param instance the feature
     */
    static void bind(ChatHistoryFeature instance) {
        feature = instance;
    }

    /**
     * Called for every message about to be kept by the chat window.
     *
     * @param message the message
     */
    public static void messageStored(GuiMessage message) {
        ChatHistoryFeature active = active();
        if (active != null) active.guard().run(() -> active.onMessageStored(message));
    }

    /**
     * Called when the server asks the game to set the connection up again, before the new
     * connection exists.
     */
    public static void reconfigurationStarted() {
        ChatHistoryFeature active = active();
        if (active != null) active.guard().run(active::onReconfiguration);
    }

    /**
     * Called for every line the player sends, before it joins the up-arrow history.
     *
     * @param text the line, with a leading slash for a command
     */
    public static void sentMessage(String text) {
        ChatHistoryFeature active = active();
        if (active != null) active.guard().run(() -> active.onSent(text));
    }

    /**
     * Returns how many messages the chat window may keep.
     *
     * @param vanilla Minecraft's own limit
     * @return the limit to use
     */
    public static int messageLimit(int vanilla) {
        ChatHistoryFeature active = active();
        return active == null ? vanilla : active.historyLines();
    }

    /**
     * Returns how many wrapped lines the chat window may show.
     *
     * @param vanilla Minecraft's own limit
     * @return the limit to use
     */
    public static int lineLimit(int vanilla) {
        ChatHistoryFeature active = active();
        return active == null ? vanilla : active.historyLines();
    }

    /**
     * Returns how many sent lines the up-arrow history may keep.
     *
     * @param vanilla Minecraft's own limit
     * @return the limit to use
     */
    public static int sentLimit(int vanilla) {
        ChatHistoryFeature active = active();
        return active == null ? vanilla : active.sentLines();
    }

    private static ChatHistoryFeature active() {
        ChatHistoryFeature current = feature;
        return current != null && current.isEnabled() ? current : null;
    }
}
