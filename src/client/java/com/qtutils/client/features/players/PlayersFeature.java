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

/**
 * Puts a QT tag behind the names of QTUtils players in the tab list, in the colors each of them
 * chose. Checking in with the server goes on while this is switched off, so that players with the
 * mod always see each other; the switch only hides the tags.
 */
public final class PlayersFeature extends Feature {

    //Id of the message that says what is sent, saved with the dismissed prompts
    private static final String NOTICE = "qtutils_players";
    private static final int RGB = 0xFFFFFF;

    private static final String TAG = "QT";

    private final ColorSetting primaryColor = registerSetting(new ColorSetting("Primary Color",
            "The color of the QT behind your name, for you and other QTUtils players.",
            GuiTheme.current()::accent).key("name_color"));
    private final ColorSetting secondaryColor = registerSetting(new ColorSetting("Secondary Color",
            "Your QT fades between this and the primary color. The same color keeps it still.",
            () -> primaryColor.getValue()));
    private final BooleanSetting chroma = registerSetting(new BooleanSetting("Chroma",
            "Show your QT as a moving rainbow instead.", false));
    private final IntSetting chromaSpeed = registerSetting(new IntSetting("Chroma Speed",
            "How fast the colors of your QT move, for you and other QTUtils players.",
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
                "Show a QT behind the names of QTUtils players in the tab list. Turning this off only hides it for you.",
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
        return new PlayerLook(primaryColor.getValue() & RGB, secondaryColor.getValue() & RGB,
                chroma.getValue(), chromaSpeed.getValue());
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
                "QTUtils players can see each other in the tab list. For that, your name, your QT colors and the names "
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
        boolean self = found.name().equalsIgnoreCase(Minecraft.getInstance().getUser().getName());
        PlayerLook look = self ? ownLook() : known.lookOf(found.name(), QtServer.now());
        return look == null ? row : withTag(row, found.end(), look, standard);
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
        for (int i = 0; i < TAG.length(); i++) {
            int color = (standard ? standardColor(look, i) : exactColor(look, i, millis)) & RGB;
            append(line, TAG.substring(i, i + 1), Style.EMPTY.withColor(color).withBold(true));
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
