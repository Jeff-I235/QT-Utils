package com.qtutils.client.features.players;

import com.qtutils.client.QTUtilsClient;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.ConfigManager;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.data.Sidebar;
import com.qtutils.client.data.TabList;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.server.QtServer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Colors the names of other QTUtils players in the tab list. Checking in with the server goes on
 * while this is switched off, so that players with the mod always see each other; the switch only
 * hides the colors.
 */
public final class PlayersFeature extends Feature {

    //Id of the message that says what is sent, saved with the dismissed prompts
    private static final String NOTICE = "qtutils_players";
    private static final int RGB = 0xFFFFFF;

    private final ColorSetting nameColor = registerSetting(new ColorSetting("Name Color",
            "The color of QTUtils players in the tab list.", GuiTheme.current()::accent));

    private final PlayerService service = new PlayerService();
    private final KnownPlayers known = new KnownPlayers();
    private final CheckInTimer timer = new CheckInTimer();
    private ClientLevel lastLevel;
    private Sidebar sidebar;
    //Whether the server was told the player is online, so it can be told when they leave
    private boolean checkedIn;

    public PlayersFeature() {
        super("QTUtils Players",
                "Color the names of other QTUtils players in the tab list. Turning this off only hides the colors.",
                Category.RENDER, true);
        //Handed over before the tab list, and read only when a check-in is possible
        observeSidebar(current -> sidebar = current);
        observeTabList(this::readTabList);
        TabNameHooks.bind(this);
    }

    @Override
    public boolean tracksWhileDisabled() {
        return true;
    }

    @Override
    public void onClientTick(Minecraft client) {
        if (client.level != lastLevel) {
            lastLevel = client.level;
            timer.lobbyChanged(QtServer.now());
        }
        if (checkedIn && client.getConnection() == null) {
            checkedIn = false;
            service.leave();
        }
    }

    private void readTabList(TabList tabList) {
        Minecraft client = Minecraft.getInstance();
        long now = QtServer.now();
        if (client.player == null || client.level != lastLevel) return;
        if (!service.isReady(now) || !timer.shouldLook(now) || !sidebar.isSkyBlock()) return;

        User user = client.getUser();
        Set<String> names = new LinkedHashSet<>();
        for (String row : tabList.texts()) {
            PlayerRow.Found found = PlayerRow.find(row);
            if (found != null && !found.name().equalsIgnoreCase(user.getName())) names.add(found.name());
        }
        if (!timer.isDue(now, known.hasUnknown(names, now)) || !noticeShown()) return;
        checkIn(client, user, known.toAsk(names, now), now);
    }

    private void checkIn(Minecraft client, User user, List<String> asked, long now) {
        timer.checkedIn(now);
        checkedIn = true;
        PlayerService.Joiner joiner = serverId ->
                client.services().sessionService().joinServer(user.getProfileId(), user.getAccessToken(), serverId);
        service.checkIn(user.getName(), joiner, asked, online -> client.execute(() -> {
            known.answered(asked, online, QtServer.now());
            if (DebugMode.isEnabled()) {
                QtChat.detail("Checked in: asked about " + asked.size() + " players, " + online.size() + " use QTUtils.");
            }
        }));
    }

    //Nothing is sent before the player was told what is
    private static boolean noticeShown() {
        if (QtChat.dismissedPrompts().contains(NOTICE)) return true;
        boolean shown = QtChat.tipOnce(NOTICE,
                "QTUtils players can see each other in the tab list. For that, your name and the names in your tab "
                        + "list are sent to the QTUtils server while you play SkyBlock. They are never saved to disk.",
                "Open /qt", "/qt", "Open the QTUtils settings");
        if (shown) ConfigManager.save(QTUtilsClient.FEATURES);
        return shown;
    }

    /**
     * Colors the name in a tab list row if that player uses the mod. The player's own name counts.
     *
     * @param row the row as the game would draw it
     * @return the row to draw
     */
    Component decorate(Component row) {
        if (!isEnabled()) return row;
        PlayerRow.Found found = PlayerRow.find(row.getString());
        if (found == null) return row;
        boolean self = found.name().equalsIgnoreCase(Minecraft.getInstance().getUser().getName());
        if (!self && !known.isOnline(found.name(), QtServer.now())) return row;
        return recolor(row, found.start(), found.end(), nameColor.getValue() & RGB);
    }

    //Rebuilds a row with another color between two places in its text. The rest keeps its look
    private static Component recolor(Component row, int start, int end, int color) {
        MutableComponent rebuilt = Component.empty();
        int[] position = {0};
        row.visit((style, text) -> {
            int from = Math.clamp(start - position[0], 0, text.length());
            int to = Math.clamp(end - position[0], 0, text.length());
            position[0] += text.length();
            append(rebuilt, text.substring(0, from), style);
            append(rebuilt, text.substring(from, to), style.withColor(color));
            append(rebuilt, text.substring(to), style);
            return Optional.empty();
        }, Style.EMPTY);
        return rebuilt;
    }

    private static void append(MutableComponent line, String text, Style style) {
        if (!text.isEmpty()) line.append(Component.literal(text).setStyle(style));
    }
}
