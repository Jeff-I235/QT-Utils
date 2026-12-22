package com.qtutils.client.features.end.dragon;

import com.mojang.brigadier.CommandDispatcher;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.HeadingSetting;
import com.qtutils.client.features.end.boss.BossLeaderboardReader;
import com.qtutils.client.features.end.boss.LootLabels;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.hud.HudText;
import com.qtutils.client.hud.HudWidget;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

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
 * Keeps the dragon totals over every session. Every drop is counted, but the Dragon Tracker
 * element only shows the kills and the two Ender Dragon pets, the drops that matter; /qt
 * dragonstats lists everything: kills of each dragon, the pets, the rare drops, each dragon's
 * fragments and armor, the pearls and the Dragon Essence. A kill is read from the leaderboard and
 * counts only if the player did damage; the drops are read from the loot labels near the player,
 * each kind once per kill. It only reads what the client already has.
 */
public final class DragonTrackerFeature extends Feature {

    private static final String FILE_NAME = "qtutils-dragon-tracker.properties";
    private static final String WIDGET_ID = "dragon_tracker";
    private static final int LOOT_WINDOW_TICKS = 300;
    private static final double LOOT_RADIUS = 30.0;
    private static final int SAVE_DELAY_TICKS = 100;
    private static final int DROP_RATE_COLOR = 0x555555;
    private static final String AREA_PREFIX = "Area:";
    private static final String AREA_THE_END = "The End";

    private final DragonTally tally = new DragonTally();
    private final BossLeaderboardReader deathReader = BossLeaderboardReader.forDragons();
    //Kinds of item already counted for this kill
    private final Set<String> counted = new HashSet<>();
    private final BooleanSetting endOnly;
    private final BooleanSetting showKills;
    private final BooleanSetting showDropRate;
    private final BooleanSetting showEpic;
    private final BooleanSetting showLegendary;

    private BossLeaderboardReader.Result pendingKill;
    private int windowTicks;
    private boolean inTheEnd;
    private boolean dirty;
    private int dirtyTicks;

    /**
     * Creates the feature and its element, and loads the saved totals.
     */
    public DragonTrackerFeature() {
        super("Dragon Tracker",
                "Tracks your dragon kills and drops.",
                Category.END, false);
        this.endOnly = registerSetting(new BooleanSetting("Only in The End",
                "Show the element only while you are in The End.", false));
        registerSetting(new HeadingSetting("Stats"));
        this.showKills = registerSetting(new BooleanSetting("Dragon Kills", "", false));
        registerSetting(new HeadingSetting("Loot"));
        this.showDropRate = registerSetting(new BooleanSetting("Show Droprate",
                "Show the share of your kills each pet came from.", false));
        this.showEpic = registerSetting(new BooleanSetting(DragonDrops.EPIC_PET.display(), "", false));
        this.showLegendary = registerSetting(new BooleanSetting(DragonDrops.LEGENDARY_PET.display(), "", false));
        registerHudWidget(new TrackerCard());
        load();
    }

    /**
     * Lists the tracker under Dragon.
     *
     * @return the subgroup
     */
    @Override
    public String getSubgroup() {
        return "Dragon";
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
    }

    /**
     * Reads the leaderboard after a dragon dies.
     *
     * @param message the incoming message
     * @return the same message
     */
    @Override
    public Component onModifyGameMessage(Component message) {
        for (String line : message.getString().split("\n")) {
            BossLeaderboardReader.Result result = deathReader.accept(line);
            if (result != null) pendingKill = result;
        }
        return message;
    }

    /**
     * Counts a kill the tick after its leaderboard, reads the loot labels for a while after it,
     * and writes the totals a little after they change.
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
        if (windowTicks <= 0) return;
        windowTicks--;
        if (client.level == null || client.player == null) {
            windowTicks = 0;
            return;
        }
        LootLabels.forEachNew(client.level, client.player.getX(), client.player.getY(), client.player.getZ(),
                LOOT_RADIUS, LOOT_WINDOW_TICKS - windowTicks, (entity, label) -> {
                    DragonDrops.Drop drop = DragonDrops.parse(label);
                    if (drop == null || !counted.add(drop.item().key())) return;
                    tally.add(drop.item(), drop.count());
                    markDirty();
                });
    }

    //A dragon the player did not hit counts for nothing, and gives no loot
    private void countKill(BossLeaderboardReader.Result result) {
        if (!result.damaged() || result.damage() <= 0) return;
        tally.recordKill(DragonType.fromName(result.boss()), result.essence());
        counted.clear();
        windowTicks = LOOT_WINDOW_TICKS;
        markDirty();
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
     * Gives the page its reset button.
     *
     * @return the button
     */
    @Override
    public Map<String, Runnable> getPageActions() {
        Map<String, Runnable> actions = new LinkedHashMap<>();
        actions.put("Reset Dragon Stats", () -> {
            tally.reset();
            save();
        });
        return actions;
    }

    /**
     * Adds {@code /qt dragonstats} to the main command.
     *
     * @param dispatcher the client command dispatcher
     */
    @Override
    public void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        for (String root : new String[]{"qt", "qtutils"}) {
            dispatcher.register(ClientCommands.literal(root).then(ClientCommands.literal("dragonstats").executes(context -> {
                printStats();
                return 1;
            })));
        }
    }

    /**
     * Lists the command for {@code /qt help}.
     *
     * @return the command and what it does
     */
    @Override
    public Map<String, String> getCommandHelp() {
        return Map.of("/qt dragonstats", "List your dragon kills and every drop tracked");
    }

    //The full list in chat: kills, pets, rare drops, each dragon's fragments and armor, then the rest
    private void printStats() {
        QtChat.send(QtChat.line("Dragon Stats: ").append(count(tally.kills())).append(Component.literal(" kills")));
        List<Component> kills = new ArrayList<>();
        for (DragonType type : DragonType.values()) {
            kills.add(Component.literal(type.display() + " ").withColor(type.rgb()).append(count(tally.kills(type))));
        }
        QtChat.send(row("Kills", kills));
        List<Component> pets = new ArrayList<>();
        List<Component> rares = new ArrayList<>();
        List<Component> other = new ArrayList<>();
        for (DragonDrops.Item item : DragonDrops.items()) {
            if (item.group() == DragonDrops.Group.PET) {
                pets.add(entry(item.display(), tally.count(item))
                        .append(Component.literal(String.format(Locale.ROOT, " (%.2f%%)", tally.dropRate(item)))
                                .withStyle(ChatFormatting.DARK_GRAY)));
            } else if (item.group() == DragonDrops.Group.RARE) {
                rares.add(entry(item.display(), tally.count(item)));
            } else if (item.group() == DragonDrops.Group.OTHER) {
                other.add(entry(item.display(), tally.count(item)));
            }
        }
        QtChat.send(row("Pets", pets));
        QtChat.send(row("Rare", rares));
        for (DragonType type : DragonType.values()) {
            List<Component> pieces = new ArrayList<>();
            for (DragonDrops.Item item : DragonDrops.items()) {
                if (item.type() != type) continue;
                pieces.add(entry(item.display().substring(type.display().length() + " Dragon ".length()), tally.count(item)));
            }
            QtChat.send(row(type.display(), pieces));
        }
        other.add(entry("Dragon Essence", tally.essence()));
        QtChat.send(row("Other", other));
    }

    //A gray row label, then the entries apart by commas
    private static Component row(String label, List<Component> entries) {
        MutableComponent line = Component.literal("  " + label + ": ").withStyle(ChatFormatting.GRAY);
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) line.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY));
            line.append(entries.get(i));
        }
        return line;
    }

    //An item's name in white and its count in the primary color
    private static MutableComponent entry(String name, long value) {
        return Component.literal(name + " ").withStyle(ChatFormatting.WHITE).append(count(value));
    }

    private static MutableComponent count(long value) {
        return Component.literal(String.format(Locale.ROOT, "%,d", value)).withColor(GuiTheme.current().accent() & 0xFFFFFF);
    }

    //A pet line on the element: the name in its rarity's color, the count, and the drop rate if asked for
    private Component petLine(DragonDrops.Item item, DragonLoot.Pet pet) {
        MutableComponent line = Component.empty();
        line.append(Component.literal(item.display()).withColor(pet.rgb()));
        line.append(Component.literal(": "));
        line.append(Component.literal(String.format(Locale.ROOT, "%,d", tally.count(item))));
        if (showDropRate.getValue()) {
            line.append(Component.literal(String.format(Locale.ROOT, " (%.2f%%)", tally.dropRate(item))).withColor(DROP_RATE_COLOR));
        }
        return line;
    }

    //The element: a title, the kills, then the pets
    private final class TrackerCard extends HudWidget {

        private List<Component> lines = List.of();
        private Size size = new Size(0, 0);

        TrackerCard() {
            super(WIDGET_ID, "Dragon Tracker", 0.85, 0.55);
        }

        @Override
        public boolean isShown() {
            if (endOnly.getValue() && !inTheEnd) return false;
            return showKills.getValue() || showEpic.getValue() || showLegendary.getValue();
        }

        @Override
        public Size measure(Font font) {
            List<Component> built = new ArrayList<>();
            built.add(primaryText("Dragon Tracker", true));
            if (showKills.getValue()) {
                built.add(HudText.keyValue(id(), "Dragon Kills", Component.literal(String.format(Locale.ROOT, "%,d", tally.kills()))));
            }
            boolean pets = showEpic.getValue() || showLegendary.getValue();
            if (pets && showKills.getValue()) built.add(Component.empty());
            if (showEpic.getValue()) built.add(petLine(DragonDrops.EPIC_PET, DragonLoot.Pet.EPIC));
            if (showLegendary.getValue()) built.add(petLine(DragonDrops.LEGENDARY_PET, DragonLoot.Pet.LEGENDARY));
            lines = built;
            size = measureCard(font, lines);
            return size;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font) {
            drawCard(graphics, font, lines, size);
        }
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
            tally.load(properties);
        } catch (IOException | RuntimeException exception) {
            //A damaged file starts the totals over
        }
    }

    private void save() {
        dirty = false;
        dirtyTicks = 0;
        Properties properties = new Properties();
        tally.save(properties);
        try {
            StringWriter text = new StringWriter();
            properties.store(text, "QTUtils Dragon Tracker");
            Files.writeString(file(), text.toString(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            //The totals are tried again with the next change
            dirty = true;
        }
    }
}
