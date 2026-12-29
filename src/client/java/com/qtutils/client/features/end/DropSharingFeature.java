package com.qtutils.client.features.end;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.features.end.boss.BossEvents.Boss;
import com.qtutils.client.features.players.OnlineFeature;
import com.qtutils.client.hud.RareDrop;
import com.qtutils.client.hud.RareDropAlert;
import com.qtutils.client.server.LobbyTopic;
import com.qtutils.client.server.LobbyTopics;
import com.qtutils.client.server.QtServer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.item.ItemStack;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Tells the other QTUtils players in the lobby about the player's rare drops from the golem and the dragons, and shows
 * theirs in chat. Those who do not share hear of none. It works with the Rare Drop Alerts off too.
 */
public final class DropSharingFeature extends Feature implements LobbyTopic {

    //What /qt raredroptest sharing sends. Only shown in debug mode, so nobody takes it for a real drop
    private static final RareDrop TEST = new RareDrop("test_drop", "Test Drop", 0xAAAAAA, false, () -> ItemStack.EMPTY);

    private final OnlineFeature online;
    private final SharedDrops drops = new SharedDrops(ThreadLocalRandom.current().nextLong(1_000_000_000_000L));
    private final BooleanSetting showOthers;
    private ClientLevel lastLevel;

    /**
     * Creates the feature.
     *
     * @param end    knows about the deaths of the bosses and their loot
     * @param online the feature whose check-in this goes along with
     */
    public DropSharingFeature(EndServices end, OnlineFeature online) {
        super("Drop Sharing", "Tells QTUtils players in your lobby when you get a rare drop from the golem or a dragon.",
                Category.API, true);
        this.online = online;
        this.showOthers = registerSetting(new BooleanSetting("Show Others' Rare Drops", "Shows theirs in your chat.", true));
        end.golemLoot().onDrop(guard().consumer(drop -> found(drop.item().key())));
        end.dragonLoot().onDrop(guard().consumer(drop -> found(drop.item().key())));
        end.bosses().onDeath(Boss.GOLEM, guard().consumer(death -> bossDied()));
        end.bosses().onDeath(Boss.DRAGON, guard().consumer(death -> bossDied()));
        LobbyTopics.register(guard(), this);
    }

    @Override
    public String getPageTitle() {
        return "Rare Drops";
    }

    @Override
    public String getSwitchName() {
        return "Share Rare Drops";
    }

    @Override
    public Feature getRequirement() {
        return online;
    }

    //Asks for the others' drops soon, unless the server tells of them by itself
    private void bossDied() {
        if (!online.isLive()) drops.bossDied(QtServer.now());
    }

    private void found(String item) {
        if (isEnabled() && RareDrops.byId(item) != null) drops.found(item, QtServer.now());
    }

    //Sends a drop that only players in debug mode see. False if there is nobody to send it to
    public boolean sendTest() {
        if (!isEnabled() || !online.hasCompany()) return false;
        drops.found(TEST.id(), QtServer.now());
        return true;
    }

    @Override
    protected void onDisable() {
        drops.lobbyChanged(QtServer.now());
    }

    @Override
    public void onClientTick(Minecraft client) {
        if (client.level == lastLevel) return;
        lastLevel = client.level;
        drops.lobbyChanged(QtServer.now());
    }

    @Override
    public String name() {
        return "drops";
    }

    @Override
    public boolean hasNews() {
        return isEnabled() && online.hasCompany() && drops.hasNews(QtServer.now());
    }

    @Override
    public JsonObject toSend() {
        if (!isEnabled()) return null;
        JsonObject sent = new JsonObject();
        //Nobody to tell
        if (!online.hasCompany()) return sent;
        long now = QtServer.now();
        JsonArray list = new JsonArray();
        for (SharedDrops.Own own : drops.tell(now)) {
            JsonObject drop = new JsonObject();
            drop.addProperty("number", own.number());
            drop.addProperty("item", own.item());
            drop.addProperty("age", Math.max(0, now - own.at()));
            list.add(drop);
        }
        if (!list.isEmpty()) sent.add("list", list);
        return sent;
    }

    @Override
    public void onAnswer(JsonObject answer) {
        if (!isEnabled()) return;
        for (JsonElement element : answer.getAsJsonArray("list")) {
            JsonObject heard = element.getAsJsonObject();
            boolean isNew = drops.hear(heard.get("id").getAsLong(), heard.get("age").getAsLong(), QtServer.now());
            RareDrop drop = lookOf(heard.get("item").getAsString());
            if (isNew && drop != null && showOthers.getValue()) RareDropAlert.announce(heard.get("player").getAsString(), drop);
        }
    }

    //A newer version may share drops this one does not know
    private static RareDrop lookOf(String item) {
        return DebugMode.isEnabled() && item.equals(TEST.id()) ? TEST : RareDrops.byId(item);
    }
}
