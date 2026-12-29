package com.qtutils.client.features.lists;

import com.qtutils.client.chat.QtChat;
import com.qtutils.client.data.GameData;
import com.qtutils.client.data.TabList;
import com.qtutils.client.features.players.LobbyId;
import com.qtutils.client.features.players.PlayerRow;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.hud.HudRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/**
 * Tells the player when someone on their Players list is in the lobby, joins it or leaves it. The names come from the tab
 * list and stay in the game.
 */
public final class PlayerAlerts {

    private static final int LOOK_TICKS = 10;
    private static final long TITLE_MILLIS = 3_000;
    private static final float TITLE_SCALE = 2f;
    //The most of the screen's width a title takes
    private static final float MAX_WIDTH = 0.8f;

    private static final LobbyWatch LOBBY = new LobbyWatch();
    private static ClientLevel lastLevel;
    private static int ticks;
    private static Component title;
    private static long titleAt;

    private PlayerAlerts() {
    }

    public static void tick(Minecraft client) {
        long now = System.currentTimeMillis();
        if (client.level != lastLevel) {
            lastLevel = client.level;
            LOBBY.lobbyChanged(now);
        }
        if (client.level == null || ++ticks % LOOK_TICKS != 0) return;
        List<WatchedPlayer> players = ListStore.shared().players();
        if (players.isEmpty()) return;
        TabList tab = GameData.shared().tabList();
        List<String> names = new ArrayList<>();
        for (String row : tab.texts()) {
            PlayerRow.Found found = PlayerRow.find(row);
            if (found != null) names.add(found.name());
        }
        for (LobbyWatch.Change change : LOBBY.look(LobbyId.find(tab.texts()), names, now)) {
            WatchedPlayer player = WatchedPlayer.find(players, change.name());
            if (player == null || !player.on) continue;
            if (change.kind() == LobbyWatch.Kind.LEFT ? player.leave : player.join) tell(client, player, change, now);
        }
    }

    //Whether a player on the list is in this lobby
    public static boolean isHere(WatchedPlayer player) {
        return LOBBY.isHere(player.name);
    }

    private static void tell(Minecraft client, WatchedPlayer player, LobbyWatch.Change change, long now) {
        String what = switch (change.kind()) {
            case ALREADY_HERE -> " is in this lobby";
            case JOINED -> " joined your lobby";
            case LEFT -> " left your lobby";
        };
        if (player.alert.inChat()) {
            MutableComponent line = QtChat.line("").append(name(change.name()))
                    .append(Component.literal(what + ".").withStyle(QtChat.TEXT_COLOR));
            if (!player.note.isEmpty()) line.append(Component.literal(" (" + player.note + ")").withStyle(ChatFormatting.DARK_GRAY));
            QtChat.send(line);
        }
        if (player.alert.asTitle()) {
            title = Component.empty().append(name(change.name())).append(Component.literal(what).withStyle(ChatFormatting.WHITE));
            titleAt = now;
        }
        if (player.sound) client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f));
    }

    private static MutableComponent name(String name) {
        return Component.literal(name).withStyle(style -> style.withColor(GuiTheme.current().accent() & 0xFFFFFF).withBold(true));
    }

    //Draws the title while it lasts. Called once a frame
    public static void draw(GuiGraphicsExtractor graphics) {
        if (title == null || HudRenderer.isEditing()) return;
        if (System.currentTimeMillis() - titleAt > TITLE_MILLIS) {
            title = null;
            return;
        }
        Font font = Minecraft.getInstance().font;
        graphics.pose().pushMatrix();
        graphics.pose().translate(graphics.guiWidth() / 2f, graphics.guiHeight() * 0.27f);
        float scale = Math.min(TITLE_SCALE, graphics.guiWidth() * MAX_WIDTH / Math.max(1, font.width(title)));
        graphics.pose().scale(scale, scale);
        graphics.centeredText(font, title, 0, -font.lineHeight / 2, 0xFFFFFFFF);
        graphics.pose().popMatrix();
    }
}
