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
import java.util.function.UnaryOperator;

/**
 * Puts a QT tag behind the names of QTUtils players in the tab list, in the colors each of them
 * chose. Checking in with the server goes on while this is switched off, so that players with the
 * mod always see each other; the switch only hides the tags.
 */
public final class PlayersFeature extends Feature {

    //Id of the message that says what is sent, saved with the dismissed prompts
    private static final String NOTICE = "qtutils_players";
    private static final int RGB = 0xFFFFFF;
    //Changing lobbies drops the connection for a moment too
    private static final long LEFT_AFTER_MS = 10_000;
    private static final long CONNECTED = -1;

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
    //The look the server was last sent, or null
    private PlayerLook sentLook;
    //Changes the plain one-color look before it is used
    private UnaryOperator<PlayerLook> style = UnaryOperator.identity();

    public PlayersFeature() {
        super("QTUtils Players",
                "Shows a QT behind the names of QTUtils players in the tab list. Turning this off only hides it for you.",
                Category.GENERAL, true);
        //Handed over before the tab list, and read only when a check-in is possible
        observeSidebar(current -> sidebar = current);
        observeTabList(this::readTabList);
        TabNameHooks.bind(this);
    }

    @Override
    public String getSwitchName() {
        return "Show Online Players";
    }

    //The player's own color, as RGB
    int color() {
        return color.getValue() & RGB;
    }

    void styleWith(UnaryOperator<PlayerLook> style) {
        this.style = style;
    }

    @Override
    public boolean tracksWhileDisabled() {
        return true;
    }

    @Override
    public void onClientTick(Minecraft client) {
        long now = QtServer.now();
        if (client.level != lastLevel) {
            lastLevel = client.level;
            timer.lobbyChanged(now);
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
        return style.apply(new PlayerLook(color(), color(), false, PlayerLook.NORMAL_SPEED));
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
                "QTUtils players can see each other in the tab list. For that, your name, how your QT looks and the names "
                        + "in your tab list are sent to the QTUtils server while you play SkyBlock. They are never saved to disk.",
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
        if (!isEnabled()) return row;
        PlayerRow.Found found = PlayerRow.find(row.getString());
        if (found == null) return row;
        PlayerLook look = lookOf(found.name());
        return look == null ? row : withTag(row, found.end(), look, standard);
    }

    //Draws the tag another mod's saved row already has in its color of this moment
    Component recolor(Component row) {
        if (!isEnabled()) return row;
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
