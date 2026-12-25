package com.qtutils.client.features.end.golem;

import com.google.gson.JsonObject;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.features.end.boss.FightClock;
import com.qtutils.client.server.LobbyTopic;
import com.qtutils.client.server.LobbyTopics;
import com.qtutils.client.server.QtServer;

/**
 * Tells the other QTUtils players in the lobby when stage 4 began, and hears it from them. Those who
 * do not share are not told either. Golem Tools finds it out and shows it.
 */
public final class GolemSharingFeature extends Feature implements LobbyTopic {

    private final SharedS4 stage4;
    private final Feature onlineStatus;

    /**
     * Creates the feature.
     *
     * @param stage4       what is known about stage 4
     * @param onlineStatus the feature whose check-in this goes along with
     */
    public GolemSharingFeature(SharedS4 stage4, Feature onlineStatus) {
        super("Golem Sharing",
                "Tells QTUtils players in your lobby when stage 4 began, and shows you what they know. Needs Golem Tools.",
                Category.API, true);
        this.stage4 = stage4;
        this.onlineStatus = onlineStatus;
        LobbyTopics.register(this);
    }

    @Override
    public String getPageTitle() {
        return "Golem";
    }

    @Override
    public String getSwitchName() {
        return "Share Stage 4 Timer";
    }

    @Override
    public Feature getRequirement() {
        return onlineStatus;
    }

    @Override
    protected void onEnable() {
        stage4.tellAgain();
    }

    @Override
    protected void onDisable() {
        stage4.forgetOthers();
    }

    @Override
    public void onLeave() {
        stage4.forgetOthers();
    }

    @Override
    public String name() {
        return "golem";
    }

    @Override
    public boolean hasNews() {
        return isEnabled() && stage4.hasNews();
    }

    @Override
    public JsonObject toSend() {
        if (!isEnabled()) return null;
        stage4.told();
        JsonObject golem = new JsonObject();
        if (stage4.stage() != SharedS4.UNKNOWN) golem.addProperty("stage", stage4.stage());
        SharedS4.Start own = stage4.own();
        if (own != null) {
            golem.addProperty("age", Math.max(0, QtServer.now() - own.startedAt()));
            golem.addProperty("seen", own.seen());
        }
        return golem;
    }

    @Override
    public void onAnswer(JsonObject answer) {
        if (!isEnabled()) return;
        long age = answer.get("age").getAsLong();
        boolean seen = answer.get("seen").getAsBoolean();
        stage4.hear(new SharedS4.Start(QtServer.now() - age, seen));
        if (DebugMode.isEnabled()) {
            QtChat.detail("Stage 4 from other players: " + FightClock.formatMinutes(age) + (seen ? "" : ", since one arrived"));
        }
    }
}
