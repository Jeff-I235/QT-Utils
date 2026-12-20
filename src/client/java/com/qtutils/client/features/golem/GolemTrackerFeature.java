package com.qtutils.client.features.golem;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * Keeps the totals of the End Stone Protector over all sessions: how many kills, the average and
 * best damage per second, the fight times, and every drop found. The drops are read from the
 * armor stands that float where the golem died, and the shard from the chat message, since it goes
 * straight to the Hunting Box. It only reads what the client already has.
 */
public final class GolemTrackerFeature extends Feature {

    private static final String FILE_NAME = "qtutils-golem-tracker.properties";
    //How long after a kill the loot stands are looked for (20 ticks = 1 second)
    private static final int LOOT_WINDOW_TICKS = 300;
    //How far from where the golem died a stand counts as its loot, in blocks
    private static final double LOOT_RADIUS = 24.0;
    //Wait this long after a change before writing the file
    private static final int SAVE_DELAY_TICKS = 100;

    private final GolemStats stats = new GolemStats();
    private final GolemLootTally loot = new GolemLootTally();
    private final Set<Integer> seenStands = new HashSet<>();
    private final Set<String> reported = new HashSet<>();

    private int windowTicks;
    private double lootX;
    private double lootY;
    private double lootZ;
    private boolean hasPlace;
    private int dirtyTicks;
    private boolean dirty;

    /**
     * Creates the feature and loads the saved totals.
     */
    public GolemTrackerFeature() {
        super("Golem Tracker",
                "Keeps your golem kills, damage per second, fight times and loot over every session.",
                Category.GOLEM, true);
        load();
        GolemEvents.onKill(this::onKill);
    }

    //Counts the kill and starts looking for its loot
    private void onKill(GolemEvents.Kill kill) {
        //A golem the player did not hit counts for nothing, and gives no loot
        if (!isEnabled() || kill.damage() <= 0) return;
        stats.record(kill.damage(), kill.elapsedMillis(), kill.timed());
        markDirty();
        windowTicks = LOOT_WINDOW_TICKS;
        seenStands.clear();
        reported.clear();
        hasPlace = kill.hasPlace();
        if (hasPlace) {
            lootX = kill.x();
            lootY = kill.y();
            lootZ = kill.z();
        }
    }

    /**
     * Looks for the shard message.
     *
     * @param message the incoming message
     * @return the same message
     */
    @Override
    public Component onModifyGameMessage(Component message) {
        for (String line : message.getString().split("\n")) {
            int shards = GolemLootParser.shardsIn(line);
            if (shards > 0) {
                loot.add(GolemLootItem.PROTECTOR_SHARD, shards);
                markDirty();
            }
        }
        return message;
    }

    /**
     * Reads the loot stands for a while after a kill, and writes the totals a little after they change.
     *
     * @param client the client
     */
    @Override
    public void onClientTick(Minecraft client) {
        if (dirty && ++dirtyTicks >= SAVE_DELAY_TICKS) save();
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
        scanStands(client.level);
    }

    //Counts each armor stand that shows a golem drop, once
    private void scanStands(ClientLevel level) {
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof ArmorStand stand) || seenStands.contains(stand.getId())) continue;
            if (stand.distanceToSqr(lootX, lootY, lootZ) > LOOT_RADIUS * LOOT_RADIUS) continue;
            GolemLootParser.Drop drop = read(stand);
            if (drop == null) continue;
            seenStands.add(stand.getId());
            loot.add(drop.item(), drop.count());
            markDirty();
        }
    }

    //Tries the stand's name, then the items it holds
    private GolemLootParser.Drop read(ArmorStand stand) {
        Component name = stand.getCustomName();
        GolemLootParser.Drop drop = name == null ? null : GolemLootParser.parse(name.getString(), 1);
        if (drop != null) return drop;
        if (name != null) reportUnknown(name.getString());
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.MAINHAND}) {
            ItemStack stack = stand.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            String text = stack.getHoverName().getString();
            drop = GolemLootParser.parse(text, stack.getCount());
            if (drop != null) return drop;
            reportUnknown(text);
        }
        return null;
    }

    //In debug mode, shows a stand text that was not read, so a new drop name can be added
    private void reportUnknown(String text) {
        if (!DebugMode.isEnabled() || text == null || text.isBlank() || !reported.add(text)) return;
        QtChat.detail("Golem loot stand not read: " + text);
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

    /**
     * Lists the totals and the loot for the feature's page.
     *
     * @return the lines
     */
    @Override
    public List<StatLine> getStatLines() {
        List<StatLine> lines = new ArrayList<>();
        lines.add(StatLine.heading("Stats"));
        lines.add(new StatLine("Golem Kills", () -> number(stats.kills())));
        lines.add(new StatLine("Average DPS", () -> dps(stats.averageDps())));
        lines.add(new StatLine("Average Golem Time", () -> time(stats.averageMillis())));
        lines.add(new StatLine("Highest DPS", () -> dps(stats.highestDps())));
        lines.add(new StatLine("Highest Damage", () -> number(stats.highestDamage())));
        lines.add(StatLine.heading("Loot"));
        for (GolemLootItem item : GolemLootItem.values()) {
            //The drops that left the loot pool only show once the player has some
            if (item.alwaysShown()) {
                lines.add(new StatLine(item.display(), () -> number(loot.count(item))));
            } else if (loot.count(item) > 0) {
                lines.add(new StatLine(item.display(), () -> number(loot.count(item))));
            }
        }
        return lines;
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
        QtChat.info("Set " + name + " to " + number(Math.round(value)) + ".");
        return 1;
    }

    private static String number(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    private static String dps(double value) {
        return value <= 0 ? "-" : String.format(Locale.ROOT, "%,.0f", value);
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
