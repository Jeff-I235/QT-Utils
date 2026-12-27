package com.qtutils.client.features.end.golem;

import com.qtutils.client.features.end.boss.BossEvents;
import com.qtutils.client.features.end.boss.BossEvents.Boss;
import com.qtutils.client.features.end.boss.LootScan;
import com.qtutils.client.data.GameData;
import com.qtutils.client.visibility.EntityVisibility;
import com.qtutils.client.data.TabList;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.featuremanager.settings.HeadingSetting;
import com.qtutils.client.featuremanager.settings.Setting;
import com.qtutils.client.features.end.boss.BossHealth;
import com.qtutils.client.features.end.boss.FightClock;
import com.qtutils.client.features.end.boss.LeaderboardLinks;
import com.qtutils.client.features.end.boss.LabelRules;
import com.qtutils.client.features.end.boss.RareStreak;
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
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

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
    private static final Identifier EXPLOSION_SOUND =
            Identifier.fromNamespaceAndPath("minecraft", "entity.generic.explode");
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
    //The island a stage is read on; a warp within it stays in the lobby
    private static final String END_AREA = "The End";

    //The heading Golem Tools and the Golem Tracker sit under in the settings window
    static final String GOLEM_SUBGROUP = "Golem";
    private static final int BANNER_SCALE = 4;
    private static final int BANNER_COLOR = 0xFFFFFFFF;

    //The config key of the page Alerts & Chat, Visuals & Sound and Warps used to be
    private static final String FORMER_PART = "utilities";

    private final Part hud;
    private final Part alerts;
    private final Part visuals;
    private final Part warps;
    private final RareStreak rareStreak = new RareStreak();
    private final BooleanSetting alert;
    private final BooleanSetting alertSound;
    private final BooleanSetting alertBanner;
    private final BooleanSetting showStage;
    private final BooleanSetting showLocation;
    private final BooleanSetting showSpawn;
    private final BooleanSetting showHealthBar;
    private final BooleanSetting showS4Timer;
    private final BooleanSetting s4Message;
    private final BooleanSetting confirmWarp;
    private final BooleanSetting cancelQueuedWarp;
    private final BooleanSetting rareDropAlert;
    private final BooleanSetting oldLobbyAlert;
    private final BooleanSetting muteExplosions;
    private final BooleanSetting hideDamage;
    private final BooleanSetting hideArrows;
    private final GolemWarpGuard warpGuard = new GolemWarpGuard();
    private final LobbyAge lobbyAge = new LobbyAge();
    private final HighlightSettings highlight;
    private final BooleanSetting waypoint;
    private final ColorSetting waypointColor;
    private final BooleanSetting lootWeight;
    private final BooleanSetting fightStats;
    private final BooleanSetting hideShard;

    private final GolemSpots spots = GolemSpots.withStart();
    private final GolemTracker tracker = new GolemTracker(ServerClock.shared());
    private final BossHealth health = new BossHealth();
    private int healthReads;
    //Ticks left to keep the bar up, at zero, after the golem died
    private int healthLinger;
    private final BossEvents bosses;
    private final FightClock fightClock = new FightClock();
    //Times stage 4; started from 0 at the stage change, or when a lobby is joined during stage 4
    private final FightClock s4Clock = new FightClock();
    //What Golem Sharing knows about stage 4, also from other players; empty while that is off
    private final SharedS4 sharedS4;
    //Whether each spot's chunks were loaded at the last look, so a spot is searched the tick they arrive
    private final boolean[] spotLoaded = new boolean[GolemSpot.values().length];
    //Which spots were searched and held no head
    private final SpotSearch spotSearch = new SpotSearch();
    //Whether the spot shown was worked out from the others being empty, so seeing the golem can correct it
    private boolean spotInferred;

    private ClientLevel lastLevel;
    private ClientPacketListener lastConnection;
    private BlockPos headPos;
    private Entity golem;
    //Where the golem was last seen, kept after it is removed so its death has a place
    private Vec3 lastGolemPos;
    //A finished fight, printed on the next tick so it comes after the leaderboard
    private BossEvents.Death pendingReport;
    //The stage 4 line, printed on the next tick so it comes after the message that ended it
    private Component pendingS4Line;
    private int tick;
    //The tab list and entities handed over this tick
    private TabList tabList;
    private Iterable<Entity> nearby;
    //The client tick the fight window stays open until after the golem died
    private int lingerUntilTick;
    private Alert banner = Alert.NONE;
    private int bannerTicks;
    private String protectorLine = "";

    /**
     * Creates the feature and its HUD elements.
     *
     * @param bosses tells it when the golem dies, and is told how the fight went
     * @param loot   the golem's drops
     * @param stage4 what Golem Sharing knows about stage 4
     */
    public GolemFeature(BossEvents bosses, LootScan<GolemLootParser.Drop> loot, SharedS4 stage4) {
        super("Golem Tools",
                "",
                Category.END, false);
        this.sharedS4 = stage4;
        this.hud = startPart("HUD", "");
        hud.on().key("helper_guis");
        this.showStage = registerSetting(new BooleanSetting("Stage", "", false).key("show_stage"));
        this.showLocation = registerSetting(new BooleanSetting("Location", "", false).key("show_location"));
        this.showSpawn = registerSetting(new BooleanSetting("Spawn Timer", "", false).key("show_spawn_timer"));
        this.showS4Timer = registerSetting(new BooleanSetting("Stage 4 Timer", "", false).key("show_s4_timer"));
        this.showHealthBar = registerSetting(new BooleanSetting("Health Bar",
                "Only works close to the golem.", false).key("show_health_bar"));

        this.alerts = startPart("Alerts & Chat", "");
        alerts.on().key("alerts_chat").formerKey(FORMER_PART);
        registerSetting(new HeadingSetting("Alerts"));
        this.alert = registerSetting(new BooleanSetting("Stage 4 / 5 Alert",
                "Alerts you with a sound, a banner or both.", false).key("s4_s5_alert"));
        this.alertSound = registerSetting(new BooleanSetting("Alert Sound", "", false));
        this.alertBanner = registerSetting(new BooleanSetting("Alert Banner", "", false));
        this.rareDropAlert = registerSetting(new BooleanSetting("Rare Drop Alert",
                "Alerts you when you get a Tier Boost Core, Protection VII or Pearlescent Dye.", false));
        this.oldLobbyAlert = registerSetting(new BooleanSetting("Old Lobby Alert",
                "Warns you in chat at stage 4 if the lobby is 30 or more days old and may restart.", false));
        registerSetting(new HeadingSetting("Chat Messages"));
        this.s4Message = registerSetting(new BooleanSetting("Stage 4 Time", "", false).key("s4_time_in_chat"));
        this.lootWeight = registerSetting(new BooleanSetting("Loot Weight", "", false));
        this.fightStats = registerSetting(new BooleanSetting("Fight Time & DPS", "", false));
        this.hideShard = registerSetting(new BooleanSetting("Hide Shard Message", "", false));

        this.visuals = startPart("Visuals & Sound", "");
        visuals.on().key("visuals").formerKey(FORMER_PART);
        registerSetting(new HeadingSetting("Highlight"));
        this.highlight = new HighlightSettings(GuiTheme.current()::accent, HighlightMode.OFF)
                .legacyColor(0xFFFF5555);
        for (Setting<?> setting : highlight.all()) registerSetting(setting);
        Highlights.add(IronGolem.class, () -> isPartOn(visuals) && highlight.style().active(), this::highlightFor);
        registerSetting(new HeadingSetting("Waypoint"));
        this.waypoint = registerSetting(new BooleanSetting("Waypoint", "", false));
        this.waypointColor = registerSetting(new ColorSetting("Waypoint Color", "",
                GuiTheme.current()::accent).legacyDefault(0xFFFFAA00));
        registerSetting(new HeadingSetting("During the Fight"));
        this.muteExplosions = registerSetting(new BooleanSetting("Mute Explosions", "", false));
        this.hideDamage = registerSetting(new BooleanSetting("Hide Damage Numbers", "", false));
        this.hideArrows = registerSetting(new BooleanSetting("Hide Other Players' Arrows", "", false));

        this.warps = startPart("Warps", "");
        warps.on().key("warps").formerKey(FORMER_PART);
        this.confirmWarp = registerSetting(new BooleanSetting("Confirm Warp at Stage 4",
                "Makes you send a warp twice to leave the lobby.", false).key("confirm_warp_at_s4"));
        this.cancelQueuedWarp = registerSetting(new BooleanSetting("Cancel Queued Warp at Stage 4 / 5",
                "", false).key("cancel_queued_warp_at_s4_s5"));
        observeTabList(tab -> tabList = tab);
        observeEntities(entities -> nearby = entities);
        observeChat((text, now, hidden) -> onChat(text));
        this.bosses = bosses;
        bosses.timeWith(Boss.GOLEM, this::finishedFight);
        bosses.onDeath(Boss.GOLEM, this::onGolemDied);
        loot.onDrop(this::showRareDrop);
        EntityVisibility.shared().hideEntities(AbstractArrow.class,
                () -> isEnabled() && isPartOn(visuals) && hideArrows.getValue() && inFightWindow(),
                GameData.shared().arrows()::isOtherPlayers);
        EntityVisibility.shared().hideNameTags(ArmorStand.class,
                () -> isEnabled() && isPartOn(visuals) && hideDamage.getValue() && inFightWindow(),
                GolemFeature::isDamageNumber);
        WorldGizmos.register(this::drawWaypoint);
        registerHudWidget(new StageCard(), showStage);
        registerHudWidget(new LocationCard(), showLocation);
        registerHudWidget(new SpawnCard(), showSpawn);
        registerHudWidget(new S4Card(), showS4Timer);
        registerHudWidget(new HealthBarWidget("golem_health", "Golem Health", 0.37, 0.14,
                () -> isPartOn(hud) && showHealthBar.getValue(),
                this::healthDisplay, () -> 0,
                new HealthBarWidget.Display("End Stone Protector", 0.62, "3.1M / 5M (62%)")), showHealthBar);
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
        if (!isEnabled() || !isPartOn(warps) || !confirmWarp.getValue()) return false;
        if (WarpIslands.staysOnIsland(command, END_AREA)) return false;
        if (!warpGuard.holdBack(command, stageIndex(), System.currentTimeMillis())) return false;
        String bare = command.trim().startsWith("/") ? command.trim().substring(1) : command.trim();
        QtChat.detail(String.format(Locale.ROOT, "The golem is at stage 4. Send /%s again within %ds to leave.",
                bare, GolemWarpGuard.CONFIRM_MILLIS / 1000));
        return true;
    }

    /**
     * Mutes explosion sounds from stage 5 until 2 seconds after the golem dies.
     *
     * @param soundId the sound event identifier
     * @return {@code true} to mute it
     */
    @Override
    public boolean blocksSound(Identifier soundId) {
        return isPartOn(visuals) && muteExplosions.getValue() && soundId.equals(EXPLOSION_SOUND) && inFightWindow();
    }

    //Hides the line about the shard; the Golem Tracker still counts it
    @Override
    public boolean hidesChat(String text) {
        return isPartOn(alerts) && hideShard.getValue() && GolemLootParser.shardsIn(text) > 0;
    }

    private static boolean isDamageNumber(ArmorStand stand) {
        Component name = stand.getCustomName();
        return name != null && LabelRules.isDamageNumber(name.getString());
    }

    private boolean inFightWindow() {
        return GolemFightWindow.active(tracker.stage(), tracker.isSpawned(), tracker.isDead(),
                fightClock.isRunning(), tick, lingerUntilTick);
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
            if (!isEnabled() || !isPartOn(warps) || !cancelQueuedWarp.getValue()) return null;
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
        warpGuard.reset();
        lobbyAge.reset();
        fightClock.reset();
        s4Clock.reset();
        lingerUntilTick = 0;
        bannerTicks = 0;
        headPos = null;
        golem = null;
        lastGolemPos = null;
        Arrays.fill(spotLoaded, false);
        spotSearch.reset();
        spotInferred = false;
    }

    //Looks for the spawn and tremor messages
    private void onChat(String text) {
        tracker.onChat(text);
        Alert early = tracker.takeChatAlert();
        //The tremor message at stage 3 puts the golem at stage 4 a couple of seconds before the tab list does
        if (early == Alert.STAGE_4) s4Clock.start(nowMillis(), true);
        if (early == Alert.STAGE_5) stage5Reached();
        if (early != Alert.NONE) announce(Minecraft.getInstance(), early);
    }

    /**
     * Makes the names on the leaderboard open the profile viewer when clicked, whatever the settings.
     *
     * @param message the incoming message
     * @return the message, with a click on the name if it is a leaderboard line
     */
    @Override
    public Component onModifyGameMessage(Component message) {
        return bosses.isReading(Boss.GOLEM) ? LeaderboardLinks.link(message) : message;
    }

    //How the fight that just ended went, or null while the feature is off
    private BossEvents.Fight finishedFight() {
        if (!isEnabled()) return null;
        //Server ticks, so a lagging server does not lower the DPS
        long elapsed = fightClock.elapsed(nowMillis(), ServerClock.shared().ticks(), true);
        Vec3 place = golem != null && !golem.isRemoved() ? golem.position() : lastGolemPos;
        return new BossEvents.Fight(elapsed, fightClock.isRunning(), fightClock.fromSpawn(),
                place == null ? Double.NaN : place.x, place == null ? Double.NaN : place.y,
                place == null ? Double.NaN : place.z);
    }

    //Stops the fight clock at the kill and keeps the result for the next tick
    private void onGolemDied(BossEvents.Death death) {
        if (death.result().damaged()) rareStreak.onKill();
        if (!isEnabled()) return;
        pendingReport = death;
        lastGolemPos = null;
        fightClock.reset();
        lingerUntilTick = tick + GolemFightWindow.LINGER_TICKS;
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
        checkLobbyAge(client.level);

        GolemStage before = tracker.stage();
        Alert reached = tracker.onTabRead(readStage());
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

    //Says once that the lobby is old enough to restart, at stage 4
    private void checkLobbyAge(ClientLevel level) {
        if (!isPartOn(alerts) || !oldLobbyAlert.getValue()) return;
        long age = level.getOverworldClockTime();
        boolean stage4 = tracker.stage() == GolemStage.AWAKENING;
        if (lobbyAge.update(age, END_AREA.equals(tabList.area()), stage4)) QtChat.info(LobbyAge.message(age));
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
        for (Entity entity : nearby) {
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
        if (tracker.needsSpot() || spotInferred) {
            GolemSpot spot = spots.nearest(golem.getX(), golem.getY(), golem.getZ(), SPAWNED_REACH);
            if (spot != null) {
                tracker.setSpot(spot);
                spotInferred = false;
            }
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
        for (Entity entity : nearby) {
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
        if (tracker.isDead() || stage == null || !stage.hasBody()) {
            //The next golem starts a new search
            spotSearch.reset();
            spotInferred = false;
        }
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
                spotInferred = false;
                return;
            }
            spotSearch.foundEmpty(spot);
        }
        //Five spots seen empty: the golem is at the sixth, whose blocks may not be loaded yet
        GolemSpot left = spotSearch.lastLeft();
        if (left != null && tracker.spot() == null) {
            tracker.setSpot(left);
            spotInferred = true;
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
     * keeps the chat line for the next tick. The tracker counts the player's own wait, the line
     * says how long stage 4 took as far as anyone knows. With no stage 4 seen in this lobby the
     * wait is 0 and nothing is printed.
     */
    private void stage5Reached() {
        boolean timed = s4Clock.isRunning();
        long now = nowMillis();
        long waited = timed ? s4Clock.elapsed(now) : 0;
        SharedS4.Start start = s4Start(now);
        s4Clock.reset();
        bosses.golemSpawnWaited(waited);
        if (!timed || !isPartOn(alerts) || !s4Message.getValue()) return;
        pendingS4Line = GolemReport.s4Line(now - start.startedAt(), start.seen(), sharedS4.isFromOthers(start));
    }

    //When stage 4 began, as far as this or Golem Sharing knows
    private SharedS4.Start s4Start(long now) {
        return sharedS4.bestWith(new SharedS4.Start(now - s4Clock.elapsed(now), s4Clock.fromSpawn()));
    }

    //Shows the rare drop notice for a Tier Boost Core, a Protection VII book or a dye
    private void showRareDrop(GolemLootParser.Drop drop) {
        if (!drop.item().isRare()) return;
        boolean streak = rareStreak.onRareDrop();
        if (!isEnabled() || !isPartOn(alerts) || !rareDropAlert.getValue()) return;
        GolemLootItem item = drop.item();
        RareDropAlert.show(item.display(), item.rarity().rgb(), item.rarity() == GolemLootItem.Rarity.CHROMA,
                iconFor(item), streak);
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
        BossEvents.Death report = pendingReport;
        if (report == null) return;
        pendingReport = null;
        BossEvents.Fight fight = report.fight();
        if (!report.result().damaged() || !isPartOn(alerts)) return;
        if (lootWeight.getValue()) QtChat.send(GolemReport.weightLine(report.result()));
        if (fightStats.getValue() && fight.timed()) {
            QtChat.send(GolemReport.fightLine(report.result(), fight.elapsedMillis(), fight.fromSpawn()));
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
        if (!isPartOn(visuals) || !waypoint.getValue() || client.player == null || level != lastLevel) return;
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
     * Finds the middle of the golem: the risen golem, else its head, else its known spot.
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
        if (bannerTicks <= 0 || banner == Alert.NONE || HudRenderer.isEditing() || !isPartOn(alerts)) return;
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
        if (!isPartOn(alerts) || !alert.getValue()) return;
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
     * @return the stage, or {@code null} if the tab list has no golem line
     */
    private GolemStage readStage() {
        GolemStage found = null;
        String line = "";
        for (String text : tabList.texts()) {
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
    private HighlightStyle highlightFor(IronGolem entity) {
        return entity == golem || tracker.stage() != null ? highlight.style() : null;
    }

    //The golem after it spawned: the Iron Golem, or the name tag above it that names it
    private static boolean isSpawnedGolem(Entity entity) {
        if (entity instanceof IronGolem) return true;
        Component name = entity.getCustomName();
        return name != null && GolemTracker.isProtectorName(name.getString());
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
            return isPartOn(hud) && showStage.getValue();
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
            return isPartOn(hud) && showLocation.getValue();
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
            long now = nowMillis();
            SharedS4.Start start = s4Start(now);
            //A ~ marks a time from another player who was not there from the start either
            boolean rough = !start.seen() && sharedS4.isFromOthers(start);
            return (rough ? "~" : "") + FightClock.formatMinutes(now - start.startedAt());
        }

        @Override
        String sampleValue() {
            return "3m 12s";
        }

        @Override
        boolean enabledBySetting() {
            return isPartOn(hud) && showS4Timer.getValue();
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
            return isPartOn(hud) && showSpawn.getValue();
        }
    }
}
