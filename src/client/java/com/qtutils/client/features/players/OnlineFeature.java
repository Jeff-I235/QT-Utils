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
import com.qtutils.client.server.LobbyTopics;
import com.qtutils.client.server.QtServer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ClientLevel;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Checks in with the QTUtils server, which connects the QTUtils players in one lobby. Everything that
 * shares with them needs this and is on its page. While it is off nothing is sent, and the player
 * neither sees the others nor is seen.
 */
public final class OnlineFeature extends Feature {

    //Id of the message that says what is sent, saved with the dismissed prompts. A new one when that changes
    private static final String NOTICE = "qtutils_online_status_2";
    //Changing lobbies drops the connection for a moment too
    private static final long LEFT_AFTER_MS = 10_000;
    private static final long CONNECTED = -1;

    private final PlayerService service = new PlayerService();
    private final KnownPlayers known = new KnownPlayers();
    private final CheckInTimer timer = new CheckInTimer();
    //How others should see the player's tag
    private Supplier<PlayerLook> tagLook = () -> PlayerLook.UNKNOWN;
    private ClientLevel lastLevel;
    private Sidebar sidebar;
    //Whether the server was told the player is online, so it can be told when they leave
    private boolean checkedIn;
    //When the connection was gone first, or CONNECTED
    private long goneSince = CONNECTED;
    //The look and the lobby the server was last sent, or null
    private PlayerLook sentLook;
    private String sentLobby;

    public OnlineFeature() {
        super("Online Features", "Connects you with the QTUtils players in your lobby. While this is off, nothing is sent.",
                Category.API, true);
        //Handed over before the tab list, and read only when a check-in is possible
        observeSidebar(current -> sidebar = current);
        observeTabList(this::readTabList);
    }

    @Override
    public String getSwitchName() {
        return "Online Features";
    }

    //The switch was on the QTUtils Players page before
    @Override
    public String getLegacyConfigKey() {
        return "qtutils_players";
    }

    //Which players in the lobby have the mod
    KnownPlayers known() {
        return known;
    }

    //Whether anyone else in the lobby has the mod, as far as is known
    public boolean hasCompany() {
        return known.hasCompany(QtServer.now());
    }

    void sendLook(Supplier<PlayerLook> look) {
        this.tagLook = look;
    }

    //Tells the server at once, and starts over when switched on again
    @Override
    protected void onDisable() {
        if (checkedIn) service.leave();
        checkedIn = false;
        goneSince = CONNECTED;
        lastLevel = null;
        known.answered(Map.of(), QtServer.now());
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
        boolean news = known.hasNewcomer(now) || !lobby.equals(sentLobby) || !tagLook.get().equals(sentLook);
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

    private void checkIn(Minecraft client, String lobby, long now) {
        ClientLevel level = client.level;
        PlayerLook look = tagLook.get();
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
                "QTUtils players in one lobby can see each other, share the golem's stage 4 timer and count Zealot kills together. "
                        + "For that, your name, how your QT looks, the lobby you are in, its golem stage and the Zealots you see "
                        + "dying are sent to the QTUtils server while you play SkyBlock. They are never saved to disk. You can turn this off under API in the settings.",
                "Open /qt", "/qt", "Open the QTUtils settings");
        if (shown) ConfigManager.save(QTUtilsClient.FEATURES);
        return shown;
    }
}
