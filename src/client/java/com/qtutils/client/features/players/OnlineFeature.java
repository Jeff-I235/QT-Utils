package com.qtutils.client.features.players;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.qtutils.client.QTUtilsClient;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.ConfigManager;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.data.Sidebar;
import com.qtutils.client.data.TabList;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.server.LiveConnection;
import com.qtutils.client.server.LobbyTopics;
import com.qtutils.client.server.PriceNews;
import com.qtutils.client.server.QtServer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ClientLevel;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Checks in with the QTUtils server, which connects the QTUtils players in one lobby. Everything that
 * shares with them needs this and is on its page. While it is off nothing is sent, and the player
 * neither sees the others nor is seen.
 */
public final class OnlineFeature extends Feature {

    //Id of the message that says what is sent, saved with the dismissed prompts. A new one when that changes
    private static final String NOTICE = "qtutils_online_status_4";
    //Changing lobbies drops the connection for a moment too
    private static final long LEFT_AFTER_MS = 10_000;
    private static final long CONNECTED = -1;
    //A warp to another island takes the sidebar away for a moment
    private static final long OFF_SKYBLOCK_MS = 60_000;
    private static final long LOOK_MS = 1_000;

    private final PlayerService service = new PlayerService();
    private final KnownPlayers known = new KnownPlayers();
    private final CheckInTimer timer = new CheckInTimer();
    private final LiveConnection live = new LiveConnection(new News());
    private final PriceNews priceNews = new PriceNews(Math::random);
    private BooleanSupplier wantsPrices = () -> false;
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
    //The world the last check-in was made in
    private ClientLevel sentLevel;
    private long lastSkyBlock = Long.MIN_VALUE / 2;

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

    //Whether the server tells what is new by itself right now
    public boolean isLive() {
        return live.isLive(QtServer.now());
    }

    /**
     * Has the server also tell when there are new prices, as long as they are wanted.
     *
     * @param wanted whether anything shows prices
     * @return which versions there are, none while the server does not tell
     */
    public PriceNews priceNews(BooleanSupplier wanted) {
        wantsPrices = wanted;
        return priceNews;
    }

    void sendLook(Supplier<PlayerLook> look) {
        this.tagLook = look;
    }

    //Tells the server at once, and starts over when switched on again
    @Override
    protected void onDisable() {
        leave();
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
            leave();
        }
        if (now - lastSkyBlock >= LOOK_MS && client.level != null && sidebar != null && sidebar.isSkyBlock()) lastSkyBlock = now;
        boolean playing = checkedIn && now - lastSkyBlock < OFF_SKYBLOCK_MS;
        if (playing) live.keep(service.token(), wantsPrices.getAsBoolean(), now);
        else hangUp();
    }

    private void leave() {
        hangUp();
        if (checkedIn) service.leave();
        checkedIn = false;
    }

    private void hangUp() {
        live.close();
        priceNews.forget();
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
        //The server tells by itself when someone comes who has the mod
        boolean newcomer = !live.isLive(now) && known.hasNewcomer(now);
        boolean news = newcomer || !lobby.equals(sentLobby) || !tagLook.get().equals(sentLook);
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
        sentLevel = level;
        service.checkIn(body, answer -> client.execute(() -> guard().run(() -> {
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
        })), () -> client.execute(timer::hurry));
    }

    //What the server says by itself
    private final class News implements LiveConnection.Listener {

        @Override
        public void onEvent(String name, String data) {
            JsonObject news = JsonParser.parseString(data).getAsJsonObject();
            switch (name) {
                case "prices" -> Minecraft.getInstance().execute(() -> {
                    //A last word from a closed connection would keep the lists from being asked for every minute
                    if (!isLive()) return;
                    news.entrySet().forEach(list -> priceNews.heard(list.getKey(), list.getValue().getAsLong(), QtServer.now()));
                });
                case "lobby" -> {
                    PlayerService.Answer answer = PlayerService.Answer.read(news);
                    String lobby = news.get("lobby").getAsString();
                    Minecraft.getInstance().execute(() -> guard().run(() -> hear(lobby, answer)));
                }
                //A newer server may tell more
                default -> { }
            }
        }

        @Override
        public void onChange(boolean open) {
            Minecraft.getInstance().execute(() -> {
                //From now on the prices are asked for every minute again
                if (!open) priceNews.forget();
                if (DebugMode.isEnabled()) QtChat.detail(open ? "Live connection open." : "Live connection lost.");
            });
        }

        @Override
        public void onLoginEnded(String token) {
            service.loginEnded(token);
            Minecraft.getInstance().execute(timer::hurry);
        }
    }

    //The player may have left the lobby this is about
    private void hear(String lobby, PlayerService.Answer news) {
        ClientLevel level = Minecraft.getInstance().level;
        if (!isEnabled() || !checkedIn || level == null || level != sentLevel || !lobby.equals(sentLobby)) return;
        known.answered(news.online(), QtServer.now());
        LobbyTopics.heard(news.body());
        if (DebugMode.isEnabled()) QtChat.detail("Lobby news: " + news.online().size() + " others use QTUtils.");
    }

    //Nothing is sent before the player was told what is
    private static boolean noticeShown() {
        if (QtChat.dismissedPrompts().contains(NOTICE)) return true;
        boolean shown = QtChat.tipOnce(NOTICE,
                "QTUtils players in one lobby can see each other, share the golem's stage 4 timer, count Zealot kills together and "
                        + "see each other's rare drops. "
                        + "For that, your name, how your QT looks, the lobby you are in, its golem stage, the Zealots you see "
                        + "dying, your rare drops from the golem and dragons and whether you use Item Prices are sent to the QTUtils server while you play "
                        + "SkyBlock. They are never saved to disk. You can turn this off under API in the settings.",
                "Open /qt", "/qt", "Open the QTUtils settings");
        if (shown) ConfigManager.save(QTUtilsClient.FEATURES);
        return shown;
    }
}
