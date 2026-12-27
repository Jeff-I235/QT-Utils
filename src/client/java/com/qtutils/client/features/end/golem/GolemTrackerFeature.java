package com.qtutils.client.features.end.golem;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.qtutils.client.features.end.boss.BossEvents;
import com.qtutils.client.features.end.boss.BossEvents.Boss;
import com.qtutils.client.features.end.boss.LootScan;
import com.qtutils.client.features.end.boss.LootWindow;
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
import com.qtutils.client.hud.HudText;
import com.qtutils.client.hud.HudWidget;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;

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
 * message, since it goes straight to the Hunting Box. Each end crystal
 * you break in a dragon fight adds the one Crystal Fragment it gives, counted from its chat message.
 * It only reads what the client already has.
 */
public final class GolemTrackerFeature extends Feature {

    private static final String FILE_NAME = "qtutils-golem-tracker.properties";
    private static final String WIDGET_ID = "golem_tracker";
    //The chat line when you break an end crystal in a dragon fight
    private static final String CRYSTAL_DESTROYED = "\u262C You destroyed an Ender Crystal!";
    //Wait this long after a change before writing the file
    private static final int SAVE_DELAY_TICKS = 100;
    //The color of the drop rate after a loot count: Minecraft's dark gray
    private static final int DROP_RATE_COLOR = 0x555555;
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
    //Labels already shown in debug mode for this kill, by entity id
    private final Set<Integer> reported = new HashSet<>();
    private final List<StatLine> statLines = new ArrayList<>();
    private final Map<GolemLootItem, BooleanSetting> lootShown = new EnumMap<>(GolemLootItem.class);
    private final BooleanSetting showDropRate;
    private final BooleanSetting countCrystals;
    private final BooleanSetting endOnly;
    //Whether the tab list's Area line said The End at the last tick
    private boolean inTheEnd;
    //Whether the last golem the player hit counted as a kill, so its loot counts too
    private boolean killCounted;
    private int dirtyTicks;
    private boolean dirty;

    /**
     * Creates the feature, its line switches and its element, and loads the saved totals.
     *
     * @param bosses tells it when a golem spawns and dies
     * @param drops  the golem's drops
     */
    public GolemTrackerFeature(BossEvents bosses, LootScan<GolemLootParser.Drop> drops) {
        super("Golem Tracker",
                "Shows your golem kills, fight stats and drops.",
                Category.END, false);
        observeTabList(tab -> inTheEnd = AREA_THE_END.equals(tab.area()));
        this.endOnly = registerSetting(new BooleanSetting("Only in The End",
                "", false));
        registerSetting(new HeadingSetting("Stats"));
        stat("Golem Kills", () -> number(stats.kills()));
        stat("Average DPS", () -> dps(stats.averageDps()));
        stat("Average Golem Time", () -> time(stats.averageMillis()));
        stat("Average Spawn Time", () -> stats.hasSpawns() ? FightClock.formatMinutes(stats.averageSpawnMillis()) : "-");
        stat("Highest DPS", () -> dps(stats.highestDps()));
        stat("Highest Damage", () -> number(stats.highestDamage()));
        registerSetting(new HeadingSetting("Loot"));
        this.showDropRate = registerSetting(new BooleanSetting("Show Droprate",
                "", false));
        this.countCrystals = registerSetting(new BooleanSetting("Count Dragon Crystals",
                "Adds the Crystal Fragments you get from end crystals you break.",
                false));
        for (GolemLootItem item : GolemLootItem.values()) {
            lootShown.put(item, registerSetting(new BooleanSetting(item.display(), "", false)));
        }
        registerHudWidget(new TrackerCard());
        load();
        observeChat((text, now, hidden) -> onChat(text));
        observeHiddenChat((text, now, hidden) -> onChat(text));
        bosses.onDeath(Boss.GOLEM, this::countKill);
        bosses.onGolemSpawnWait(wait -> {
            stats.recordSpawn(wait);
            markDirty();
        });
        drops.onDrop(drop -> {
            if (killCounted) countDrop(drop);
        });
        drops.onLabel(this::reportLabel);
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

    //Counts a kill. A golem the player did not hit counts for nothing, and gives no loot
    private void countKill(BossEvents.Death death) {
        BossLeaderboardReader.Result result = death.result();
        if (!result.damaged()) return;
        killCounted = result.damage() > 0;
        if (!killCounted) return;
        BossEvents.Fight fight = death.fight();
        boolean timed = fight != null && fight.timed();
        stats.record(result.damage(), timed ? fight.elapsedMillis() : 0, timed);
        reported.clear();
        markDirty();
    }

    private void countDrop(GolemLootParser.Drop drop) {
        loot.add(drop.item(), drop.count());
        markDirty();
    }

    //Looks for the shard message, and for a broken end crystal, which always gives one Crystal Fragment
    private void onChat(String text) {
        for (String line : text.split("\n")) {
            if (countCrystals.getValue() && CRYSTAL_DESTROYED.equals(line.trim())) {
                countDrop(new GolemLootParser.Drop(GolemLootItem.CRYSTAL_FRAGMENT, 1));
            }
            int shards = GolemLootParser.shardsIn(line);
            if (shards > 0) countDrop(new GolemLootParser.Drop(GolemLootItem.PROTECTOR_SHARD, shards));
        }
    }

    /**
     * Writes the totals a little after they change.
     *
     * @param client the client
     */
    @Override
    public void onClientTick(Minecraft client) {
        if (dirty && ++dirtyTicks >= SAVE_DELAY_TICKS) save();
    }

    //In debug mode, shows each label near the loot once per kill, with its age and what was done with it
    private void reportLabel(Entity entity, double distance, LootWindow.Reading<GolemLootParser.Drop> reading) {
        if (!DebugMode.isEnabled() || entity.getCustomName() == null) return;
        String text = entity.getCustomName().getString();
        //Health tags and other mobs' names are not loot
        if (text.isBlank() || text.contains("\u2764") || text.contains("[Lv") || LabelRules.isDamageNumber(text)
                || !reported.add(entity.getId())) return;
        String outcome = switch (reading.verdict()) {
            case COUNTED -> "counted " + reading.drop().count();
            case REPEAT, CLAIMED -> "already counted";
            case UNKNOWN -> "not read";
            case OLD -> "there before, left out";
        };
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
            return isSwitchedOn();
        }

        @Override
        public boolean isSwitchedOn() {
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
