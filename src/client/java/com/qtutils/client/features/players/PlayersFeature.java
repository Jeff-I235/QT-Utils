package com.qtutils.client.features.players;

import com.qtutils.client.QTUtilsClient;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.ConfigManager;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.data.Sidebar;
import com.qtutils.client.data.TabList;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;
import com.qtutils.client.gui.model.ChromaMath;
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
import java.util.function.IntUnaryOperator;

/**
 * Shows the names of QTUtils players in the tab list in the color each of them chose. Checking in with the server goes on
 * while this is switched off, so that players with the mod always see each other; the switch only
 * hides the colors.
 */
public final class PlayersFeature extends Feature {

    //Id of the message that says what is sent, saved with the dismissed prompts
    private static final String NOTICE = "qtutils_players";
    private static final int RGB = 0xFFFFFF;

    private final ColorSetting nameColor = registerSetting(new ColorSetting("Name Color",
            "The color of your name, for you and other QTUtils players.", GuiTheme.current()::accent));
    private final BooleanSetting chroma = registerSetting(new BooleanSetting("Chroma",
            "Show your name as a moving rainbow instead.", false));
    private final IntSetting chromaSpeed = registerSetting(new IntSetting("Chroma Speed",
            "How fast your name's rainbow moves, for you and other QTUtils players.",
            PlayerLook.NORMAL_SPEED, PlayerLook.MIN_SPEED, PlayerLook.MAX_SPEED, 10, "%"));

    private final PlayerService service = new PlayerService();
    private final KnownPlayers known = new KnownPlayers();
    private final CheckInTimer timer = new CheckInTimer();
    private ClientLevel lastLevel;
    private Sidebar sidebar;
    //Whether the server was told the player is online, so it can be told when they leave
    private boolean checkedIn;
    //The look the server was last sent, or null
    private PlayerLook sentLook;

    public PlayersFeature() {
        super("QTUtils Players",
                "See QTUtils players in the tab list by their name color. Turning this off only hides the colors for you.",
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
        boolean news = known.hasUnknown(names, now) || !ownLook().equals(sentLook);
        if (!timer.isDue(now, news) || !noticeShown()) return;
        checkIn(client, user, known.toAsk(names, now), now);
    }

    private PlayerLook ownLook() {
        return new PlayerLook(nameColor.getValue() & RGB, chroma.getValue(), chromaSpeed.getValue());
    }

    private void checkIn(Minecraft client, User user, List<String> asked, long now) {
        timer.checkedIn(now);
        checkedIn = true;
        PlayerLook look = ownLook();
        sentLook = look;
        PlayerService.Joiner joiner = serverId ->
                client.services().sessionService().joinServer(user.getProfileId(), user.getAccessToken(), serverId);
        service.checkIn(user.getName(), joiner, look, asked, online -> client.execute(() -> {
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
                "QTUtils players can see each other in the tab list. For that, your name, its color and the names in "
                        + "your tab list are sent to the QTUtils server while you play SkyBlock. They are never saved to disk.",
                "Open /qt", "/qt", "Open the QTUtils settings");
        if (shown) ConfigManager.save(QTUtilsClient.FEATURES);
        return shown;
    }

    /**
     * Colors the name in a tab list row if that player uses the mod, the way that player chose. The
     * player's own name counts.
     *
     * @param row      the row as the game would draw it
     * @param standard whether to use the closest of Minecraft's 16 colors, and no rainbow
     * @return the row to draw
     */
    Component decorate(Component row, boolean standard) {
        if (!isEnabled()) return row;
        PlayerRow.Found found = PlayerRow.find(row.getString());
        if (found == null) return row;
        boolean self = found.name().equalsIgnoreCase(Minecraft.getInstance().getUser().getName());
        PlayerLook look = self ? ownLook() : known.lookOf(found.name(), QtServer.now());
        if (look == null) return row;
        int color = look.rgbOr(GuiTheme.current().accent() & RGB);
        if (standard) return recolor(row, found, index -> StandardColor.nearest(color), false);
        if (!look.chroma()) return recolor(row, found, index -> color, false);
        long millis = System.currentTimeMillis();
        return recolor(row, found, index -> ChromaMath.color(millis, index, look.speed()) & RGB, true);
    }

    /**
     * Rebuilds a row with its name in other colors. The rest keeps its look.
     *
     * @param row       the row
     * @param name      where the name is
     * @param color     gives the color of a letter from its place in the name
     * @param perLetter whether the letters differ
     * @return the new row
     */
    private static Component recolor(Component row, PlayerRow.Found name, IntUnaryOperator color, boolean perLetter) {
        MutableComponent rebuilt = Component.empty();
        int[] position = {0};
        row.visit((style, text) -> {
            int from = Math.clamp(name.start() - position[0], 0, text.length());
            int to = Math.clamp(name.end() - position[0], 0, text.length());
            int first = position[0] + from - name.start();
            position[0] += text.length();
            append(rebuilt, text.substring(0, from), style);
            int step = perLetter ? 1 : Math.max(1, to - from);
            for (int at = from; at < to; at += step) {
                append(rebuilt, text.substring(at, at + step), style.withColor(color.applyAsInt(first + at - from)));
            }
            append(rebuilt, text.substring(to), style);
            return Optional.empty();
        }, Style.EMPTY);
        return rebuilt;
    }

    private static void append(MutableComponent line, String text, Style style) {
        if (!text.isEmpty()) line.append(Component.literal(text).setStyle(style));
    }
}
