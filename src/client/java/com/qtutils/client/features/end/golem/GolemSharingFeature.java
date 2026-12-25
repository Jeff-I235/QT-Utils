package com.qtutils.client.features.end.golem;

import com.google.gson.JsonObject;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.data.TabList;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.features.end.boss.FightClock;
import com.qtutils.client.features.util.ServerClock;
import com.qtutils.client.server.LobbyTopic;
import com.qtutils.client.server.LobbyTopics;
import com.qtutils.client.server.QtServer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;

/**
 * Tells the other QTUtils players in the lobby when stage 4 began, and hears it from them. Those who
 * do not share are not told either. It finds out about stage 4 itself, so the player shares it even
 * with Golem Tools off or its timer hidden. Golem Tools shows what is known.
 */
public final class GolemSharingFeature extends Feature implements LobbyTopic {

    private final SharedS4 stage4;
    private final Feature onlineStatus;
    private final Stage4Watch watch;
    private TabList tabList;
    private ClientLevel lastLevel;
    private ClientPacketListener lastConnection;

    /**
     * Creates the feature.
     *
     * @param stage4       what is known about stage 4
     * @param onlineStatus the feature whose check-in this goes along with
     */
    public GolemSharingFeature(SharedS4 stage4, Feature onlineStatus) {
        super("Golem Sharing",
                "Tells QTUtils players in your lobby when stage 4 began, and you what they know, for the S4 timer of Golem Tools.",
                Category.API, true);
        this.stage4 = stage4;
        this.onlineStatus = onlineStatus;
        this.watch = new Stage4Watch(ServerClock.shared(), stage4);
        observeTabList(tab -> tabList = tab);
        observeChat((text, now, hidden) -> watch.onChat(text, QtServer.now()));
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
    protected void onDisable() {
        forgetLobby();
    }

    //Runs after Golem Tools, which still needs the start when stage 5 is reached
    @Override
    public void onClientTick(Minecraft client) {
        if (client.level == null || client.player == null) {
            if (lastLevel != null) forgetLobby();
            return;
        }
        if (client.level != lastLevel) {
            //A new connection brings a new tab list, which cannot still show the old lobby
            ClientPacketListener connection = client.getConnection();
            watch.lobbyChanged(connection != lastConnection);
            lastLevel = client.level;
            lastConnection = connection;
        }
        watch.onTick(GolemStage.find(tabList.texts()), QtServer.now());
    }

    private void forgetLobby() {
        watch.lobbyChanged(false);
        lastLevel = null;
        lastConnection = null;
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
