package com.qtutils.client.features.warp;

import com.qtutils.client.chat.QtChat;
import com.qtutils.client.chat.ServerChat;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Holds back a command that moves the player to another server ({@code /warp <place>}, {@code /hub},
 * {@code /is}, {@code /island}) when it is sent within 3 seconds of joining a lobby on SkyBlock. A
 * warp to a place on the island the player is on, such as {@code /warp drag} in The End, stays on the
 * same server and always goes; the island is read from the tab list's Area line.
 * Hypixel answers such a command with "Couldn't warp you!" and restarts the wait, so it is not sent
 * at all. With Queue Warp on, the held-back command goes out by itself about 3.2 seconds after the
 * join instead, unless Golem Tools drops it because the golem reached stage 4 or 5 meanwhile, or you open a menu (your inventory, a chest or a SkyBlock menu, not the pause menu or the chat) while it waits. It
 * catches every command the game is about to send, so chat macros and keybinds are
 * held back too. It only decides when the game's own command goes out: it adds no packet of its own.
 */
public final class WarpCooldownFeature extends Feature {

    private static final long NANOS_PER_MILLI = 1_000_000L;
    //A short gap between lobbies is not leaving SkyBlock; this long without a world is
    private static final int LEFT_TICKS = 200;
    private static final String AREA_PREFIX = "Area:";

    private static WarpCooldownFeature instance;

    private final BooleanSetting queueWarp;
    private final BooleanSetting showMessage;
    private final WarpGate gate = new WarpGate();

    private boolean inSkyBlock;
    private int noWorldTicks;
    //What the warp rules were watching when the waiting warp was queued
    private List<WarpRule.QueuedWatch> queuedWatches = List.of();
    //The island the tab list names, null until this lobby's tab list has said it
    private String area;
    //The tab entry that held the Area line when the lobby was joined; until another one does, it may
    //still be the last lobby's
    private PlayerInfo staleAreaEntry;

    /**
     * Creates the feature.
     */
    public WarpCooldownFeature() {
        super("Warp Cooldown",
                "Holds back a warp sent within 3 seconds of joining a lobby, so Hypixel does not refuse it and restart the wait.",
                Category.CHAT, true);
        this.queueWarp = registerSetting(new BooleanSetting("Queue Warp",
                "Send a held-back warp by itself once the wait is over.", false));
        //It sends a command without a key press, which is automation
        queueWarp.markAyor();
        this.showMessage = registerSetting(new BooleanSetting("Show Message",
                "Tell you when a warp is held back or queued.", true));
        instance = this;
    }

    /**
     * Tells the feature a lobby was joined. Called when the server logs the player in.
     */
    public static void noteJoin() {
        WarpCooldownFeature feature = instance;
        if (feature == null) return;
        feature.gate.onJoin(nowMillis());
        feature.area = null;
        feature.staleAreaEntry = areaEntry(Minecraft.getInstance().getConnection());
    }

    /**
     * Asks whether a command the game is about to send must be held back, and tells the player or
     * queues it if so.
     *
     * @param command the command with or without its slash
     * @return {@code true} to drop the command instead of sending it
     */
    public static boolean intercept(String command) {
        WarpCooldownFeature feature = instance;
        if (feature == null || !feature.isEnabled()) return false;
        long now = nowMillis();
        if (!feature.gate.blocks(command, now, feature.inSkyBlock, feature.area)) return false;
        String bare = command.trim().startsWith("/") ? command.trim().substring(1) : command.trim();
        if (feature.queueWarp.getValue()) {
            long offset = ThreadLocalRandom.current().nextLong(WarpGate.QUEUE_EARLIEST_OFFSET, WarpGate.QUEUE_LATEST_OFFSET + 1);
            long due = feature.gate.queue(bare, offset);
            feature.queuedWatches = WarpRules.watchQueued();
            feature.say(String.format(Locale.ROOT, "Warp queued: /%s in %.1fs.", bare, (due - now) / 1000.0));
        } else {
            feature.say(String.format(Locale.ROOT, "Warp held back, try again in %.1fs.", feature.gate.remaining(now) / 1000.0));
        }
        return true;
    }

    private void say(String text) {
        if (showMessage.getValue()) QtChat.detail(text);
    }

    /**
     * Sends a queued warp when its time comes, and keeps track of whether the player is on
     * SkyBlock, which is read from the sidebar title.
     *
     * @param client the client
     */
    @Override
    public void onClientTick(Minecraft client) {
        if (client.level == null || client.player == null) {
            if (++noWorldTicks > LEFT_TICKS) {
                inSkyBlock = false;
                gate.cancelQueue();
            }
            return;
        }
        noWorldTicks = 0;
        Objective sidebar = client.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
        //No sidebar yet means the lobby is still loading, so the last answer stands
        if (sidebar != null) {
            Component title = sidebar.getDisplayName();
            inSkyBlock = title != null && title.getString().toUpperCase(Locale.ROOT).contains("SKYBLOCK");
        }
        readArea(client.getConnection());
        String cancelled = gate.hasQueued() ? WarpRules.cancelReason(queuedWatches) : null;
        if (cancelled != null) {
            gate.cancelQueue();
            QtChat.detail("Queued warp cancelled: " + cancelled + ".");
        }
        //Opening an inventory or any container menu while the warp waits means the player is doing something else
        if (gate.hasQueued() && client.gui.screen() instanceof AbstractContainerScreen<?>) {
            gate.cancelQueue();
            QtChat.detail("Queued warp cancelled: a menu was opened.");
        }
        String due = gate.takeDue(nowMillis());
        //A queued warp is the player's own command, sent through the same door as a typed one
        if (due != null && inSkyBlock) {
            ServerChat.sendCommand(due);
        }
    }

    //Keeps the island the tab list names, once it comes from this lobby
    private void readArea(ClientPacketListener connection) {
        PlayerInfo entry = areaEntry(connection);
        if (entry == null) {
            area = null;
            return;
        }
        if (entry == staleAreaEntry) return;
        staleAreaEntry = null;
        String text = entry.getTabListDisplayName().getString().trim();
        area = text.substring(AREA_PREFIX.length()).trim();
    }

    //The tab entry whose text starts with "Area:", or null
    private static PlayerInfo areaEntry(ClientPacketListener connection) {
        if (connection == null) return null;
        for (PlayerInfo entry : connection.getListedOnlinePlayers()) {
            Component name = entry.getTabListDisplayName();
            if (name != null && name.getString().trim().startsWith(AREA_PREFIX)) return entry;
        }
        return null;
    }

    /**
     * Drops a queued warp when the feature is turned off.
     */
    @Override
    protected void onDisable() {
        gate.cancelQueue();
    }

    private static long nowMillis() {
        return System.nanoTime() / NANOS_PER_MILLI;
    }
}
