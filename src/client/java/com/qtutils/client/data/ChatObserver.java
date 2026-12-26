package com.qtutils.client.data;

//Something that wants to read incoming chat messages
@FunctionalInterface
public interface ChatObserver {

    /**
     * Called for each chat message.
     *
     * @param text   the message without formatting
     * @param now    the current time in milliseconds
     * @param hidden {@code true} if a feature or another mod cancelled the message before it reached the screen
     */
    void onChat(String text, long now, boolean hidden);
}
