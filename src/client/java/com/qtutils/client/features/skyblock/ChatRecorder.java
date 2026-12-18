package com.qtutils.client.features.skyblock;

import com.qtutils.client.features.util.ChatObserver;

/** Writes every chat message to the recording, marking the ones another mod hid. */
final class ChatRecorder implements ChatObserver {

    private final ZealotRecorder recorder;

    /**
     * Creates the observer.
     *
     * @param recorder the recording to write to
     */
    ChatRecorder(ZealotRecorder recorder) {
        this.recorder = recorder;
    }

    /**
     * Writes a message.
     *
     * @param text   the message without formatting
     * @param now    the current time in milliseconds
     * @param hidden {@code true} if another mod cancelled the message
     */
    @Override
    public void onChat(String text, long now, boolean hidden) {
        String type = hidden ? "CHATHIDDEN" : "CHAT";
        recorder.log(now, type, text);
    }
}
