package com.qtutils.client.features.end.golem;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.HeadingSetting;
import com.qtutils.client.features.end.boss.BossLeaderboardReader;
import com.qtutils.client.features.end.boss.BossText;
import com.qtutils.client.features.end.boss.FightClock;
import com.qtutils.client.features.end.boss.LabelRules;
import com.qtutils.client.features.end.boss.LootLabels;
import com.qtutils.client.hud.HudText;
import com.qtutils.client.hud.HudWidget;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Keeps the totals of the End Stone Protector over all sessions and shows them in the Golem
 * Tracker element: kills, damage per second, fight and spawn times, and every drop found, each line
 * switched on or off in the settings. A kill is read from the leaderboard Hypixel prints when the
 * golem dies, and counts only if the player did damage. The fight time and the spawn wait come from
 * Golem Tools, so they are only kept while that feature is on. The drops are read from the loot
 * labels that float where the golem died, each kind once per kill, and the shard from its chat
 * message, since it goes straight to the Hunting Box. The Crystal Fragments from end crystals you
 * break in a dragon fight are read the same way from their labels and added to the same total. It
 * only reads what the client already has.
 */
public final class GolemTrackerFeature extends Feature {

    private static final String FILE_NAME = "qtutils-golem-tracker.properties";
    private static final String WIDGET_ID = "golem_tracker";
    //How long after a kill the loot labels are looked for (20 ticks = 1 second)
    private static final int LOOT_WINDOW_TICKS = 300;
    //How far from where the golem died a label counts as its loot, in blocks
    private static final double LOOT_RADIUS = 24.0;
    //How long after breaking an end crystal its label is looked for, and how far from the player in blocks;
    //crystals can be shot from across the nest
    private static final int CRYSTAL_WINDOW_TICKS = 100;
    private static final double CRYSTAL_RADIUS = 40.0;
    //The chat line when you break an end crystal in a dragon fight
    private static final String CRYSTAL_DESTROYED = "\u262C You destroyed an Ender Crystal!";
    //Wait this long after a change before writing the file
    private static final int SAVE_DELAY_TICKS = 100;
    //How old (ms) a fight or a spawn wait Golem Tools reported may be and still be taken
    private static final long HANDOFF_MAX_AGE_MS = 5_000L;
    //The color of the drop rate after a loot count: Minecraft's dark gray
    private static final int DROP_RATE_COLOR = 0x555555;
    private static final String AREA_PREFIX = "Area:";
    private static final String AREA_THE_END = "The End";

    /**
     * One stat line of the element.
     *
     * @param shown its switch in the settings
     * @param label the name shown before the value
     * @param value reads the value
     */
    private record StatLine(BooleanSetting shown, String label, Supplier<String> value) {}

    private final GolemStats stats = new GolemStats();
    private final GolemLootTally loot = new GolemLootTally();
    private final GolemLootWindow lootWindow = new GolemLootWindow();
    //Labels already shown in debug mode for this kill, by entity id
    private final Set<Integer> reported = new HashSet<>();
    private final BossLeaderboardReader deathReader = new BossLeaderboardReader();
    private final List<StatLine> statLines = new ArrayList<>();
    private final Map<GolemLootItem, BooleanSetting> lootShown = new EnumMap<>(GolemLootItem.class);
    private final BooleanSetting showDropRate;
    private final BooleanSetting countCrystals;
    private final BooleanSetting endOnly;
    //The loot of the end crystals broken in a dragon fight, kept apart from a golem kill's
    private final GolemLootWindow crystalWindow = new GolemLootWindow();
    //Labels already added to a total, so a label both windows can see is counted once
    private final Set<Integer> countedLabels = new HashSet<>();
    private int crystalTicks;
    //Whether the tab list's Area line said The End at the last tick
    private boolean inTheEnd;

    //A leaderboard read this tick, counted on the next tick once Golem Tools has reported the fight
    private BossLeaderboardReader.Result pendingKill;
    private int windowTicks;
    private double lootX;
    private double lootY;
    private double lootZ;
    private boolean hasPlace;
    private int dirtyTicks;
    private boolean dirty;

    /**
     * Creates the feature, its line switches and its element, and loads the saved totals.
     */
    public GolemTrackerFeature() {
        super("Golem Tracker",
                "Tracks your golem kills, DPS, times and loot.",
                Category.END, false);
        this.endOnly = registerSetting(new BooleanSetting("Only in The End",
                "Show the element only while you are in The End.", false));
        registerSetting(new HeadingSetting("Stats"));
        stat("Golem Kills", () -> number(stats.kills()));
        stat("Average DPS", () -> dps(stats.averageDps()));
        stat("Average Golem Time", () -> time(stats.averageMillis()));
        stat("Average Spawn Time", () -> stats.hasSpawns() ? FightClock.formatMinutes(stats.averageSpawnMillis()) : "-");
        stat("Highest DPS", () -> dps(stats.highestDps()));
        stat("Highest Damage", () -> number(stats.highestDamage()));
        registerSetting(new HeadingSetting("Loot"));
        this.showDropRate = registerSetting(new BooleanSetting("Show Droprate",
                "Show the share of your kills each rare drop came from.", false));
        this.countCrystals = registerSetting(new BooleanSetting("Count Dragon Crystals",
                "Count Crystal Fragments from end crystals in dragon fights.",
                false));
        for (GolemLootItem item : GolemLootItem.values()) {
            lootShown.put(item, registerSetting(new BooleanSetting(item.display(), "", false)));
        }
        registerHudWidget(new TrackerCard());
        load();
    }

    //Adds a stat line and its switch
    private void stat(String label, Supplier<String> value) {
        BooleanSetting shown = registerSetting(new BooleanSetting(label, "", false));
        statLines.add(new StatLine(shown, label, value));
    }

    /**
     * Lists the tracker under Golem as its Stats Tracker. The config keeps the name Golem Tracker.
     *
     * @return the subgroup
     */
    @Override
    public String getSubgroup() {
        return GolemFeature.GOLEM_SUBGROUP;
    }

    /**
     * Returns the name the settings window lists the tracker under.
     *
     * @return the page title
     */
    @Override
    public String getPageTitle() {
        return "Stats Tracker";
    }

    /**
     * Keeps counting kills and drops while the tracker is switched off, so the totals are complete
     * when it is turned on.
     *
     * @return {@code true}
     */
    @Override
    public boolean tracksWhileDisabled() {
        return true;
    }

    /**
     * Forgets a leaderboard half read when the feature is turned off.
     */
    @Override
    protected void onDisable() {
        deathReader.reset();
        pendingKill = null;
        windowTicks = 0;
        crystalTicks = 0;
        countedLabels.clear();
    }

    //Counts the kill and starts looking for its loot
    private void countKill(BossLeaderboardReader.Result result) {
        //A golem the player did not hit counts for nothing, and gives no loot
        if (!result.damaged() || result.damage() <= 0) return;
        GolemEvents.Fight fight = GolemEvents.takeRecent(System.currentTimeMillis(), HANDOFF_MAX_AGE_MS);
        boolean timed = fight != null && fight.timed();
        stats.record(result.damage(), timed ? fight.elapsedMillis() : 0, timed);
        markDirty();
        windowTicks = LOOT_WINDOW_TICKS;
        if (crystalTicks <= 0) countedLabels.clear();
        lootWindow.start();
        reported.clear();
        hasPlace = fight != null && fight.hasPlace();
        if (hasPlace) {
            lootX = fight.x();
            lootY = fight.y();
            lootZ = fight.z();
        }
    }

    /**
     * Reads the leaderboard and looks for the shard message.
     *
     * @param message the incoming message
     * @return the same message
     */
    @Override
    public Component onModifyGameMessage(Component message) {
        for (String line : message.getString().split("\n")) {
            BossLeaderboardReader.Result result = deathReader.accept(line);
            if (result != null) pendingKill = result;
            if (countCrystals.getValue() && CRYSTAL_DESTROYED.equals(line.trim())) startCrystalWindow();
            int shards = GolemLootParser.shardsIn(line);
            if (shards > 0) {
                loot.add(GolemLootItem.PROTECTOR_SHARD, shards);
                markDirty();
            }
        }
        return message;
    }

    /**
     * Counts a kill the tick after its leaderboard, takes the spawn waits Golem Tools reported,
     * reads the loot labels for a while after a kill, and writes the totals a little after they change.
     *
     * @param client the client
     */
    @Override
    public void onClientTick(Minecraft client) {
        if (dirty && ++dirtyTicks >= SAVE_DELAY_TICKS) save();
        inTheEnd = readInTheEnd(client);
        BossLeaderboardReader.Result kill = pendingKill;
        if (kill != null) {
            pendingKill = null;
            countKill(kill);
        }
        for (long wait : GolemEvents.takeSpawnWaits(System.currentTimeMillis(), HANDOFF_MAX_AGE_MS)) {
            stats.recordSpawn(wait);
            markDirty();
        }
        if (crystalTicks > 0) scanCrystalLabels(client);
        if (windowTicks <= 0) return;
        windowTicks--;
        if (client.level == null || client.player == null) {
            windowTicks = 0;
            return;
        }
        if (!hasPlace) {
            lootX = client.player.getX();
            lootY = client.player.getY();
            lootZ = client.player.getZ();
        }
        scanLabels(client.level);
    }

    //Starts looking for the Crystal Fragments of an end crystal the player just broke
    private void startCrystalWindow() {
        if (windowTicks <= 0 && crystalTicks <= 0) countedLabels.clear();
        crystalTicks = CRYSTAL_WINDOW_TICKS;
        crystalWindow.start();
    }

    //Reads the labels around the player for a few seconds after breaking a crystal; only Crystal Fragments count
    private void scanCrystalLabels(Minecraft client) {
        crystalTicks--;
        if (client.level == null || client.player == null) {
            crystalTicks = 0;
            return;
        }
        int ticksSinceBreak = CRYSTAL_WINDOW_TICKS - crystalTicks;
        LootLabels.forEachNew(client.level, client.player.getX(), client.player.getY(), client.player.getZ(),
                CRYSTAL_RADIUS, ticksSinceBreak, (entity, label) -> {
                    if (countedLabels.contains(entity.getId())) return;
                    GolemLootParser.Drop drop = GolemLootParser.parse(label);
                    String outcome;
                    if (drop == null) {
                        outcome = "not read";
                    } else if (drop.item() != GolemLootItem.CRYSTAL_FRAGMENT) {
                        outcome = "not a Crystal Fragment, left out";
                    } else if (crystalWindow.accept(label) == null) {
                        outcome = "already counted";
                    } else {
                        loot.add(drop.item(), drop.count());
                        countedLabels.add(entity.getId());
                        markDirty();
                        outcome = "counted " + drop.count();
                    }
                    reportLabel(entity, entity.getCustomName().getString(), Math.sqrt(entity.distanceToSqr(client.player)),
                            "end crystal, " + outcome);
                });
    }

    //Tells whether the tab list's Area line says The End
    private static boolean readInTheEnd(Minecraft client) {
        ClientPacketListener connection = client.getConnection();
        if (connection == null) return false;
        for (PlayerInfo entry : connection.getListedOnlinePlayers()) {
            Component name = entry.getTabListDisplayName();
            if (name == null) continue;
            String text = name.getString().trim();
            if (text.startsWith(AREA_PREFIX)) return text.substring(AREA_PREFIX.length()).trim().equals(AREA_THE_END);
        }
        return false;
    }

    //Reads every named entity near the loot that appeared around the kill; each kind of drop counts once per kill
    private void scanLabels(ClientLevel level) {
        int ticksSinceKill = LOOT_WINDOW_TICKS - windowTicks;
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof Player) continue;
            Component name = entity.getCustomName();
            if (name == null) continue;
            double distanceSqr = entity.distanceToSqr(lootX, lootY, lootZ);
            if (distanceSqr > LOOT_RADIUS * LOOT_RADIUS) continue;
            String label = LootLabels.legacy(name);
            String outcome;
            if (!LabelRules.isNew(entity.tickCount, ticksSinceKill)) {
                outcome = "there before the kill, left out";
            } else if (countedLabels.contains(entity.getId())) {
                outcome = "already counted for an end crystal";
            } else {
                GolemLootParser.Drop drop = lootWindow.accept(label);
                if (drop != null) {
                    loot.add(drop.item(), drop.count());
                    countedLabels.add(entity.getId());
                    markDirty();
                    outcome = "counted " + drop.count();
                } else {
                    outcome = GolemLootParser.parse(label) == null ? "not read" : "already counted";
                }
            }
            reportLabel(entity, name.getString(), Math.sqrt(distanceSqr), outcome);
        }
    }

    //In debug mode, shows each label near the loot once per kill, with its age and what was done with it
    private void reportLabel(Entity entity, String text, double distance, String outcome) {
        if (!DebugMode.isEnabled() || text == null || text.isBlank()) return;
        //Health tags and other mobs' names are not loot
        if (text.contains("\u2764") || text.contains("[Lv") || LabelRules.isDamageNumber(text)
                || !reported.add(entity.getId())) return;
        QtChat.detail(String.format(Locale.ROOT, "Golem loot label: %s (%d ticks old, %.1f blocks): %s",
                text, entity.tickCount, distance, outcome));
    }

    private void markDirty() {
        dirty = true;
        dirtyTicks = 0;
    }

    /**
     * Writes the totals when the game closes.
     */
    @Override
    public void onShutdown() {
        if (dirty) save();
    }

    //A loot line: the name in its in-game color, the count, and the drop rate if asked for
    private Component lootLine(GolemLootItem item, TrackerCard card) {
        MutableComponent line = Component.empty();
        if (item.rarity() == GolemLootItem.Rarity.CHROMA) {
            line.append(HudText.chroma(item.display(), false));
        } else {
            line.append(Component.literal(item.display()).withColor(item.rarity().rgb()));
        }
        line.append(Component.literal(": "));
        line.append(card.value(number(loot.count(item))));
        if (showDropRate.getValue() && item.showsDropRate()) {
            String rate = String.format(Locale.ROOT, " (%.1f%%)", loot.dropRate(item, stats.kills()));
            line.append(Component.literal(rate).withColor(DROP_RATE_COLOR));
        }
        return line;
    }

    //The element: a title, the stat lines, a gap, then the loot lines
    private final class TrackerCard extends HudWidget {

        private List<Component> lines = List.of();
        private Size size = new Size(0, 0);

        TrackerCard() {
            super(WIDGET_ID, "Golem Tracker", 0.85, 0.25);
        }

        Component value(String text) {
            //A value takes the element's secondary color, the color of text with none of its own
            return Component.literal(text);
        }

        @Override
        public boolean isShown() {
            if (endOnly.getValue() && !inTheEnd) return false;
            for (StatLine stat : statLines) {
                if (stat.shown().getValue()) return true;
            }
            for (BooleanSetting shown : lootShown.values()) {
                if (shown.getValue()) return true;
            }
            return false;
        }

        @Override
        public Size measure(Font font) {
            List<Component> built = new ArrayList<>();
            built.add(primaryText("Golem Tracker", true));
            boolean anyStat = false;
            for (StatLine stat : statLines) {
                if (!stat.shown().getValue()) continue;
                built.add(HudText.keyValue(id(), stat.label(), value(stat.value().get())));
                anyStat = true;
            }
            boolean gapAdded = false;
            for (Map.Entry<GolemLootItem, BooleanSetting> entry : lootShown.entrySet()) {
                if (!entry.getValue().getValue()) continue;
                if (anyStat && !gapAdded) {
                    built.add(Component.empty());
                    gapAdded = true;
                }
                built.add(lootLine(entry.getKey(), this));
            }
            lines = built;
            size = measureCard(font, lines);
            return size;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font) {
            drawCard(graphics, font, lines, size);
        }
    }

    /**
     * Gives the page its two reset buttons.
     *
     * @return the buttons
     */
    @Override
    public Map<String, Runnable> getPageActions() {
        Map<String, Runnable> actions = new LinkedHashMap<>();
        actions.put("Reset Stats", () -> {
            stats.reset();
            save();
        });
        actions.put("Reset Loot", () -> {
            loot.reset();
            save();
        });
        return actions;
    }

    /**
     * Adds {@code /qt golemstats set <figure> <value>} to the main command.
     *
     * @param dispatcher the client command dispatcher
     */
    @Override
    public void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        for (String root : new String[]{"qt", "qtutils"}) {
            LiteralArgumentBuilder<FabricClientCommandSource> set = ClientCommands.literal("set");
            set.then(ClientCommands.argument("figure", StringArgumentType.word())
                    .suggests((context, builder) -> {
                        for (String name : GolemStatFields.names()) {
                            if (name.startsWith(builder.getRemainingLowerCase())) builder.suggest(name);
                        }
                        return builder.buildFuture();
                    })
                    .then(ClientCommands.argument("value", DoubleArgumentType.doubleArg(0)).executes(this::executeSet)));
            dispatcher.register(ClientCommands.literal(root).then(ClientCommands.literal("golemstats").then(set)));
        }
    }

    /**
     * Lists the command for {@code /qt help}.
     *
     * @return the command and what it does
     */
    @Override
    public Map<String, String> getCommandHelp() {
        return Map.of("/qt golemstats set <figure> <value>",
                "Set a golem total, such as kills, highest_dps, average_time (in seconds) or tier_boost_core");
    }

    private int executeSet(CommandContext<FabricClientCommandSource> context) {
        String name = StringArgumentType.getString(context, "figure");
        double value = DoubleArgumentType.getDouble(context, "value");
        String problem = GolemStatFields.set(stats, loot, name, value);
        if (problem != null) {
            QtChat.info(problem + " Figures: " + String.join(", ", GolemStatFields.names()));
            return 0;
        }
        save();
        QtChat.info("Set " + name + " to " + plain(value) + ".");
        return 1;
    }

    //A typed value as it was typed: no decimals for a whole number, up to two otherwise
    private static String plain(double value) {
        if (value == Math.rint(value)) return number(Math.round(value));
        return String.format(Locale.ROOT, "%,.2f", value).replaceAll("0+$", "");
    }

    private static String number(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    private static String dps(double value) {
        return value <= 0 ? "-" : BossText.dps(value);
    }

    private static String time(long millis) {
        return millis <= 0 ? "-" : FightClock.format(millis);
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    private void load() {
        Path file = file();
        if (!Files.isRegularFile(file)) return;
        try {
            Properties properties = new Properties();
            properties.load(new StringReader(Files.readString(file, StandardCharsets.UTF_8)));
            stats.load(properties);
            loot.load(properties);
        } catch (IOException | RuntimeException exception) {
            //A damaged file starts the totals over
        }
    }

    private void save() {
        dirty = false;
        dirtyTicks = 0;
        Properties properties = new Properties();
        stats.save(properties);
        loot.save(properties);
        try {
            StringWriter text = new StringWriter();
            properties.store(text, "QTUtils Golem Tracker");
            Files.writeString(file(), text.toString(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            //The totals are tried again with the next change
            dirty = true;
        }
    }
}
