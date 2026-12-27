package com.qtutils.client.features.end.zealot;

import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.data.TabList;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.features.end.golem.GolemStage;
import com.qtutils.client.features.end.golem.GolemTracker;
import com.qtutils.client.features.util.ServerClock;
import com.qtutils.client.hud.HudText;
import com.qtutils.client.hud.HudWidget;
import com.qtutils.client.record.RecordSource;
import com.qtutils.client.record.Recorder;
import com.qtutils.client.features.players.LobbyId;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Prototype: estimates how many Zealots the whole lobby has killed toward the golem's next stage,
 * from the deaths the client sees, those other QTUtils players saw and how busy the parts nobody sees should be. In debug mode it says at each stage how far the count was off.
 */
public final class LobbyZealotsFeature extends Feature {

    private static final String HUD_ID = "lobby_zealots";
    //The base maximum health of the nest's Obsidian Defenders (wither skeletons) and of its skeletons
    private static final double DEFENDER_HEALTH = 10_000;
    private static final double SKELETON_HEALTH = 9_500;
    //The player's place is noted once a second
    private static final int WATCH_TICKS = 20;
    private static final String NO_LOBBY = "?";

    private final GolemTracker golem = new GolemTracker(ServerClock.shared());
    private final LobbyZealots zealots = new LobbyZealots();
    private Iterable<Entity> nearby = List.of();
    private TabList tabList;
    private ClientLevel lastLevel;
    private ClientPacketListener lastConnection;
    private int watchTicks;
    private String lobby = NO_LOBBY;
    //Whether the count is wanted for other players even while this is off
    private BooleanSupplier isShared = () -> false;

    /**
     * Creates the feature and its HUD element. It starts off.
     */
    public LobbyZealotsFeature() {
        super("Lobby Zealots", "Estimates how many Zealots the lobby has killed toward the golem's next stage.",
                Category.END, false);
        observeEntities(entities -> nearby = entities);
        observeTabList(tab -> tabList = tab);
        observeChat((text, now, hidden) -> onChat(text));
        observeHiddenChat((text, now, hidden) -> onChat(text));
        registerHudWidget(new Card());
    }

    @Override
    public String getSubgroup() {
        return "Zealot";
    }

    @Override
    public boolean tracksWhileDisabled() {
        return isShared.getAsBoolean();
    }

    @Override
    protected void onDisable() {
        if (!isShared.getAsBoolean()) forgetLobby();
    }

    void shareWhile(BooleanSupplier shared) {
        this.isShared = shared;
    }

    //The count for the lobby the player is in
    LobbyZealots zealots() {
        return zealots;
    }

    //Starts over, so that a count with a gap in it is never shown
    void forgetLobby() {
        golem.onWorldChanged(false);
        zealots.reset();
        lastLevel = null;
        lastConnection = null;
    }

    private void onChat(String text) {
        golem.onChat(text);
        if (GolemTracker.isTremor(text)) zealots.onTremor();
    }

    /**
     * Counts the Zealots that began to die since the last tick.
     *
     * @param client the client
     */
    @Override
    public void onClientTick(Minecraft client) {
        if (client.level == null || client.player == null) {
            if (lastLevel != null) forgetLobby();
            return;
        }
        if (client.level != lastLevel) {
            //A new connection brings a new tab list, which cannot still show the old lobby
            ClientPacketListener connection = client.getConnection();
            golem.onWorldChanged(connection != lastConnection);
            zealots.reset();
            lastLevel = client.level;
            lastConnection = connection;
            lobby = NO_LOBBY;
        }
        golem.onTabRead(GolemStage.find(tabList.texts()));
        Map<Integer, Entity> dying = new HashMap<>();
        Set<Integer> defenders = new HashSet<>();
        Set<Integer> skeletons = new HashSet<>();
        for (Entity entity : nearby) {
            if (isDying(entity, WitherSkeleton.class, DEFENDER_HEALTH)) defenders.add(entity.getId());
            if (isDying(entity, Skeleton.class, SKELETON_HEALTH)) skeletons.add(entity.getId());
            if (entity instanceof EnderMan enderman && enderman.isDeadOrDying() && Zealots.isZealot(enderman)) {
                dying.put(enderman.getId(), enderman);
            }
        }
        Set<Integer> begun = zealots.onTick(golem.stage(), dying.keySet());
        LobbyZealots.Step step = zealots.takeStep();
        //Before the kills, which are already the next stage's
        if (step != null) {
            record(LobbyZealotLines.STAGE, new LobbyZealotLines.Reached(lobby, clock(client.level),
                    step.from() == null ? -1 : step.from().index(), step.complete()).write());
        }
        for (int id : begun) {
            Entity zealot = dying.get(id);
            zealots.tally().onKill(clock(client.level), zealot.getX(), zealot.getZ());
            recordPlace(LobbyZealotLines.KILL, client.level, zealot, id);
        }
        zealots.onOthers(defenders, skeletons);
        if (++watchTicks >= WATCH_TICKS) {
            watchTicks = 0;
            zealots.tally().watch(clock(client.level), client.player.getX(), client.player.getZ());
            zealots.refresh();
            String found = LobbyId.find(tabList.texts());
            if (found != null) lobby = found;
            recordPlace(LobbyZealotLines.AT, client.level, client.player, 0);
        }
        if (step != null && isEnabled() && DebugMode.isEnabled()) report(step, client.player.blockPosition());
    }

    private void recordPlace(String tag, ClientLevel level, Entity entity, int id) {
        record(tag, new LobbyZealotLines.Place(lobby, clock(level), id, entity.getX(), entity.getZ()).write());
    }

    private static void record(String tag, String line) {
        if (Recorder.shared().isOn(RecordSource.LOBBY_ZEALOTS)) Recorder.shared().log(Recorder.now(), tag, line);
    }

    //The same for everyone in the lobby, unlike the time of the recording
    private static long clock(ClientLevel level) {
        return Math.max(0, level.getOverworldClockTime());
    }

    private static boolean isDying(Entity entity, Class<? extends LivingEntity> type, double health) {
        return type.isInstance(entity) && type.cast(entity).isDeadOrDying()
                && type.cast(entity).getAttributeBaseValue(Attributes.MAX_HEALTH) == health;
    }

    //Where the player stands goes along, because how many deaths are seen depends on it
    private static void report(LobbyZealots.Step step, BlockPos at) {
        String stage = step.from() == null ? "Stage" : "Stage " + step.from().index() + " (" + step.from().label() + ")";
        String place = " At " + at.getX() + " " + at.getY() + " " + at.getZ() + ".";
        if (!step.complete()) {
            QtChat.detail(String.format(Locale.ROOT, "%s over: tracked %,d Zealots, but not from its start, so nothing to compare.",
                    stage, step.counted()) + place);
            return;
        }
        QtChat.detail(String.format(Locale.ROOT, "%s over: estimated %,d Zealots, expected %,d, difference %+,d (%+.1f%%).",
                stage, step.total(), LobbyZealots.PER_STAGE, step.difference(),
                step.difference() * 100.0 / LobbyZealots.PER_STAGE) + place);
        QtChat.detail(String.format(Locale.ROOT, "%s %,d seen (%,d while the golem was up) and %,d out of view.",
                step.together() ? "With other players' kills. Alone it would be" : "From", step.counted(), step.golemUp(), step.unseen()));
        QtChat.detail(String.format(Locale.ROOT, "Not counted: %,d Obsidian Defenders and %,d skeletons seen dying.",
                step.defenders(), step.skeletons()));
    }

    //The count, with a + when the stage had already begun, since the kills before that are not in it
    private final class Card extends HudWidget {

        private List<Component> lines = List.of();
        private Size size = new Size(0, 0);

        Card() {
            super(HUD_ID, "Lobby Zealots", 0.02, 0.24);
        }

        @Override
        public boolean isShown() {
            return isLive();
        }

        private boolean isLive() {
            return zealots.stage() != null;
        }

        @Override
        public Size measure(Font font) {
            String value = !isLive() ? "~412" : "~" + zealots.total() + (zealots.isComplete() ? "" : "+");
            lines = List.of(HudText.keyValue(HUD_ID, "Lobby Zealots",
                    Component.literal(value + "/" + LobbyZealots.PER_STAGE)));
            size = measureCard(font, lines);
            return size;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font) {
            drawCard(graphics, font, lines, size);
        }
    }
}
