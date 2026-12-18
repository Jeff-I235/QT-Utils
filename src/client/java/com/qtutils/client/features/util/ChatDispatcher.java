package com.qtutils.client.features.util;

import java.util.ArrayList;
import java.util.List;

/** Passes each chat message to every observer, in the order they were added. */
public final class ChatDispatcher {

    private final List<ChatObserver> observers = new ArrayList<>();

    /** Creates a dispatcher with no observers. */
    public ChatDispatcher() {
    }

    /**
     * Adds an observer.
     *
     * @param observer the observer to call from now on
     */
    public void add(ChatObserver observer) {
        observers.add(observer);
    }

    /**
     * Passes a message to every observer.
     *
     * @param text   the message without formatting
     * @param now    the current time in milliseconds
     * @param hidden {@code true} if another mod cancelled the message
     */
    public void dispatch(String text, long now, boolean hidden) {
        for (ChatObserver observer : observers) {
            observer.onChat(text, now, hidden);
        }
    }
}
