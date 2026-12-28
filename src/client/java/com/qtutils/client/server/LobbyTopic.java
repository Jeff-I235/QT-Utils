package com.qtutils.client.server;

import com.google.gson.JsonObject;

/**
 * Something the QTUtils players in one lobby tell each other through the server. It goes along with
 * the check-in of QTUtils Players. Every method is called on the game thread.
 */
public interface LobbyTopic {

    //The name of its part in the check-in and in the answer, which the server knows
    String name();

    //Whether there is something to tell that should not wait for the next regular check-in
    boolean hasNews();

    //What to send now, which also counts as told, or null to leave it out
    JsonObject toSend();

    //What the server answered to a check-in, only while the player is still in the lobby it is about
    void onAnswer(JsonObject answer);

    //The same without a check-in, when something changed. It does not mean that the server got what was sent last
    default void onNews(JsonObject news) {
        onAnswer(news);
    }
}
