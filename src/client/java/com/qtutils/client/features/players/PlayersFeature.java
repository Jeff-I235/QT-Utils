package com.qtutils.client.features.players;

import com.google.gson.JsonObject;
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
import com.qtutils.client.gui.model.ChromaMath;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.server.LobbyTopics;
import com.qtutils.client.server.QtServer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Puts a QT tag behind the names of QTUtils players in the tab list, in the colors each of them
 * chose. While this is off the mod does not check in with the server: nothing is sent, and the
 * player neither sees the others nor is seen.
 */
public final class PlayersFeature extends Feature {

    //Id of the message that says what is sent, saved with the dismissed prompts. A new one when that changes
    private static final String NOTICE = "qtutils_online_status";
    private static final int RGB = 0xFFFFFF;
    //Changing lobbies drops the connection for a moment too
    private static final long LEFT_AFTER_MS = 10_000;
    private static final long CONNECTED = -1;

    private final BooleanSetting showPlayers = registerSetting(new BooleanSetting("Show Online Players",
            "Turning this off only hides the QTs for you.", true));
    private final ColorSetting color = registerSetting(new ColorSetting("QT Color",
            "What everyone sees behind your name.", GuiTheme.current()::accent).key("name_color"));

    private final PlayerService service = new PlayerService();
    private final KnownPlayers known = new KnownPlayers();
    private final CheckInTimer timer = new CheckInTimer();
    private final SavedRows savedRows = new SavedRows();
    private ClientLevel lastLevel;
    private Sidebar sidebar;
    //Whether the server was told the player is online, so it can be told when they leave
    private boolean checkedIn;
    //When the connection was gone first, or CONNECTED
    private long goneSince = CONNECTED;
    //The look and the lobby the server was last sent, or null
    private PlayerLook sentLook;
    private String sentLobby;
    //Changes the plain one-color look before it is used
    private UnaryOperator<PlayerLook> style = UnaryOperator.identity();

    public PlayersFeature() {
        super("QTUtils Players",
                "Shows a QT behind the names of QTUtils players in your lobby, and shows them yours. While this is off, nothing is sent.",
                Category.API, true);
        //Handed over before the tab list, and read only when a check-in is possible
        observeSidebar(current -> sidebar = current);
        observeTabList(this::readTabList);
        TabNameHooks.bind(this);
    }

    @Override
    public String getSwitchName() {
        return "Online Status";
    }

    //The player's own color, as RGB
    int color() {
        return color.getValue() & RGB;
    }

    void styleWith(UnaryOperator<PlayerLook> style) {
        this.style = style;
    }

    //Tells the server at once, and starts over when switched on again
    @Override
    protected void onDisable() {
        if (checkedIn) service.leave();
        checkedIn = false;
        goneSince = CONNECTED;
        lastLevel = null;
        known.answered(Map.of(), QtServer.now());
        LobbyTopics.left();
    }

    @Override
    public void onClientTick(Minecraft client) {
        long now = QtServer.now();
        if (client.level != lastLevel) {
            lastLevel = client.level;
            timer.lobbyChanged(now);
            known.lobbyChanged();
        }
        if (client.getConnection() != null) {
            goneSince = CONNECTED;
        } else if (goneSince == CONNECTED) {
            goneSince = now;
        } else if (checkedIn && now - goneSince >= LEFT_AFTER_MS) {
            checkedIn = false;
            service.leave();
        }
    }

    private void readTabList(TabList tabList) {
        Minecraft client = Minecraft.getInstance();
        long now = QtServer.now();
        if (client.player == null || client.level != lastLevel) return;
        if (LobbyTopics.hasNews()) timer.hurry();
        if (!service.isReady(now) || !timer.shouldLook(now) || !sidebar.isSkyBlock()) return;
        String lobby = LobbyId.find(tabList.texts());
        if (lobby == null) return;

        User user = client.getUser();
        known.look(otherPlayers(tabList, user.getName()), now);
        boolean news = known.hasNewcomer(now) || !lobby.equals(sentLobby) || !ownLook().equals(sentLook);
        if (!timer.isDue(now, news) || !noticeShown()) return;
        if (service.isLoggedIn()) {
            checkIn(client, lobby, now);
        } else {
            service.logIn(user.getName(), serverId ->
                    client.services().sessionService().joinServer(user.getProfileId(), user.getAccessToken(), serverId));
        }
    }

    //Only to notice when someone joins; the names stay here
    private static Set<String> otherPlayers(TabList tabList, String self) {
        Set<String> names = new HashSet<>();
        for (String row : tabList.texts()) {
            PlayerRow.Found found = PlayerRow.find(row);
            if (found != null && !found.name().equalsIgnoreCase(self)) names.add(found.name());
        }
        return names;
    }

    private PlayerLook ownLook() {
        return style.apply(new PlayerLook(color(), color(), false, PlayerLook.NORMAL_SPEED));
    }

    private void checkIn(Minecraft client, String lobby, long now) {
        ClientLevel level = client.level;
        PlayerLook look = ownLook();
        long clock = Math.max(0, level.getOverworldClockTime());
        JsonObject body = new JsonObject();
        body.addProperty("lobby", lobby);
        //Lobby ids can be guessed; this shows the server that the player is really in it
        body.addProperty("clock", clock);
        body.addProperty("color", PlayerLook.hex(look.rgb()));
        body.addProperty("secondary", PlayerLook.hex(look.secondary()));
        body.addProperty("chroma", look.chroma());
        body.addProperty("speed", look.speed());
        LobbyTopics.addTo(body);

        timer.checkedIn(now);
        known.checkedIn(now);
        checkedIn = true;
        sentLook = look;
        sentLobby = lobby;
        service.checkIn(body, answer -> client.execute(() -> {
            if (!isEnabled()) {
                //Switched off while this was on its way
                service.leave();
                return;
            }
            known.answered(answer.online(), QtServer.now());
            if (client.level == level) LobbyTopics.answered(answer.body());
            if (DebugMode.isEnabled()) {
                QtChat.detail("Checked in: lobby " + lobby + ", clock " + clock + ", " + answer.online().size() + " others use QTUtils.");
            }
        }), () -> client.execute(timer::hurry));
    }

    //Nothing is sent before the player was told what is
    private static boolean noticeShown() {
        if (QtChat.dismissedPrompts().contains(NOTICE)) return true;
        boolean shown = QtChat.tipOnce(NOTICE,
                "QTUtils players in one lobby can see each other in the tab list and share the golem's stage 4 timer. For that, "
                        + "your name, how your QT looks, the lobby you are in and its golem stage are sent to the QTUtils server "
                        + "while you play SkyBlock. They are never saved to disk. You can turn this off under API in the settings.",
                "Open /qt", "/qt", "Open the QTUtils settings");
        if (shown) ConfigManager.save(QTUtilsClient.FEATURES);
        return shown;
    }

    /**
     * Puts the tag behind the name in a tab list row if that player uses the mod, the way that
     * player chose. The player's own name counts.
     *
     * @param row      the row as the game would draw it
     * @param standard whether to use the closest of Minecraft's 16 colors, without movement
     * @return the row to draw
     */
    Component decorate(Component row, boolean standard) {
        if (!isEnabled() || !showPlayers.getValue()) return row;
        PlayerRow.Found found = PlayerRow.find(row.getString());
        if (found == null) return row;
        PlayerLook look = lookOf(found.name());
        return look == null ? row : withTag(row, found.end(), look, standard);
    }

    //Draws the tag another mod's saved row already has in its color of this moment
    Component recolor(Component row) {
        if (!isEnabled() || !showPlayers.getValue()) return row;
        SavedRows.Row saved = savedRows.get(row);
        if (saved == null) return row;
        PlayerLook look = lookOf(saved.name());
        if (look == null) return row;
        MutableComponent rebuilt = Component.empty().append(saved.before());
        appendTag(rebuilt, look, false);
        return rebuilt.append(saved.after());
    }

    //How a player's tag looks, or null if they are not known to use the mod
    private PlayerLook lookOf(String name) {
        boolean self = name.equalsIgnoreCase(Minecraft.getInstance().getUser().getName());
        return self ? ownLook() : known.lookOf(name, QtServer.now());
    }

    //Rebuilds a row with the tag at a place in its text. The rest keeps its look
    private static Component withTag(Component row, int place, PlayerLook look, boolean standard) {
        MutableComponent rebuilt = Component.empty();
        //How much of the text is still before the tag, negative once it is in
        int[] before = {place};
        row.visit((style, text) -> {
            if (before[0] < 0 || before[0] > text.length()) {
                append(rebuilt, text, style);
                before[0] -= text.length();
                return Optional.empty();
            }
            append(rebuilt, text.substring(0, before[0]), style);
            appendTag(rebuilt, look, standard);
            append(rebuilt, text.substring(before[0]), style);
            before[0] = -1;
            return Optional.empty();
        }, Style.EMPTY);
        return rebuilt;
    }

    private static void appendTag(MutableComponent line, PlayerLook look, boolean standard) {
        append(line, " ", Style.EMPTY);
        long millis = System.currentTimeMillis();
        for (int i = 0; i < PlayerRow.TAG.length(); i++) {
            int color = (standard ? standardColor(look, i) : exactColor(look, i, millis)) & RGB;
            append(line, PlayerRow.TAG.substring(i, i + 1), Style.EMPTY.withColor(color).withBold(true));
        }
    }

    private static int exactColor(PlayerLook look, int index, long millis) {
        if (look.isUnknown()) return GuiTheme.current().accent();
        if (look.chroma()) return ChromaMath.color(millis, index, look.speed());
        return ChromaMath.gradient(look.rgb(), look.secondary(), millis, index, look.speed());
    }

    //One letter in each color, since these do not move
    private static int standardColor(PlayerLook look, int index) {
        if (look.isUnknown()) return StandardColor.nearest(GuiTheme.current().accent());
        return StandardColor.nearest(index == 0 ? look.rgb() : look.secondary());
    }

    private static void append(MutableComponent line, String text, Style style) {
        if (!text.isEmpty()) line.append(Component.literal(text).setStyle(style));
    }
}
