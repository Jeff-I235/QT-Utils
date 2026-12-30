package com.qtutils.client.features.end.dragon;

import com.qtutils.client.features.end.RareDrops;
import com.qtutils.client.features.end.boss.BossEvents;
import com.qtutils.client.features.end.boss.BossEvents.Boss;
import com.qtutils.client.features.end.boss.LootScan;
import com.qtutils.client.visibility.EntityVisibility;
import com.qtutils.client.data.TabList;
import com.qtutils.client.data.Sidebar;
import com.qtutils.client.data.GameData;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.featuremanager.settings.HeadingSetting;
import com.qtutils.client.featuremanager.settings.Setting;
import com.qtutils.client.features.end.boss.BossHealth;
import com.qtutils.client.features.end.boss.BossLeaderboardReader;
import com.qtutils.client.features.end.boss.FightClock;
import com.qtutils.client.features.end.boss.LeaderboardLinks;
import com.qtutils.client.features.end.boss.RareStreak;
import com.qtutils.client.features.highlight.HighlightMode;
import com.qtutils.client.features.highlight.HighlightSettings;
import com.qtutils.client.features.highlight.HighlightStyle;
import com.qtutils.client.features.highlight.Highlights;
import com.qtutils.client.features.highlight.WorldGizmos;
import com.qtutils.client.features.util.ServerClock;
import com.qtutils.client.features.util.ServerPing;
import com.qtutils.client.features.util.TickCountdown;
import com.qtutils.client.features.warp.WarpRule;
import com.qtutils.client.features.warp.WarpRules;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.hud.HealthBarWidget;
import com.qtutils.client.hud.HudText;
import com.qtutils.client.hud.HudWidget;
import com.qtutils.client.hud.RareDrop;
import com.qtutils.client.hud.RareDropAlert;
import com.qtutils.client.mixin.BossHealthOverlayAccessor;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Follows the Ender Dragon fights in The End. Helper GUIs shows a countdown from the eighth
 * Summoning Eye to the spawn, and one from the dragon's death until its egg is back. Utilities prints your loot quality, with the drops it reaches for
 * that dragon, and the fight time with your damage per second after the dragon dies, highlights
 * the dragon and its end crystals, makes the names on the leaderboard open the profile viewer when
 * clicked, drops a queued warp when the dragon spawns or an eye goes in, and shows a rare drop
 * notice when an Ender Dragon pet, a Power VII book or a dye drops for you. Everything is read from chat, the world
 * and the server's ticks; nothing is sent.
 */
public final class DragonFeature extends Feature implements WarpRule {

    private static final String SPAWN_ID = "dragon_spawn";
    private static final String EGG_ID = "dragon_egg";
    private static final long NANOS_PER_MILLI = 1_000_000L;
    //How often the tab list is read (half a second), and how long after a death it is left alone (5 seconds)
    private static final int TAB_READ_TICKS = 10;
    private static final int TAB_QUIET_TICKS = 100;
    //How long the health bar stays up after a dragon died (10 seconds)
    private static final int HEALTH_LINGER_TICKS = 200;
    //How long after the spawn message the egg's blocks may still be flying (10 seconds)
    private static final int EGG_LINGER_TICKS = 200;
    //How long a late egg is waited for (45 seconds)
    private static final int EGG_LATE_TICKS = 900;
    //Where the egg stands, and how far from there its blocks start
    private static final double EGG_X = -671.0;
    private static final double EGG_Z = -276.0;
    private static final double EGG_RADIUS = 20.0;
    //Gold, the color of a legendary dye

    //The config key of the page Alerts & Chat, Visuals and Warps used to be
    private static final String FORMER_PART = "utilities";

    private final Part hud;
    private final Part alerts;
    private final Part visuals;
    private final Part warps;
    private final RareStreak rareStreak = new RareStreak();
    private final BooleanSetting showSpawn;
    private final BooleanSetting showEgg;
    private final BooleanSetting showHealthBar;
    private final BooleanSetting matchHealthBar;
    private final BooleanSetting hideVanillaBar;
    private final BooleanSetting matchHighlight;
    private final BooleanSetting cleanBossBar;
    private final BooleanSetting lootQuality;
    private final BooleanSetting fightStats;
    private final HighlightSettings highlight;
    private final HighlightSettings crystalHighlight;
    private final BooleanSetting rareDropAlert;
    private final BooleanSetting cancelOnSpawn;
    private final BooleanSetting cancelOnEyes;
    private final BooleanSetting hideEggBlocks;
    private final BooleanSetting hideArrows;
    private final BooleanSetting showAim;
    private final ColorSetting aimColor;
    private final AimMarker aimMarker = new AimMarker();
    //Whether the dragon died since the last tick, so the marker can be judged
    private boolean judgeAim;
    //Ticks left of the window after the spawn message
    private int eggTicks;
    //What the tab list last said about the dragon, read twice a second and on joining
    private DragonTab.Reading tabReading = DragonTab.NONE;
    private int tabTicks;
    //The sidebar, tab list and entities handed over this tick
    private Sidebar sidebar;
    private TabList tabList;
    private Iterable<Entity> nearby;
    //Client ticks after a death in which the tab list is not trusted, as it still shows the dead dragon
    private int tabQuiet;

    private final DragonTracker tracker = new DragonTracker();
    private final BossHealth health = new BossHealth();
    private final DragonBossBar barWatch = DragonBossBar.watch();
    //Stuck bars left out of the drawing, with how each looked when it was hidden. They stay in the game's own list: the server keeps sending them updates, and the game crashes on one for a bar it does not have
    private final Map<UUID, String> hiddenBars = new HashMap<>();
    private final BossEvents bosses;
    private final TickCountdown countdown = new TickCountdown(ServerClock.shared());
    //From a death until the egg is back, and the ticks it is late
    private final TickCountdown eggCountdown = new TickCountdown(ServerClock.shared());
    private int eggLate;
    private final FightClock fightClock = new FightClock();

    private ClientLevel lastLevel;
    private Report pendingReport;
    //Ticks left to keep the health bar after the last sign of a living dragon
    private int healthTicks;
    //Ticks left to keep the bar up, at zero, after a dragon died, and which dragon it was
    private int healthLinger;
    private DragonType lingerType;
    private int healthReads;

    /**
     * A finished fight, printed on the next tick so it comes after the leaderboard.
     *
     * @param result  what the leaderboard said
     * @param type    the dragon, or {@code null} if its spawn was not seen
     * @param eyes    the eyes you placed
     * @param elapsed how long the fight took in milliseconds, counted in server ticks
     * @param timed   whether the spawn was seen, so the fight was timed
     */
    private record Report(BossLeaderboardReader.Result result, DragonType type, int eyes, long elapsed, boolean timed) {}

    /**
     * Creates the feature, its two pages and its countdown element.
     *
     * @param bosses tells it when a dragon dies
     * @param loot   the dragons' drops
     */
    public DragonFeature(BossEvents bosses, LootScan<DragonDrops.Drop> loot) {
        super("Dragon Tools",
                "",
                Category.END, false);
        this.hud = startPart("HUD", "");
        hud.on().key("helper_guis");
        this.showSpawn = registerSetting(new BooleanSetting("Spawn Timer", "", false).key("show_spawn_timer"));
        this.showEgg = registerSetting(new BooleanSetting("Egg Respawn Timer", "", false));
        this.showHealthBar = registerSetting(new BooleanSetting("Health Bar", "", false).key("show_health_bar"));
        this.matchHealthBar = registerSetting(new BooleanSetting("Match Health Bar to Dragon",
                "Colors it by dragon type.", false));
        this.hideVanillaBar = registerSetting(new BooleanSetting("Hide Vanilla Boss Bar", "", false));
        HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, this::withoutDragonBars);

        this.alerts = startPart("Alerts & Chat", "");
        alerts.on().key("alerts_chat").formerKey(FORMER_PART);
        registerSetting(new HeadingSetting("Alerts"));
        this.rareDropAlert = registerSetting(new BooleanSetting("Rare Drop Alert",
                "Alerts you when you get an Ender Dragon pet, Power VII or Pearlescent Dye.", false));
        registerSetting(new HeadingSetting("Chat Messages"));
        this.lootQuality = registerSetting(new BooleanSetting("Loot Quality", "", false));
        this.fightStats = registerSetting(new BooleanSetting("Fight Time & DPS", "", false));

        this.visuals = startPart("Visuals", "");
        visuals.on().key("visuals").formerKey(FORMER_PART);
        registerSetting(new HeadingSetting("Dragon Highlight"));
        this.highlight = new HighlightSettings(GuiTheme.current()::accent, HighlightMode.OFF);
        for (Setting<?> setting : highlight.all()) registerSetting(setting);
        this.matchHighlight = registerSetting(new BooleanSetting("Match Highlight to Dragon",
                "Colors it by dragon type.", false));
        registerSetting(new HeadingSetting("End Crystal Highlight"));
        this.crystalHighlight = new HighlightSettings("Crystal", GuiTheme.current()::accent, HighlightMode.OFF);
        for (Setting<?> setting : crystalHighlight.all()) registerSetting(setting);
        //Any Ender Dragon, which on Hypixel only fly in the Dragon's Nest, and the end crystals on the pillars
        Highlights.add(guard(), EnderDragon.class, () -> isPartOn(visuals) && highlight.style().active(),
                dragon -> isUp(dragon) ? dragonHighlight() : null);
        Highlights.add(guard(), EndCrystal.class, () -> isPartOn(visuals) && crystalHighlight.style().active(),
                crystal -> crystalHighlight.style());
        registerSetting(new HeadingSetting("During the Fight"));
        this.hideArrows = registerSetting(new BooleanSetting("Hide Other Players' Arrows", "", false));
        this.hideEggBlocks = registerSetting(new BooleanSetting("Hide Egg Explosion", "", false));
        this.cleanBossBar = registerSetting(new BooleanSetting("Remove Stuck Boss Bar",
                "Hides the dragon's boss bar if it stays after the dragon is gone.", false));

        registerSetting(new HeadingSetting("Aim Marker"));
        this.showAim = registerSetting(new BooleanSetting("Show Where to Aim",
                "Shows where to shoot a bow to hit the dragon.", false));
        //Hypixel's rules may not allow it
        showAim.markAyor();
        this.aimColor = registerSetting(new ColorSetting("Aim Marker Color", "", GuiTheme.current()::accent));
        WorldGizmos.register(guard(), (client, level, partialTick) -> {
            if (showsAim() && level == lastLevel) aimMarker.draw(client, partialTick, aimColor.getValue() & 0xFFFFFF);
        });

        this.warps = startPart("Warps", "");
        warps.on().key("warps").formerKey(FORMER_PART);
        this.cancelOnSpawn = registerSetting(new BooleanSetting("Cancel Queued Warp on Dragon Spawn", "", false));
        this.cancelOnEyes = registerSetting(new BooleanSetting("Cancel Queued Warp on Eye Placed",
                "Also cancels it when 5 or more eyes are already in.", false));
        registerHudWidget(new SpawnCard(), showSpawn);
        registerHudWidget(new EggCard(), showEgg);
        registerHudWidget(new HealthBarWidget("dragon_health", "Dragon Health", 0.37, 0.07,
                () -> isPartOn(hud) && showHealthBar.getValue(),
                this::healthDisplay, this::healthBarRgb,
                new HealthBarWidget.Display("Superior Dragon", 0.47, "4.2M / 9M (47%)")), showHealthBar);
        observeSidebar(shown -> sidebar = shown);
        observeTabList(shown -> tabList = shown);
        observeEntities(entities -> nearby = entities);
        //Also while another mod hides the lines
        observeChat((text, now, hidden) -> onChat(text));
        observeHiddenChat((text, now, hidden) -> onChat(text));
        this.bosses = bosses;
        bosses.onDeath(Boss.DRAGON, guard().consumer(death -> onDragonDied(death.result())));
        loot.onDrop(guard().consumer(this::showRareDrop));
        EntityVisibility.shared().hideEntities(guard(), AbstractArrow.class,
                () -> isEnabled() && isPartOn(visuals) && hideArrows.getValue() && inFight(),
                GameData.shared().arrows()::isOtherPlayers);
        EntityVisibility.shared().hideEntities(guard(), Display.BlockDisplay.class,
                () -> isEnabled() && isPartOn(visuals) && hideEggBlocks.getValue() && eggMayExplode(),
                DragonFeature::isByEgg);
        WarpRules.register(guard(), this);
    }

    /**
     * Lists the dragon's pages under Dragon, in End.
     *
     * @return the subgroup
     */
    @Override
    public String getSubgroup() {
        return "Dragon";
    }

    /**
     * Forgets the lobby when the feature is turned off.
     */
    @Override
    protected void onDisable() {
        resetLobby();
        lastLevel = null;
    }

    private void resetLobby() {
        tracker.reset();
        countdown.cancel();
        eggCountdown.cancel();
        fightClock.reset();
        pendingReport = null;
        health.reset();
        barWatch.reset();
        hiddenBars.clear();
        aimMarker.restart();
        aimMarker.takeReport();
        judgeAim = false;
        healthTicks = 0;
        healthLinger = 0;
        tabReading = DragonTab.NONE;
        tabTicks = 0;
        tabQuiet = 0;
        eggTicks = 0;
    }

    //Reads the eye and spawn messages
    private void onChat(String text) {
        for (String line : text.split("\n")) {
            DragonTracker.Event event = tracker.onChat(line);
            if (event == DragonTracker.Event.DIED) {
                eggCountdown.start(DragonTracker.EGG_TICKS);
                eggLate = 0;
            } else if (event != DragonTracker.Event.NONE) {
                //Eyes can only go in once the egg is back
                eggCountdown.cancel();
            }
            if (event == DragonTracker.Event.ALL_EYES) {
                countdown.start(DragonTracker.SPAWN_TICKS);
            } else if (event == DragonTracker.Event.SPAWNED) {
                countdown.cancel();
                eggTicks = EGG_LINGER_TICKS;
                aimMarker.restart();
                health.reset();
                healthLinger = 0;
                //Still running if the last leaderboard was missed
                fightClock.reset();
                fightClock.start(nowMillis(), ServerClock.shared().ticks(), true);
            }
        }
    }

    /**
     * Makes the names on the leaderboard open the profile viewer when clicked, whatever the settings.
     *
     * @param message the incoming message
     * @return the message, with a click on the name if it is a leaderboard line
     */
    @Override
    public Component onModifyGameMessage(Component message) {
        return bosses.isReading(Boss.DRAGON) ? LeaderboardLinks.link(message) : message;
    }

    //Keeps the result for the next tick
    private void onDragonDied(BossLeaderboardReader.Result result) {
        if (result.damaged()) rareStreak.onKill();
        if (!isEnabled()) return;
        judgeAim = true;
        DragonType type = currentType() != null ? currentType() : DragonType.fromName(result.boss());
        boolean timed = fightClock.isRunning();
        //Server ticks, so a lagging server does not lower the DPS
        long elapsed = fightClock.elapsed(nowMillis(), ServerClock.shared().ticks(), true);
        pendingReport = new Report(result, type, tracker.yours(), elapsed, timed);
        //The bar stays up at zero for a while, so the kill can be seen
        health.markDead();
        healthLinger = health.isKnown() ? HEALTH_LINGER_TICKS : 0;
        lingerType = type;
        healthTicks = 0;
        fightClock.reset();
        countdown.cancel();
        tracker.onDeath();
        tabReading = DragonTab.NONE;
        tabQuiet = TAB_QUIET_TICKS;
    }

    /**
     * Prints the report after a kill, follows the dragon, and forgets the lobby when the world
     * changes.
     *
     * @param client the client
     */
    @Override
    public void onClientTick(Minecraft client) {
        printReport();
        if (client.level != lastLevel) {
            lastLevel = client.level;
            resetLobby();
        }
        if (tabQuiet > 0) tabQuiet--;
        if (eggTicks > 0) eggTicks--;
        if (eggCountdown.isFinished() && ++eggLate > EGG_LATE_TICKS) eggCountdown.cancel();
        if (++tabTicks % TAB_READ_TICKS == 0) refreshTab(client);
        watchDragons(client);
        followAim(client);
    }

    private boolean showsAim() {
        return isEnabled() && isPartOn(visuals) && showAim.getValue();
    }

    private void followAim(Minecraft client) {
        if (showsAim() && client.level != null && client.player != null) aimMarker.tick(client, nearby);
        else aimMarker.restart();
        if (!judgeAim) return;
        judgeAim = false;
        String report = aimMarker.takeReport();
        if (report == null || !DebugMode.isEnabled()) return;
        ServerPing ping = ServerPing.shared();
        long now = Util.getMillis();
        QtChat.detail(report + String.format(Locale.ROOT, " (ping %s%.0f ms).", ping.isKnown(now) ? "" : "unknown, taken as ", ping.millis(now)));
    }

    //Shows the rare drop notice for an Ender Dragon pet, a Power VII book or a dye
    private void showRareDrop(DragonDrops.Drop drop) {
        RareDrop rare = RareDrops.byId(drop.item().key());
        if (rare == null) return;
        boolean streak = rareStreak.onRareDrop();
        if (isEnabled() && isPartOn(alerts) && rareDropAlert.getValue()) RareDropAlert.show(rare, streak);
    }

    //The egg's flying blocks are block displays around the altar
    private static boolean isByEgg(Entity block) {
        return Math.abs(block.getX() - EGG_X) <= EGG_RADIUS && Math.abs(block.getZ() - EGG_Z) <= EGG_RADIUS;
    }

    //From the eighth eye until shortly after the spawn
    private boolean eggMayExplode() {
        return countdown.isRunning() || tabReading.spawning() || eggTicks > 0;
    }

    //From the eighth eye until the dragon dies
    private boolean inFight() {
        return countdown.isRunning() || tabReading.spawning() || currentType() != null;
    }

    /**
     * Wraps the game's boss bar drawing so a dragon's bar is left out of it when Hide Vanilla Boss Bar
     * is on, and so is a stuck one. The bars are taken out of the overlay's own map only while it
     * draws and put back in the same order right after, so nothing the game or the server sends is
     * ever missed by it. A bar must never be removed from that map for good, as the server goes on
     * updating it and the game crashes on an update for a bar it does not have.
     *
     * @param vanilla the game's boss bar element
     * @return the element to draw instead
     */
    private HudElement withoutDragonBars(HudElement vanilla) {
        return (graphics, tickCounter) -> {
            Minecraft client = Minecraft.getInstance();
            boolean hideAll = isEnabled() && isPartOn(hud) && hideVanillaBar.getValue();
            if (client.gui == null || !hideAll && (!isEnabled() || hiddenBars.isEmpty())) {
                vanilla.extractRenderState(graphics, tickCounter);
                return;
            }
            Map<UUID, LerpingBossEvent> events =
                    ((BossHealthOverlayAccessor) client.gui.hud.getBossOverlay()).qtutils$getEvents();
            Map<UUID, LerpingBossEvent> all = new LinkedHashMap<>(events);
            boolean hidden = false;
            for (Iterator<Map.Entry<UUID, LerpingBossEvent>> it = events.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<UUID, LerpingBossEvent> entry = it.next();
                String name = ChatFormatting.stripFormatting(entry.getValue().getName().getString());
                if (!hiddenBars.containsKey(entry.getKey()) && !(hideAll && DragonBossBar.isDragonBar(name))) continue;
                it.remove();
                hidden = true;
            }
            try {
                vanilla.extractRenderState(graphics, tickCounter);
            } finally {
                if (hidden) {
                    events.clear();
                    events.putAll(all);
                }
            }
        };
    }

    /**
     * Looks at the dragons and the boss bars once a tick: hides a dragon boss bar that is left
     * over when no dragon is alive, and reads the dragon's health for the health bar. It does not
     * depend on a death being seen, so it also clears a bar that was already stuck on joining.
     *
     * @param client the client
     */
    private void watchDragons(Minecraft client) {
        if (client.level == null || client.player == null || !isPartOn(hud) && !isPartOn(visuals)) return;
        boolean alive = false;
        for (Entity entity : nearby) {
            if (entity instanceof EnderDragon dragon && isUp(dragon)) {
                alive = true;
                break;
            }
        }
        BossHealthOverlay overlay = client.gui.hud.getBossOverlay();
        Map<UUID, LerpingBossEvent> events = ((BossHealthOverlayAccessor) overlay).qtutils$getEvents();
        List<LerpingBossEvent> bars = new ArrayList<>();
        float fill = -1f;
        for (LerpingBossEvent event : events.values()) {
            String name = ChatFormatting.stripFormatting(event.getName().getString());
            if (!DragonBossBar.isDragonBar(name)) continue;
            bars.add(event);
            fill = event.getProgress();
        }
        hiddenBars.keySet().retainAll(events.keySet());
        if (alive) hiddenBars.clear();
        if (isPartOn(visuals) && cleanBossBar.getValue()) {
            //A hidden bar the server changes is a live one, so it is shown again
            for (LerpingBossEvent event : bars) {
                String before = hiddenBars.get(event.getId());
                if (before != null && !before.equals(barLook(event))) {
                    hiddenBars.remove(event.getId());
                    barWatch.reset();
                }
            }
            if (barWatch.tick(!bars.isEmpty(), alive)) {
                for (LerpingBossEvent event : bars) hiddenBars.putIfAbsent(event.getId(), barLook(event));
            }
        } else {
            barWatch.reset();
            hiddenBars.clear();
        }
        readHealth(client, alive, fill);
    }

    //Not once it is dead: its body stays for the death animation
    static boolean isUp(EnderDragon dragon) {
        return dragon.isAlive() && !dragon.isDeadOrDying();
    }

    //A boss bar's name and fill, to tell whether the server has changed it
    private static String barLook(LerpingBossEvent event) {
        return event.getName().getString() + "|" + Math.round(event.getProgress() * 1000f);
    }

    //Reads the health twice a second while a dragon is alive: the scoreboard first, the boss bar's fill if the scoreboard has none
    private void readHealth(Minecraft client, boolean alive, float bossBarFill) {
        if (healthLinger > 0) {
            if (--healthLinger == 0) health.reset();
            return;
        }
        if (alive) healthTicks = 10;
        else if (healthTicks > 0) healthTicks--;
        if (healthTicks <= 0) return;
        if (++healthReads % 2 != 0) return;
        BossHealth.Reading reading = BossHealth.fromLines(sidebar.lines(), tabList.texts());
        if (reading != null) health.feed(reading, "scoreboard");
        else if (bossBarFill >= 0f) health.feedFraction(bossBarFill, "boss bar");
    }

    //What the health bar shows, or nothing while no dragon is alive
    private HealthBarWidget.Display healthDisplay() {
        if (!health.isKnown() || healthTicks <= 0 && healthLinger <= 0) return null;
        DragonType shown = shownType();
        String name = shown != null ? shown.display() + " Dragon" : "Dragon";
        String value = health.valueText() + (DebugMode.isEnabled() ? " [" + health.source() + "]" : "");
        return new HealthBarWidget.Display(name, health.fraction(), value);
    }

    private void printReport() {
        Report report = pendingReport;
        if (report == null) return;
        pendingReport = null;
        if (!report.result().damaged() || !isPartOn(alerts)) return;
        if (lootQuality.getValue()) QtChat.send(DragonReport.qualityLine(report.result(), report.type(), report.eyes()));
        if (fightStats.getValue() && report.timed()) {
            QtChat.send(DragonReport.fightLine(report.result(), report.type(), report.elapsed()));
        }
    }

    //The dragon's highlight, in the dragon's own color when that is asked for and its kind is known
    private HighlightStyle dragonHighlight() {
        HighlightStyle style = highlight.style();
        DragonType type = currentType();
        if (!matchHighlight.getValue() || type == null) return style;
        return new HighlightStyle(style.mode(), type.rgb(), style.throughWalls());
    }

    //The dragon the health bar is about: the one that just died while the bar lingers, else the one alive
    private DragonType shownType() {
        return healthLinger > 0 ? lingerType : currentType();
    }

    //The lobby's dragon: from the spawn message, or from the tab list when the game was joined with it already up
    private DragonType currentType() {
        return tracker.type() != null ? tracker.type() : tabReading.type();
    }

    //Reads the tab list's dragon lines, unless a dragon just died and the list has not caught up
    private void refreshTab(Minecraft client) {
        if (client.level == null) return;
        tabReading = tabQuiet > 0 ? DragonTab.NONE : DragonTab.read(GameData.shared().tabList().texts());
    }

    //The health bar's name and fill: the dragon's own color when that is asked for and its kind is known, else 0
    private int healthBarRgb() {
        DragonType type = shownType();
        if (matchHealthBar.getValue() && type != null) return type.rgb() | 0xFF000000;
        return 0;
    }

    /**
     * Watches a warp queued by Warp Cooldown, to drop it if the dragon spawns or a Summoning Eye is
     * placed while it waits, as the two settings choose.
     *
     * @return the watch
     */
    @Override
    public QueuedWatch watchQueued() {
        refreshTab(Minecraft.getInstance());
        DragonWarpGuard.State whenQueued = warpState();
        return () -> {
            if (!isEnabled() || !isPartOn(warps)) return null;
            DragonWarpGuard.State now = warpState();
            if (cancelOnSpawn.getValue() && DragonWarpGuard.spawnCancels(whenQueued, now)) {
                return currentType() != null ? "the dragon spawned" : "the dragon is spawning";
            }
            if (cancelOnEyes.getValue() && DragonWarpGuard.eyeCancels(whenQueued, now)) {
                return DragonWarpGuard.eyePlaced(whenQueued, now) ? "a Summoning Eye was placed"
                        : DragonWarpGuard.CANCEL_EYES + " or more Summoning Eyes are placed";
            }
            return null;
        };
    }

    //The lobby's dragon: whether one is spawning or up, and how many eyes are in the altar, from chat and the tab list
    private DragonWarpGuard.State warpState() {
        int eyes = Math.max(tracker.placed(), Math.max(tabReading.eyes(), tabReading.spawning() ? 8 : 0));
        boolean active = currentType() != null || tabReading.spawning() || eyes >= 8;
        return new DragonWarpGuard.State(active, eyes);
    }

    private static long nowMillis() {
        return System.nanoTime() / NANOS_PER_MILLI;
    }

    //The countdown from the eighth eye to the spawn
    private final class SpawnCard extends HudWidget {

        private List<Component> lines = List.of();
        private Size size = new Size(0, 0);

        SpawnCard() {
            super(SPAWN_ID, "Dragon Spawn", 0.02, 0.54);
        }

        @Override
        public boolean isShown() {
            return isSwitchedOn() && countdown.isRunning();
        }

        @Override
        public boolean isSwitchedOn() {
            return isPartOn(hud) && showSpawn.getValue();
        }

        @Override
        public Size measure(Font font) {
            String value = countdown.isRunning() ? countdown.format() : TickCountdown.format(DragonTracker.SPAWN_TICKS);
            lines = List.of(HudText.keyValue(id(), "Dragon Spawn", Component.literal(value)));
            size = measureCard(font, lines);
            return size;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font) {
            drawCard(graphics, font, lines, size);
        }
    }

    private final class EggCard extends HudWidget {

        private List<Component> lines = List.of();
        private Size size = new Size(0, 0);

        EggCard() {
            super(EGG_ID, "Dragon Egg", 0.02, 0.60);
        }

        @Override
        public boolean isShown() {
            return isSwitchedOn() && (eggCountdown.isRunning() || eggCountdown.isFinished());
        }

        @Override
        public boolean isSwitchedOn() {
            return isPartOn(hud) && showEgg.getValue();
        }

        @Override
        public Size measure(Font font) {
            String value = eggCountdown.isRunning() ? eggCountdown.format()
                    : eggCountdown.isFinished() ? "any second" : TickCountdown.format(DragonTracker.EGG_TICKS);
            lines = List.of(HudText.keyValue(id(), "Dragon Egg", Component.literal(value)));
            size = measureCard(font, lines);
            return size;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font) {
            drawCard(graphics, font, lines, size);
        }
    }
}
