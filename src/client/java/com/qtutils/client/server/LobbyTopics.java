package com.qtutils.client.server;

import com.qtutils.client.featuremanager.core.Guard;
import com.google.gson.JsonObject;
import com.qtutils.QTUtils;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The lobby topics features have added. The check-in goes through this and never names a feature.
 */
public final class LobbyTopics {

    private record Entry(Guard guard, LobbyTopic topic) {}

    private static final List<Entry> TOPICS = new CopyOnWriteArrayList<>();

    private LobbyTopics() {
    }

    public static void register(Guard guard, LobbyTopic topic) {
        TOPICS.add(new Entry(guard, topic));
    }

    public static boolean hasNews() {
        for (Entry entry : TOPICS) {
            if (entry.guard().test(entry.topic()::hasNews)) return true;
        }
        return false;
    }

    //Adds what the topics have to say to a check-in
    public static void addTo(JsonObject checkIn) {
        for (Entry entry : TOPICS) {
            JsonObject part = entry.guard().ask(null, entry.topic()::toSend);
            if (part != null) checkIn.add(entry.topic().name(), part);
        }
    }

    //Hands each topic its part of the answer to a check-in
    public static void answered(JsonObject answer) {
        handOver(answer, true);
    }

    //Hands each topic its part of what the server said by itself
    public static void heard(JsonObject news) {
        handOver(news, false);
    }

    //A part that cannot be read is the server's error, so it stops nothing
    private static void handOver(JsonObject answer, boolean toCheckIn) {
        for (Entry entry : TOPICS) {
            LobbyTopic topic = entry.topic();
            if (entry.guard().isStopped() || !(answer.get(topic.name()) instanceof JsonObject part)) continue;
            try {
                if (toCheckIn) topic.onAnswer(part);
                else topic.onNews(part);
            } catch (RuntimeException e) {
                QTUtils.LOGGER.warn("Could not read what the server said about {}: {}", topic.name(), e.toString());
            }
        }
    }
}
