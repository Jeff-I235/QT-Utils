package com.qtutils.client.features.end.golem;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.featuremanager.settings.HeadingSetting;
import com.qtutils.client.featuremanager.settings.Setting;
import com.qtutils.client.features.end.boss.BossHealth;
import com.qtutils.client.features.end.boss.BossLeaderboardReader;
import com.qtutils.client.features.end.boss.FightClock;
import com.qtutils.client.features.end.boss.LeaderboardLinks;
import com.qtutils.client.features.end.boss.LootLabels;
import com.qtutils.client.features.end.golem.GolemTracker.Alert;
import com.qtutils.client.features.highlight.HighlightMode;
import com.qtutils.client.features.highlight.HighlightSettings;
import com.qtutils.client.features.highlight.HighlightStyle;
import com.qtutils.client.features.highlight.Highlights;
import com.qtutils.client.features.highlight.WorldGizmos;
import com.qtutils.client.features.util.ServerClock;
import com.qtutils.client.features.warp.WarpIslands;
import com.qtutils.client.features.warp.WarpRule;
import com.qtutils.client.features.warp.WarpRules;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.hud.HealthBarWidget;
import com.qtutils.client.hud.HudRenderer;
import com.qtutils.client.hud.HudText;
import com.qtutils.client.hud.HudWidget;
import com.qtutils.client.hud.RareDropAlert;
import com.qtutils.client.hud.RareDropIcons;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Golem Tools: follows the End Stone Protector in the Dragon's Nest. It shows the lobby's stage, the
 * spot the body is on, how long stage 4 has lasted and the spawn countdown, alerts at stage 4 and 5, highlights the spawned
 * golem, draws a beacon beam over it, and prints the loot weight and the fight time and DPS when it
 * dies. The stage comes from the tab list (or the spawn message, which comes first), the spot from
 * the head block the body is made of or from the risen golem, and the countdown runs on server
 * ticks, so lag does not make it end early.
 */
public class GolemFeature extends Feature implements WarpRule {

    private static final String STAGE_ID = "golem_stage";
    private static final String LOCATION_ID = "golem_location";
    private static final String SPAWN_ID = "golem_spawn";
    private static final String S4_ID = "golem_s4";
    //How long the health bar stays up after the golem died (10 seconds)
    private static final int HEALTH_LINGER_TICKS = 200;

    //Client ticks between full looks for the head, and checks that a found head is still there
    private static final int RESCAN_TICKS = 10;
    //How far (blocks) the risen golem may have walked from its spot and still be counted at it
    private static final double SPAWNED_REACH = 40.0;
    //Half the width of the beacon beam's bright core and of its glow (blocks)
    private static final double BEAM_CORE = 0.2;
    private static final double BEAM_GLOW = 0.45;
    private static final int BEAM_CORE_ALPHA = 0xC0;
    private static final int BEAM_GLOW_ALPHA = 0x50;
    //The beam always reaches at least this far up (blocks)
    private static final double BEAM_MIN_HEIGHT = 100.0;
    private static final long NANOS_PER_MILLI = 1_000_000L;
    //Client ticks the banner stays up
    private static final int BANNER_TICKS = 80;
    //How long after a kill the loot labels are read for a rare drop, and how far from where it died
    private static final int LOOT_WINDOW_TICKS = 300;
    private static final double LOOT_RADIUS = 24.0;
    //The island a stage is read on; a warp within it stays in the lobby
    private static final String END_AREA = "The End";

    //The heading Golem Tools and the Golem Tracker sit under in the settings window
    static final String GOLEM_SUBGROUP = "Golem";
    //How far from the player a body is looked for by /qtgolem scan and /qtgolem mark
    private static final int SCAN_RANGE = 40;
    private static final int MARK_RANGE = 24;
    //How far above and below the player (blocks) placed heads are looked for by the commands
    private static final int HEAD_SCAN_HEIGHT = 10;
    private static final int BANNER_SCALE = 4;
    private static final int BANNER_COLOR = 0xFFFFFFFF;

    private final Part helperGuis;
    private final Part utilities;
    private final BooleanSetting alert;
    private final BooleanSetting alertSound;
    private final BooleanSetting alertBanner;
    private final BooleanSetting showStage;
    private final BooleanSetting showLocation;
    private final BooleanSetting showSpawn;
    private final BooleanSetting showHealthBar;
    private final ColorSetting healthBarColor;
    private final BooleanSetting showS4Timer;
    private final BooleanSetting s4Message;
    private final BooleanSetting confirmWarp;
    private final BooleanSetting cancelQueuedWarp;
    private final BooleanSetting rareDropAlert;
    //Rare drops already shown for this kill
    private final Set<GolemLootItem> raresShown = EnumSet.noneOf(GolemLootItem.class);
    //Ticks left to read the last kill's loot labels, and where they lie
    private int lootTicks;
    private Vec3 lootPlace;
    private final GolemWarpGuard warpGuard = new GolemWarpGuard();
    private final HighlightSettings highlight;
    private final BooleanSetting waypoint;
    private final ColorSetting waypointColor;
    private final BooleanSetting lootWeight;
    private final BooleanSetting fightStats;

    private final GolemSpots spots = GolemSpots.withStart();
    private final GolemTracker tracker = new GolemTracker(ServerClock.shared());
    private final BossHealth health = new BossHealth();
    private int healthReads;
    //Ticks left to keep the bar up, at zero, after the golem died
    private int healthLinger;
    private final BossLeaderboardReader deathReader = new BossLeaderboardReader();
    private final FightClock fightClock = new FightClock();
    //Times stage 4; started from 0 at the stage change, or when a lobby is joined during stage 4
    private final FightClock s4Clock = new FightClock();
    //Whether each spot's chunks were loaded at the last look, so a spot is searched the tick they arrive
    private final boolean[] spotLoaded = new boolean[GolemSpot.values().length];

    private ClientLevel lastLevel;
    private ClientPacketListener lastConnection;
    private BlockPos headPos;
    private Entity golem;
    //Where the golem was last seen, kept after it is removed so its death has a place
    private Vec3 lastGolemPos;
    private Report pendingReport;
    //The stage 4 line, printed on the next tick so it comes after the message that ended it
    private Component pendingS4Line;
    private int tick;
    private Alert banner = Alert.NONE;
    private int bannerTicks;
    private String protectorLine = "";

    /**
     * A finished fight, waiting to be printed on the next tick so it comes after the leaderboard.
     *
     * @param result    what the leaderboard said
     * @param elapsed   how long the fight took in milliseconds, counted in server ticks
     * @param timed     whether the fight was timed at all
     * @param fromSpawn whether the time starts at the spawn rather than when the player arrived
     */
    private record Report(BossLeaderboardReader.Result result, long elapsed, boolean timed, boolean fromSpawn) {}

    /**
     * Creates the feature and its three HUD elements.
     */
    public GolemFeature() {
        super("Golem Tools",
                "Shows the End Stone Protector's stage, location and spawn, with alerts, a highlight, a waypoint and fight results.",
                Category.END, true);
        this.helperGuis = startPart("Helper GUIs",
                "The on-screen elements: the golem's stage, location, spawn timer and time since stage 4.");
        this.showStage = registerSetting(new BooleanSetting("Show Stage",
                "Show the Golem Stage element.", true));
        this.showLocation = registerSetting(new BooleanSetting("Show Location",
                "Show the Golem Loc element.", true));
        this.showSpawn = registerSetting(new BooleanSetting("Show Spawn Timer",
                "Show the Golem Spawn element.", true));
        this.showS4Timer = registerSetting(new BooleanSetting("Show S4 Timer",
                "Show how long the golem has been at stage 4.", true));
        this.showHealthBar = registerSetting(new BooleanSetting("Show Health Bar",
                "Show the Golem Health element: a bar read from the name tag above the golem, so it needs you close enough to see the tag.", true));
        this.healthBarColor = registerSetting(new ColorSetting("Health Bar Color",
                "The color of the filled part of the health bar.", GuiTheme.current()::accent));

        this.utilities = startPart("Utilities",
                "Stage alerts, a highlight and a waypoint on the golem, and fight results in chat.");
        registerSetting(new HeadingSetting("Alerts"));
        this.alert = registerSetting(new BooleanSetting("S4 / S5 Alert",
                "Alert when the golem reaches stage 4 or 5.",
                true));
        this.alertSound = registerSetting(new BooleanSetting("Alert Sound",
                "Play a sound with the alert.", true));
        this.alertBanner = registerSetting(new BooleanSetting("Alert Banner",
                "Show a banner with the alert.", true));
        this.rareDropAlert = registerSetting(new BooleanSetting("Rare Drop Alert",
                "Show a notice with the totem of undying animation and play a sound when a Tier Boost Core, Protection VII or a dye drops for you.", true));
        registerSetting(new HeadingSetting("Chat"));
        this.lootWeight = registerSetting(new BooleanSetting("Loot Weight",
                "Print your loot weight when the golem dies.",
                true));
        this.fightStats = registerSetting(new BooleanSetting("Fight Time & DPS",
                "Print the fight time and your DPS when the golem dies.",
                true));
        this.s4Message = registerSetting(new BooleanSetting("S4 Time in Chat",
                "Print how long stage 4 took when stage 5 is reached.", true));
        registerSetting(new HeadingSetting("Highlight & Waypoint"));
        this.highlight = new HighlightSettings("the spawned golem", GuiTheme.current()::accent, HighlightMode.OFF)
                .legacyColor(0xFFFF5555);
        for (Setting<?> setting : highlight.all()) registerSetting(setting);
        Highlights.entities().register(this::highlightFor);
        this.waypoint = registerSetting(new BooleanSetting("Waypoint",
                "Show a beacon beam over the golem. At stage 5 it hides within 10 blocks.",
                true));
        this.waypointColor = registerSetting(new ColorSetting("Waypoint Color",
                "The color of the beacon beam.",
                GuiTheme.current()::accent).legacyDefault(0xFFFFAA00));
        registerSetting(new HeadingSetting("Warps"));
        this.confirmWarp = registerSetting(new BooleanSetting("Confirm Warp at S4",
                "At stage 4, hold back a warp out of the lobby until you send it again within 5 seconds.", true));
        this.cancelQueuedWarp = registerSetting(new BooleanSetting("Cancel Queued Warp at S4/S5",
                "Drop a warp queued by Warp Cooldown if the golem reaches stage 4 or 5 while it waits.", true));
        WorldGizmos.register(this::drawWaypoint);
        registerHudWidget(new StageCard());
        registerHudWidget(new LocationCard());
        registerHudWidget(new SpawnCard());
        registerHudWidget(new S4Card());
        registerHudWidget(new HealthBarWidget("golem_health", "Golem Health", 0.37, 0.14,
                () -> isPartOn(helperGuis) && showHealthBar.getValue(),
                this::healthDisplay, healthBarColor::getValue,
                new HealthBarWidget.Display("End Stone Protector", 0.62, "3.1M / 5M (62%)")));
        GolemSpotStore.load(spots);
        WarpRules.register(this);
    }

    /**
     * Holds back a warp out of a stage 4 lobby until it is sent again within 5 seconds. A warp
     * to another place in The End stays in the lobby and always goes.
     *
     * @param command the warp, with or without its slash
     * @return {@code true} to drop it this time
     */
    @Override
    public boolean holdsBack(String command) {
        if (!isEnabled() || !isPartOn(utilities) || !confirmWarp.getValue()) return false;
        if (WarpIslands.staysOnIsland(command, END_AREA)) return false;
        if (!warpGuard.holdBack(command, stageIndex(), System.currentTimeMillis())) return false;
        String bare = command.trim().startsWith("/") ? command.trim().substring(1) : command.trim();
        QtChat.detail(String.format(Locale.ROOT, "The golem is at stage 4. Send /%s again within %ds to leave.",
                bare, GolemWarpGuard.CONFIRM_MILLIS / 1000));
        return true;
    }

    /**
     * Watches a warp queued by Warp Cooldown, to drop it if the golem reaches stage 4 or 5 while
     * it waits.
     *
     * @return the watch
     */
    @Override
    public QueuedWatch watchQueued() {
        int stageWhenQueued = stageIndex();
        return () -> {
            if (!isEnabled() || !isPartOn(utilities) || !cancelQueuedWarp.getValue()) return null;
            int stage = stageIndex();
            return GolemWarpGuard.cancelsQueued(stageWhenQueued, stage) ? "the golem reached stage " + stage : null;
        };
    }

    //The golem's stage in this lobby: 0 to 5, or -1 if the feature is off or the stage is not known
    private int stageIndex() {
        if (!isEnabled()) return -1;
        GolemStage stage = tracker.stage();
        return stage == null ? -1 : stage.index();
    }

    /**
     * Lists Golem Tools under Golem, beside the Golem Tracker.
     *
     * @return the subgroup
     */
    @Override
    public String getSubgroup() {
        return GOLEM_SUBGROUP;
    }

    /**
     * Forgets the lobby when the feature is turned off.
     */
    @Override
    protected void onDisable() {
        resetLobby(false);
        lastLevel = null;
        lastConnection = null;
    }

    /**
     * Reads the settings saved while this feature was called Golem Tracker, before the tracker got
     * its own page. On that first launch the new Golem Tracker reads the same entry, so it starts
     * switched on or off as this feature was.
     *
     * @return the old key
     */
    @Override
    public String getLegacyConfigKey() {
        return "golem_tracker";
    }

    //Forgets everything about the lobby; a fresh tab list can be read at once
    private void resetLobby(boolean freshList) {
        tracker.onWorldChanged(freshList);
        health.reset();
        healthLinger = 0;
        lootTicks = 0;
        warpGuard.reset();
        deathReader.reset();
        fightClock.reset();
        s4Clock.reset();
        bannerTicks = 0;
        headPos = null;
        golem = null;
        lastGolemPos = null;
        Arrays.fill(spotLoaded, false);
    }

    /**
     * Looks for the spawn message in chat; the message itself is left as it is.
     *
     * @param message the incoming message
     * @return the same message
     */
    @Override
    public Component onModifyGameMessage(Component message) {
        String text = message.getString();
        tracker.onChat(text);
        Alert early = tracker.takeChatAlert();
        //The tremor message at stage 3 puts the golem at stage 4 a couple of seconds before the tab list does
        if (early == Alert.STAGE_4) s4Clock.start(nowMillis(), true);
        if (early == Alert.STAGE_5) stage5Reached();
        if (early != Alert.NONE) announce(Minecraft.getInstance(), early);
        for (String line : text.split("\n")) {
            BossLeaderboardReader.Result result = deathReader.accept(line);
            if (result != null) onGolemDied(result);
        }
        //Names on the leaderboard open the profile viewer when clicked, whatever the settings
        return deathReader.isReading() ? LeaderboardLinks.link(message) : message;
    }

    //Stops the fight clock at the kill and keeps the result for the next tick
    private void onGolemDied(BossLeaderboardReader.Result result) {
        boolean timed = fightClock.isRunning();
        //Server ticks, so a lagging server does not lower the DPS
        long elapsed = fightClock.elapsed(nowMillis(), ServerClock.shared().ticks(), true);
        pendingReport = new Report(result, elapsed, timed, fightClock.fromSpawn());
        Vec3 place = golem != null && !golem.isRemoved() ? golem.position() : lastGolemPos;
        if (result.damaged()) {
            lootTicks = LOOT_WINDOW_TICKS;
            lootPlace = place;
            raresShown.clear();
        }
        GolemEvents.fightEnded(new GolemEvents.Fight(elapsed, timed,
                place == null ? Double.NaN : place.x, place == null ? Double.NaN : place.y,
                place == null ? Double.NaN : place.z, System.currentTimeMillis()));
        lastGolemPos = null;
        fightClock.reset();
        tracker.onDeath();
        //The bar stays up at zero for a while, so the kill can be seen
        health.markDead();
        healthLinger = health.isKnown() ? HEALTH_LINGER_TICKS : 0;
        golem = null;
        headPos = null;
    }

    private static long nowMillis() {
        return System.nanoTime() / NANOS_PER_MILLI;
    }

    /**
     * Reads the tab list every tick, looks for the golem as the world loads, times the fight and
     * prints the report after a kill.
     *
     * @param client the client
     */
    @Override
    public void onClientTick(Minecraft client) {
        printReport();
        scanRareDrops(client);
        if (client.level == null || client.player == null) {
            if (lastLevel != null) {
                lastLevel = null;
                resetLobby(false);
            }
            return;
        }
        if (client.level != lastLevel) {
            //A new connection brings a new tab list, which cannot still show the old lobby
            ClientPacketListener connection = client.getConnection();
            boolean freshList = connection != lastConnection;
            lastLevel = client.level;
            lastConnection = connection;
            resetLobby(freshList);
        }
        if (bannerTicks > 0) bannerTicks--;
        tick++;

        GolemStage before = tracker.stage();
        Alert reached = tracker.onTabRead(readStage(client));
        //A lobby joined during stage 4 times from the join; one joined at stage 5 waited 0
        if (reached == Alert.STAGE_4) s4Clock.start(nowMillis(), before != null);
        if (reached == Alert.STAGE_5) stage5Reached();
        if (s4Clock.isRunning() && tracker.stage() != GolemStage.AWAKENING) s4Clock.reset();
        if (reached != Alert.NONE) announce(client, reached);
        findGolem(client);
        readHealth(client);
        findHead(client);
        //The fight starts when the countdown runs out, if the golem was not seen rising first
        if (!fightClock.isRunning() && !tracker.isDead() && tracker.spawnCountdown().isFinished()) {
            //A rough countdown ending says nothing about when the fight began, so it is timed from the arrival
            fightClock.start(nowMillis(), ServerClock.shared().ticks(), !tracker.isRough());
        }
    }

    /**
     * Looks for the risen golem while it may be there: at stage 5, once it has spawned, or when the
     * tab list has a golem line it does not understand. This also finds it when joining a lobby
     * after it rose, when there is no head left.
     *
     * @param client the client
     */
    private void findGolem(Minecraft client) {
        if (golem != null && (golem.isRemoved() || golem.level() != client.level)) golem = null;
        if (golem != null) lastGolemPos = golem.position();
        if (tracker.isDead() || golem instanceof IronGolem) return;
        GolemStage stage = tracker.stage();
        boolean wanted = tracker.isSpawned() || stage == GolemStage.SUMMONED
                || (stage == null && !protectorLine.isEmpty());
        if (!wanted) return;
        Entity tag = null;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity instanceof IronGolem) {
                golem = entity;
                break;
            }
            if (tag == null && isSpawnedGolem(entity)) tag = entity;
        }
        if (golem == null) golem = tag;
        if (golem == null) return;
        if (tracker.onGolemSeen()) {
            //Seen rising after the spawn message: the fight starts now; otherwise from when the player arrived
            boolean sawSpawn = tracker.spawnCountdown().isRunning() || tracker.spawnCountdown().isFinished();
            fightClock.start(nowMillis(), ServerClock.shared().ticks(), sawSpawn);
        }
        if (tracker.needsSpot()) {
            GolemSpot spot = spots.nearest(golem.getX(), golem.getY(), golem.getZ(), SPAWNED_REACH);
            if (spot != null) tracker.setSpot(spot);
        }
    }

    /**
     * Reads the golem's health from its name tag, twice a second while it is up. The tag only
     * exists while the player is near, so the last reading stays until the golem dies.
     *
     * @param client the client
     */
    private void readHealth(Minecraft client) {
        if (healthLinger > 0) {
            if (--healthLinger == 0) health.reset();
            return;
        }
        if (!tracker.isSpawned() || tracker.isDead()) {
            health.reset();
            return;
        }
        if (++healthReads % 2 != 0) return;
        double best = Double.MAX_VALUE;
        BossHealth.Reading nearest = null;
        for (Entity entity : client.level.entitiesForRendering()) {
            Component name = entity.getCustomName();
            if (name == null) continue;
            String text = name.getString();
            if (!GolemTracker.isProtectorName(text)) continue;
            BossHealth.Reading reading = BossHealth.fromNameTag(text);
            double distance = entity.distanceToSqr(client.player);
            if (reading != null && distance < best) {
                best = distance;
                nearest = reading;
            }
        }
        health.feed(nearest, "name tag");
    }

    //What the health bar shows, or nothing while there is no reading
    private HealthBarWidget.Display healthDisplay() {
        boolean live = tracker.isSpawned() && !tracker.isDead();
        if (!health.isKnown() || !live && healthLinger <= 0) return null;
        String value = health.valueText() + (DebugMode.isEnabled() ? " [" + health.source() + "]" : "");
        return new HealthBarWidget.Display("End Stone Protector", health.fraction(), value);
    }

    /**
     * Looks for the head the golem is made of. A spot is searched the tick its chunks arrive, so the
     * head is found as soon as the world around it loads, and all spots are searched again twice a
     * second in case the head was placed later. A found head is checked twice a second too, since
     * it goes when the golem rises.
     *
     * @param client the client
     */
    private void findHead(Minecraft client) {
        ClientLevel level = client.level;
        boolean full = tick % RESCAN_TICKS == 0;
        if (headPos != null && full && !(level.getBlockState(headPos).getBlock() instanceof AbstractSkullBlock)) {
            headPos = null;
        }
        GolemStage stage = tracker.stage();
        if (headPos != null || tracker.isSpawned() || tracker.isDead() || stage == null || !stage.hasBody()) return;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (GolemSpot spot : GolemSpot.values()) {
            int[] box = spots.searchBox(spot);
            if (box == null) continue;
            boolean loaded = level.hasChunksAt(box[0], box[4], box[1], box[5]);
            boolean arrived = loaded && !spotLoaded[spot.ordinal()];
            spotLoaded[spot.ordinal()] = loaded;
            if (!loaded || !(arrived || full)) continue;
            BlockPos head = headIn(level, pos, box);
            if (head != null) {
                headPos = head;
                tracker.setSpot(spot);
                return;
            }
        }
    }

    //The first placed head in a search box, or null
    private static BlockPos headIn(ClientLevel level, BlockPos.MutableBlockPos pos, int[] box) {
        for (int x = box[0]; x <= box[1]; x++) {
            for (int z = box[4]; z <= box[5]; z++) {
                for (int y = box[2]; y <= box[3]; y++) {
                    if (isHead(level, pos, x, y, z)) return pos.immutable();
                }
            }
        }
        return null;
    }

    /**
     * Stops the stage 4 timer when stage 5 is reached, hands the wait to the Golem Tracker and
     * keeps the chat line for the next tick. With no stage 4 seen in this lobby the wait is 0 and
     * nothing is printed.
     */
    private void stage5Reached() {
        boolean timed = s4Clock.isRunning();
        long waited = timed ? s4Clock.elapsed(nowMillis()) : 0;
        boolean fromStart = s4Clock.fromSpawn();
        s4Clock.reset();
        GolemEvents.spawnWaited(waited, System.currentTimeMillis());
        if (timed && isPartOn(utilities) && s4Message.getValue()) pendingS4Line = GolemReport.s4Line(waited, fromStart);
    }

    //Shows the rare drop notice when a Tier Boost Core or Protection VII label appears after a kill
    private void scanRareDrops(Minecraft client) {
        if (lootTicks <= 0 || client.level == null || client.player == null) return;
        lootTicks--;
        if (!isPartOn(utilities) || !rareDropAlert.getValue()) return;
        Vec3 place = lootPlace != null ? lootPlace : client.player.position();
        LootLabels.forEachNew(client.level, place.x, place.y, place.z, LOOT_RADIUS, LOOT_WINDOW_TICKS - lootTicks,
                (entity, label) -> {
                    GolemLootParser.Drop drop = GolemLootParser.parse(label);
                    if (drop == null || !drop.item().isRare() || !raresShown.add(drop.item())) return;
                    GolemLootItem item = drop.item();
                    RareDropAlert.show(item.display(), item.rarity().rgb(), item.rarity() == GolemLootItem.Rarity.CHROMA,
                            iconFor(item));
                });
    }

    //The item the totem animation shows for a rare drop
    public static ItemStack iconFor(GolemLootItem item) {
        return switch (item) {
            case TIER_BOOST_CORE -> RareDropIcons.redDye();
            case PROTECTION_VII -> RareDropIcons.enchantedBook();
            case PEARLESCENT_DYE -> RareDropIcons.dye();
            default -> null;
        };
    }

    /**
     * Prints the report of a finished fight and the stage 4 line.
     */
    private void printReport() {
        Component s4Line = pendingS4Line;
        if (s4Line != null) {
            pendingS4Line = null;
            QtChat.send(s4Line);
        }
        Report report = pendingReport;
        if (report == null) return;
        pendingReport = null;
        if (!report.result().damaged() || !isPartOn(utilities)) return;
        if (lootWeight.getValue()) QtChat.send(GolemReport.weightLine(report.result()));
        if (fightStats.getValue() && report.timed()) {
            QtChat.send(GolemReport.fightLine(report.result(), report.elapsed(), report.fromSpawn()));
        }
    }

    /**
     * Draws the beacon beam over the golem.
     *
     * @param client      the client
     * @param level       the world being drawn
     * @param partialTick the fraction of a tick since the last one
     */
    private void drawWaypoint(Minecraft client, ClientLevel level, float partialTick) {
        if (!isPartOn(utilities) || !waypoint.getValue() || client.player == null || level != lastLevel) return;
        Vec3 base = golemCentre(partialTick);
        if (base == null) return;
        double distance = client.player.getPosition(partialTick).distanceTo(base);
        if (!GolemWaypoint.visible(tracker.stage(), tracker.isSpawned(), tracker.isDead(), distance)) return;
        int rgb = waypointColor.getValue() & 0xFFFFFF;
        double top = Math.max(base.y + BEAM_MIN_HEIGHT, level.getMaxY());
        beam(base, top, BEAM_GLOW, (BEAM_GLOW_ALPHA << 24) | rgb);
        beam(base, top, BEAM_CORE, (BEAM_CORE_ALPHA << 24) | rgb);
    }

    //One see-through column from the golem up; blocks in front of it hide the part behind them
    private static void beam(Vec3 base, double top, double half, int argb) {
        AABB column = new AABB(base.x - half, base.y, base.z - half, base.x + half, top, base.z + half);
        Gizmos.cuboid(column, GizmoStyle.fill(argb));
    }

    /**
     * Finds the middle of the golem: the risen golem, else its head, else its recorded spot.
     *
     * @param partialTick the fraction of a tick since the last one
     * @return the point, or {@code null} if the golem has not been found
     */
    private Vec3 golemCentre(float partialTick) {
        if (golem != null && !golem.isRemoved()) {
            Vec3 feet = golem.getPosition(partialTick);
            //A name tag floats over the golem, so only the golem itself is lifted to its middle
            return golem instanceof IronGolem ? feet.add(0, golem.getBbHeight() / 2.0, 0) : feet;
        }
        if (tracker.isSpawned()) return null;
        if (headPos != null) return Vec3.atCenterOf(headPos);
        GolemSpot spot = tracker.spot();
        double[] at = spot == null ? null : spots.position(spot);
        return at == null ? null : new Vec3(at[0], at[1] + 0.5, at[2]);
    }

    /**
     * Draws the alert banner.
     *
     * @param graphics    the graphics
     * @param partialTick the frame interpolation
     */
    @Override
    public void onRenderHud(GuiGraphicsExtractor graphics, float partialTick) {
        if (bannerTicks <= 0 || banner == Alert.NONE || HudRenderer.isEditing() || !isPartOn(utilities)) return;
        Font font = Minecraft.getInstance().font;
        MutableComponent text = banner == Alert.STAGE_5
                ? Component.literal("S5 SPAWNED").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                : Component.literal("S4 Found").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        graphics.pose().pushMatrix();
        graphics.pose().translate(graphics.guiWidth() / 2f, graphics.guiHeight() * 0.22f);
        graphics.pose().scale(BANNER_SCALE, BANNER_SCALE);
        graphics.centeredText(font, text, 0, -font.lineHeight / 2, BANNER_COLOR);
        graphics.pose().popMatrix();
    }

    private void announce(Minecraft client, Alert reached) {
        if (!isPartOn(utilities) || !alert.getValue()) return;
        if (alertSound.getValue()) {
            //Stage 4 is the iron golem's death sound, stage 5 an anvil landing
            SoundEvent sound = reached == Alert.STAGE_5 ? SoundEvents.ANVIL_LAND : SoundEvents.IRON_GOLEM_DEATH;
            client.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0f, 1.0f));
        }
        if (alertBanner.getValue()) {
            banner = reached;
            bannerTicks = BANNER_TICKS;
        }
    }

    /**
     * Reads the stage from the tab list.
     *
     * @param client the client
     * @return the stage, or {@code null} if the tab list has no golem line
     */
    private GolemStage readStage(Minecraft client) {
        ClientPacketListener connection = client.getConnection();
        if (connection == null) return null;
        GolemStage found = null;
        String line = "";
        for (PlayerInfo entry : connection.getListedOnlinePlayers()) {
            Component name = entry.getTabListDisplayName();
            if (name == null) continue;
            String text = name.getString().trim();
            if (!text.toLowerCase(Locale.ROOT).startsWith("protector")) continue;
            line = text;
            found = GolemStage.fromTabLine(text);
            break;
        }
        protectorLine = line;
        return found;
    }

    //A placed head of any kind: on the ground or on a wall
    private static boolean isHead(ClientLevel level, BlockPos.MutableBlockPos pos, int x, int y, int z) {
        pos.set(x, y, z);
        return level.getBlockState(pos).getBlock() instanceof AbstractSkullBlock;
    }

    //The spawned golem's Iron Golem, not the name tag above it; only where the tab list shows a golem, so other Iron Golems are left alone
    private HighlightStyle highlightFor(Entity entity) {
        if (!isPartOn(utilities) || !(entity instanceof IronGolem)) return null;
        if (entity != golem && tracker.stage() == null) return null;
        return highlight.style();
    }

    //The golem after it spawned: the Iron Golem, or the name tag above it that names it
    private static boolean isSpawnedGolem(Entity entity) {
        if (entity instanceof IronGolem) return true;
        Component name = entity.getCustomName();
        return name != null && GolemTracker.isProtectorName(name.getString());
    }

    /**
     * Finds the spawned golem's Iron Golem or name tag nearest to the player.
     *
     * @param client the client
     * @param range  how far (blocks) to look
     * @return the entity, or {@code null} if there is none in reach
     */
    private Entity nearestSpawnedGolem(Minecraft client, int range) {
        if (client.level == null || client.player == null) return null;
        Entity best = null;
        double bestDistance = (double) range * range;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!isSpawnedGolem(entity)) continue;
            double distance = entity.distanceToSqr(client.player);
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = entity;
            }
        }
        return best;
    }

    /**
     * Finds the placed head nearest to the player.
     *
     * @param client the client
     * @param range  how far across (blocks) to look
     * @return the block, or {@code null} if there is none in reach
     */
    private BlockPos nearestHead(Minecraft client, int range) {
        List<BlockPos> found = headsNear(client, range);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * Lists the placed heads near the player, nearest first.
     *
     * @param client the client
     * @param range  how far across (blocks) to look
     * @return the blocks
     */
    private List<BlockPos> headsNear(Minecraft client, int range) {
        List<BlockPos> found = new ArrayList<>();
        ClientLevel level = client.level;
        if (level == null || client.player == null) return found;
        BlockPos center = client.player.blockPosition();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = center.getX() - range; x <= center.getX() + range; x++) {
            for (int z = center.getZ() - range; z <= center.getZ() + range; z++) {
                for (int y = center.getY() - HEAD_SCAN_HEIGHT; y <= center.getY() + HEAD_SCAN_HEIGHT; y++) {
                    if (isHead(level, pos, x, y, z)) found.add(pos.immutable());
                }
            }
        }
        found.sort((a, b) -> Double.compare(a.distSqr(center), b.distSqr(center)));
        return found;
    }

    /**
     * Registers {@code /qtgolem spots|mark|scan|reset}, all of them debug commands.
     *
     * @param dispatcher the client command dispatcher
     */
    @Override
    public void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        //All of these are debug commands: they only exist for players who turned on debug mode with /qt debug
        LiteralArgumentBuilder<FabricClientCommandSource> mark = ClientCommands.literal("mark");
        for (GolemSpot spot : GolemSpot.values()) {
            mark.then(ClientCommands.literal(spot.id()).executes(context -> executeMark(spot)));
        }
        mark.requires(source -> DebugMode.isEnabled());
        LiteralArgumentBuilder<FabricClientCommandSource> spotsCommand = ClientCommands.literal("spots");
        spotsCommand.requires(source -> DebugMode.isEnabled());
        spotsCommand.executes(this::executeSpots);
        LiteralArgumentBuilder<FabricClientCommandSource> scan = ClientCommands.literal("scan");
        scan.requires(source -> DebugMode.isEnabled());
        scan.executes(this::executeScan);
        LiteralArgumentBuilder<FabricClientCommandSource> reset = ClientCommands.literal("reset");
        reset.requires(source -> DebugMode.isEnabled());
        reset.executes(this::executeReset);
        LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommands.literal("qtgolem");
        root.then(spotsCommand);
        root.then(mark);
        root.then(scan);
        root.then(reset);
        dispatcher.register(root);
    }

    /**
     * Lists the commands for the help screen.
     *
     * @return command and description
     */
    @Override
    public Map<String, String> getCommandHelp() {
        Map<String, String> help = new LinkedHashMap<>();
        if (!DebugMode.isEnabled()) return help;
        help.put("/qtgolem spots", "List where each of the six golem spots is");
        help.put("/qtgolem mark <spot>", "Record a golem spot at the nearest placed head, or where you stand");
        help.put("/qtgolem scan", "List placed heads near you and what the tab list says");
        help.put("/qtgolem reset", "Forget the spots you recorded");
        return help;
    }

    private int executeSpots(CommandContext<FabricClientCommandSource> context) {
        QtChat.info("Golem spots (left, right and front as seen from the Dragon's Gate facing the egg):");
        for (GolemSpot spot : GolemSpot.values()) {
            double[] at = spots.position(spot);
            String where = at == null ? "not recorded yet, use /qtgolem mark " + spot.id()
                    : String.format(Locale.ROOT, "%.0f, %.0f, %.0f (%s)", at[0], at[1], at[2],
                            spots.isMarked(spot) ? "recorded" : "built in");
            QtChat.detail(spot.label() + ": " + where);
        }
        return 1;
    }

    private int executeMark(GolemSpot spot) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return 0;
        BlockPos head = nearestHead(client, MARK_RANGE);
        //After the golem spawned there is no head any more, so its own position is used
        Entity golem = head == null ? nearestSpawnedGolem(client, MARK_RANGE) : null;
        double x = head != null ? head.getX() + 0.5 : golem != null ? golem.getX() : client.player.getX();
        double y = head != null ? head.getY() : golem != null ? golem.getY() : client.player.getY();
        double z = head != null ? head.getZ() + 0.5 : golem != null ? golem.getZ() : client.player.getZ();
        spots.mark(spot, x, y, z);
        GolemSpotStore.save(spots);
        if (head != null || golem != null) tracker.setSpot(spot);
        QtChat.info(String.format(Locale.ROOT, "Recorded %s at %.1f, %.0f, %.1f from %s.", spot.label(), x, y, z,
                head != null ? "the nearest placed head"
                        : golem != null ? "the spawned golem"
                        : "where you stand (no placed head or golem within 24 blocks)"));
        return 1;
    }

    private int executeScan(CommandContext<FabricClientCommandSource> context) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null) return 0;
        QtChat.info("Golem scan:");
        QtChat.detail("Tab line: " + (protectorLine.isEmpty() ? "none" : protectorLine));
        GolemStage stage = tracker.stage();
        GolemSpot spot = tracker.spot();
        QtChat.detail("Stage: " + (stage == null ? "none" : stage.index() + " " + stage.label())
                + ", spot: " + (spot == null ? "none" : spot.label()));
        List<BlockPos> heads = headsNear(client, SCAN_RANGE);
        if (heads.isEmpty()) QtChat.detail("No placed head within " + SCAN_RANGE + " blocks.");
        for (int index = 0; index < Math.min(heads.size(), 10); index++) {
            BlockPos head = heads.get(index);
            GolemSpot near = spots.classify(head.getX() + 0.5, head.getY(), head.getZ() + 0.5);
            QtChat.detail(String.format(Locale.ROOT, "Placed head at %d, %d, %d (%s)", head.getX(), head.getY(),
                    head.getZ(), near == null ? "no spot" : near.label()));
        }
        for (Entity entity : client.level.entitiesForRendering()) {
            if (isSpawnedGolem(entity) && entity.distanceToSqr(client.player) <= (double) SCAN_RANGE * SCAN_RANGE) {
                QtChat.detail(String.format(Locale.ROOT, "%s at %.1f, %.1f, %.1f", entity instanceof IronGolem
                        ? "Iron Golem" : "Golem name tag (" + entity.getCustomName().getString() + ")",
                        entity.getX(), entity.getY(), entity.getZ()));
            }
        }
        return 1;
    }

    private int executeReset(CommandContext<FabricClientCommandSource> context) {
        spots.clearMarks();
        GolemSpotStore.save(spots);
        QtChat.info("Forgot the golem spots you recorded.");
        return 1;
    }

    //The card all three HUD elements share: a label and a value in the accent color
    private abstract class GolemCard extends HudWidget {

        private List<Component> lines = List.of();
        private Size size = new Size(0, 0);

        GolemCard(String id, String title, double x, double y) {
            super(id, title, x, y);
        }

        abstract String label();

        //The value while the game has it, or null if there is nothing to show
        abstract String liveValue();

        //What the editor shows when there is no live value
        abstract String sampleValue();

        abstract boolean enabledBySetting();

        @Override
        public boolean isShown() {
            return enabledBySetting() && liveValue() != null;
        }

        @Override
        public boolean isSwitchedOn() {
            return enabledBySetting();
        }

        @Override
        public Size measure(Font font) {
            String value = liveValue();
            if (value == null) value = sampleValue();
            lines = List.of(HudText.keyValue(id(), label(), Component.literal(value)));
            size = measureCard(font, lines);
            return size;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font) {
            drawCard(graphics, font, lines, size);
        }
    }

    private final class StageCard extends GolemCard {

        StageCard() {
            super(STAGE_ID, "Golem Stage", 0.02, 0.30);
        }

        @Override
        String label() {
            return "Golem Stage";
        }

        @Override
        String liveValue() {
            GolemStage stage = tracker.stage();
            return stage == null ? null : "S" + stage.index() + " (" + stage.label() + ")";
        }

        @Override
        String sampleValue() {
            return "S4 (Awakening)";
        }

        @Override
        boolean enabledBySetting() {
            return isPartOn(helperGuis) && showStage.getValue();
        }
    }

    private final class LocationCard extends GolemCard {

        LocationCard() {
            super(LOCATION_ID, "Golem Location", 0.02, 0.36);
        }

        @Override
        String label() {
            return "Golem Loc";
        }

        @Override
        String liveValue() {
            if (!tracker.hasBody()) return null;
            GolemSpot spot = tracker.spot();
            return spot == null ? "Unknown" : spot.label();
        }

        @Override
        String sampleValue() {
            return "Middle Front";
        }

        @Override
        boolean enabledBySetting() {
            return isPartOn(helperGuis) && showLocation.getValue();
        }
    }

    private final class S4Card extends GolemCard {

        S4Card() {
            super(S4_ID, "Golem S4 Timer", 0.02, 0.48);
        }

        @Override
        String label() {
            return "Since S4";
        }

        @Override
        String liveValue() {
            if (!s4Clock.isRunning() || tracker.stage() != GolemStage.AWAKENING) return null;
            return FightClock.formatMinutes(s4Clock.elapsed(nowMillis()));
        }

        @Override
        String sampleValue() {
            return "3m 12s";
        }

        @Override
        boolean enabledBySetting() {
            return isPartOn(helperGuis) && showS4Timer.getValue();
        }
    }

    private final class SpawnCard extends GolemCard {

        SpawnCard() {
            super(SPAWN_ID, "Golem Spawn", 0.02, 0.42);
        }

        @Override
        String label() {
            return "Golem Spawn";
        }

        @Override
        String liveValue() {
            if (!tracker.spawnCountdown().isRunning()) return null;
            //A ~ marks a countdown that is only a guess, from joining at stage 5
            return (tracker.isRough() ? "~" : "") + tracker.spawnCountdown().format();
        }

        @Override
        String sampleValue() {
            return "20.0s";
        }

        @Override
        boolean enabledBySetting() {
            return isPartOn(helperGuis) && showSpawn.getValue();
        }
    }
}
