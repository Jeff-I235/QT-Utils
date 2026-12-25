package com.qtutils.client.server;

import com.google.gson.JsonObject;
import com.qtutils.QTUtils;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The lobby topics features have added. The check-in goes through this and never names a feature.
 */
public final class LobbyTopics {

    private static final List<LobbyTopic> TOPICS = new CopyOnWriteArrayList<>();

    private LobbyTopics() {
    }

    public static void register(LobbyTopic topic) {
        TOPICS.add(topic);
    }

    public static boolean hasNews() {
        for (LobbyTopic topic : TOPICS) {
            if (topic.hasNews()) return true;
        }
        return false;
    }

    //Adds what the topics have to say to a check-in
    public static void addTo(JsonObject checkIn) {
        for (LobbyTopic topic : TOPICS) {
            JsonObject part = topic.toSend();
            if (part != null) checkIn.add(topic.name(), part);
        }
    }

    public static void left() {
        for (LobbyTopic topic : TOPICS) topic.onLeave();
    }

    //Hands each topic its part of the answer
    public static void answered(JsonObject answer) {
        for (LobbyTopic topic : TOPICS) {
            if (!(answer.get(topic.name()) instanceof JsonObject part)) continue;
            try {
                topic.onAnswer(part);
            } catch (RuntimeException e) {
                QTUtils.LOGGER.warn("Could not read what the server said about {}: {}", topic.name(), e.toString());
            }
        }
    }
}
