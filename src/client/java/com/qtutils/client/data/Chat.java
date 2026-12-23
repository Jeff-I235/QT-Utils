package com.qtutils.client.data;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Incoming chat as plain text, read once per message and passed to everything that subscribed, in
 * the order it subscribed. Action bar text is not chat. Reading never changes a message.
 */
public final class Chat {

    private final List<ChatObserver> shown = new ArrayList<>();
    private final List<ChatObserver> cancelled = new ArrayList<>();

    Chat() {
    }

    //Subscribes to the messages that reach the screen
    public void observe(ChatObserver observer) {
        shown.add(observer);
    }

    //Subscribes to the messages another mod cancelled, such as the combo messages a chat cleaner removes
    public void observeHidden(ChatObserver observer) {
        cancelled.add(observer);
    }

    /**
     * Passes a message on.
     *
     * @param message the message
     * @param now     the current time in milliseconds
     * @param hidden  {@code true} if another mod cancelled it
     */
    public void receive(Component message, long now, boolean hidden) {
        String text = ChatFormatting.stripFormatting(message.getString());
        text = text == null ? "" : text.trim();
        for (ChatObserver observer : hidden ? cancelled : shown) observer.onChat(text, now, hidden);
    }
}
