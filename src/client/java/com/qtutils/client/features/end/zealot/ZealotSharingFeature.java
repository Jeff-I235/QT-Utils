package com.qtutils.client.features.end.zealot;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.features.end.golem.GolemStage;
import com.qtutils.client.features.players.OnlineFeature;
import com.qtutils.client.server.LobbyTopic;
import com.qtutils.client.server.LobbyTopics;

import java.util.Locale;

/**
 * Tells the server which Zealots the player saw dying, once another QTUtils player is or was in the lobby, and gets the
 * total of all of them back. Those who do not share get none. It works with Lobby Zealots off too, which shows the total.
 */
public final class ZealotSharingFeature extends Feature implements LobbyTopic {

    private final LobbyZealotsFeature lobbyZealots;
    private final OnlineFeature online;

    /**
     * Creates the feature.
     *
     * @param lobbyZealots counts the kills and shows the total
     * @param online       the feature whose check-in this goes along with
     */
    public ZealotSharingFeature(LobbyZealotsFeature lobbyZealots, OnlineFeature online) {
        super("Zealot Sharing", "Counts Zealot kills together with QTUtils players in your lobby, for a better Lobby Zealots count.",
                Category.API, true);
        this.lobbyZealots = lobbyZealots;
        this.online = online;
        lobbyZealots.shareWhile(this::isEnabled);
        LobbyTopics.register(guard(), this);
    }

    @Override
    public String getPageTitle() {
        return "Zealots";
    }

    @Override
    public String getSwitchName() {
        return "Share Zealot Kills";
    }

    @Override
    public Feature getRequirement() {
        return online;
    }

    @Override
    protected void onDisable() {
        if (lobbyZealots.isEnabled()) lobbyZealots.zealots().tally().forgetOthers();
        else lobbyZealots.forgetLobby();
    }

    @Override
    public String name() {
        return "zealots";
    }

    //Someone came to a lobby the player has been watching. After that the regular check-ins do
    @Override
    public boolean hasNews() {
        return isEnabled() && online.hasCompany() && zealots().stage() != null && zealots().tally().isUntold();
    }

    @Override
    public JsonObject toSend() {
        GolemStage stage = zealots().stage();
        if (!isEnabled() || stage == null) return null;
        JsonObject sent = new JsonObject();
        sent.addProperty("map", UnseenKills.MAP_VERSION);
        sent.addProperty("stage", counting(stage));
        //Nobody to count together with, so this only asks what those who left had seen
        if (!online.hasCompany() && !zealots().tally().isTogether()) {
            zealots().tally().tellNothing();
            return sent;
        }
        sent.addProperty("whole", zealots().sawBegin());
        JsonArray slots = new JsonArray();
        for (ZealotTally.Slot slot : zealots().tally().tell()) slots.add(json(slot));
        sent.add("slots", slots);
        return sent;
    }

    private static JsonObject json(ZealotTally.Slot slot) {
        JsonArray view = new JsonArray();
        JsonArray kills = new JsonArray();
        for (int square = 0; square < slot.squares(); square++) {
            view.add(slot.view(square));
            kills.add(slot.kills(square));
        }
        JsonObject json = new JsonObject();
        json.addProperty("slot", slot.number());
        json.addProperty("seconds", slot.seconds());
        json.add("view", view);
        json.add("kills", kills);
        json.addProperty("more", slot.more());
        return json;
    }

    @Override
    public void onAnswer(JsonObject answer) {
        take(answer, true);
    }

    @Override
    public void onNews(JsonObject news) {
        take(news, false);
    }

    private void take(JsonObject answer, boolean toCheckIn) {
        GolemStage stage = zealots().stage();
        //The stage can have ended while the answer was on its way
        if (!isEnabled() || stage == null || answer.get("stage").getAsInt() != counting(stage)) return;
        int kills = answer.has("kills") ? answer.get("kills").getAsInt() : -1;
        long since = answer.get("since").getAsLong();
        long until = answer.get("until").getAsLong();
        boolean whole = answer.get("whole").getAsBoolean();
        if (toCheckIn) zealots().tally().answered(since, until, kills, whole);
        else zealots().tally().heard(since, until, kills, whole);
        zealots().refresh();
        if (kills >= 0 && DebugMode.isEnabled()) {
            QtChat.detail(String.format(Locale.ROOT, "Zealots with other players: %,d, alone %,d.", zealots().total(),
                    zealots().tally().seen() + zealots().tally().unseen()));
        }
    }

    private LobbyZealots zealots() {
        return lobbyZealots.zealots();
    }

    //Kills while the golem is up are for the next one's first stage
    private static int counting(GolemStage stage) {
        return stage == GolemStage.SUMMONED ? GolemStage.RESTING.index() : stage.index();
    }
}
