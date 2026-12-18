package com.qtutils.client.features.skyblock;

import com.qtutils.client.QTUtilsClient;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.ConfigManager;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.features.domain.ItemSnapshot;
import com.qtutils.client.features.util.ChatDispatcher;
import com.qtutils.client.features.util.HiddenChatHook;
import com.qtutils.client.features.util.ItemReader;
import com.qtutils.client.features.util.MenuWatcher;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.joml.Matrix3x2fStack;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Passive Zealot tracker. Reads client state and draws the HUD only.
 */
public class ZealotTrackerFeature extends Feature {

    /**
     * A value the tracker cannot read passively, with the menu command that shows it.
     *
     * @param id      the prompt id, saved when the player asks not to be asked again
     * @param message what is missing and why it matters
     * @param label   the button text
     * @param command the command that opens the menu
     * @param hover   the button's hover text
     */
    private record MissingValue(String id, String message, String label, String command, String hover) {
    }

    private static final String AREA_DRAGONS_NEST = "Dragon's Nest";
    /** The action bar names this zone on entering the Hideout, before the sidebar changes. */
    private static final String ZONE_VOID_SLATE = "Void Slate";
    private static final String AREA_BRUISER_HIDEOUT = "Zealot Bruiser Hideout";
    private static final Identifier SOUND_EXP_PICKUP =
            Identifier.fromNamespaceAndPath("minecraft", "entity.experience_orb.pickup");
    private static final long CLOCK_START_NANOS = System.nanoTime();
    private static final long NEVER = -1_000_000_000_000L;
    private static final long AREA_GRACE_MS = 3_000L;
    private static final Pattern TAB_WISDOM_PATTERN =
            Pattern.compile("Combat Wisdom\\s*:?[^0-9]*([0-9][0-9,]*(?:\\.[0-9]+)?)");
    private static final long TAB_READ_INTERVAL_MS = 1_000L;
    private static final String TAB_AREA_PREFIX = "Area:";
    private static final String AREA_THE_END = "The End";
    private static final Pattern PURSE_PATTERN =
            Pattern.compile("(?:Purse|Piggy):\\s*([0-9][0-9,]*(?:\\.[0-9]+)?)");
    private static final Pattern PURSE_GAIN_PATTERN = Pattern.compile("\\(\\+([0-9][0-9,]{0,8})");
    //Time in an End area before tips about missing values start, so menus and the tab list load
    private static final long PROMPT_SETTLE_MS = 10_000L;
    //Least time between two tips, so they never arrive as a wall of text
    private static final long PROMPT_SPACING_MS = 8_000L;

    private final BooleanSetting endOnly;
    private final IntSetting eventPercent;
    private final BooleanSetting showLobbyKills;
    private final BooleanSetting showZealotsPerEye;
    private final BooleanSetting showEyesPerHour;
    private final BooleanSetting pityCorrect;
    private final IntSetting hudX;
    private final IntSetting hudY;
    private final IntSetting hudScale;

    private final ZealotKillEngine engine = new ZealotKillEngine();
    private final ZealotRecorder recorder = new ZealotRecorder();
    private final ZealotWorldRecorder worldRecorder = new ZealotWorldRecorder();
    private final CoinSources coinSources = new CoinSources();
    private final EventXpWatcher eventXp = new EventXpWatcher();
    private final CoinStore coinStore = new CoinStore();
    private final SessionStore sessionStore = new SessionStore();
    private final ChatDispatcher chat = new ChatDispatcher();
    private final MenuWatcher menus = new MenuWatcher();
    private final BestiaryCheckpoint bestiary = new BestiaryCheckpoint();
    private final PromptGuideScreen promptGuide = new PromptGuideScreen(this::guideTargets);
    private final BestiaryScreen bestiaryScreen =
            new BestiaryScreen(bestiary, () -> isEnabled() && recorder.isRecording());

    private ClientLevel lastLevel;
    private ZealotKillEngine.Area lastSeenArea = ZealotKillEngine.Area.NONE;
    private long lastSeenAreaMillis = NEVER;
    private int scavengerLevel;
    private int championLevel;
    private int xpEnchantLevel;
    private String recordedEnchants = "";
    private double recordedPurse = -1;
    private String recordedHeld = "";
    private String recordedWisdom = "";
    private String recordedMenu = "";
    private final Set<String> recordedTabLines = new HashSet<>();
    private final PityCheck pityCheck = new PityCheck();
    //Set once the Special Zealot pity widget has been seen on the tab list this session
    private boolean pitySeen;
    private int specialsAtPity;
    private int specialKillsAtPity;
    private int weaponCoins;
    private long lastArmorReadMillis = NEVER;
    private double tabWisdom = -1;
    private long lastTabReadMillis = NEVER;
    //What the tab list's "Area:" line last said: in The End, elsewhere, or not shown
    private Boolean tabSaysEnd;
    private long inAreaSinceMillis = NEVER;
    private long lastPromptMillis = NEVER;
    private final Set<String> promptedThisSession = new HashSet<>();

    /** Initializes the feature and its settings. */
    public ZealotTrackerFeature() {
        super("Zealot Tracker",
                "Counts your Zealot kills in the End and shows them on screen. Matches your Bestiary.",
                Category.SKYBLOCK, true);
        //Pet bonuses are not settings: they are read from the Pets menu and the Kill Combo messages
        this.endOnly = registerSetting(new BooleanSetting(
                "Only in End Areas",
                "Show the HUD only in the Dragon's Nest and Zealot Bruiser Hideout. Kills in The End always count.",
                true));
        this.showLobbyKills = registerSetting(new BooleanSetting(
                "Show Lobby Kills", "Add a HUD line with the kills since you joined this lobby.", true));
        this.showZealotsPerEye = registerSetting(new BooleanSetting(
                "Show Zealots per Eye", "Add a HUD line with your kills divided by the Summoning Eyes you got.",
                false));
        this.showEyesPerHour = registerSetting(new BooleanSetting(
                "Show Eyes per Hour", "Add a HUD line with the Summoning Eyes you get per hour of farming.", false));
        this.pityCorrect = registerSetting(new BooleanSetting(
                "Correct with Pity Widget",
                "If your tab list shows the Special Zealot pity widget, use it to fix missed or extra kills within about a minute.",
                true));
        this.hudX = registerSetting(new IntSetting(
                "HUD X Position", "How far the HUD sits from the left edge of the screen.",
                8, 0, 1920, 4, " px"));
        this.hudY = registerSetting(new IntSetting(
                "HUD Y Position", "How far the HUD sits from the top edge of the screen.",
                8, 0, 1080, 4, " px"));
        this.hudScale = registerSetting(new IntSetting(
                "HUD Scale", "How big the HUD is drawn. 100% is normal size.", 100, 50, 300, 10, "%"));
        this.eventPercent = registerSetting(new IntSetting(
                "Event XP Bonus",
                "Extra skill XP Hypixel is giving (events, maintenance), in percent. Checked on joining from a lobby.",
                30, 0, 200, 1, "%"));

        bestiaryScreen.register();
        promptGuide.register();
        coinStore.load(coinSources);
        sessionStore.load(engine);
        chat.add(new ChatRecorder(recorder));
        chat.add(new ZealotChatObserver(engine));
        chat.add(coinSources);
        chat.add(eventXp);
        menus.add(coinSources);
        menus.add(new CoinMenuRecorder(recorder));
        HiddenChatHook.register(chat, this::isEnabled, ZealotTrackerFeature::currentMillis);
    }

    /** Drops baselines and ends any recording. */
    @Override
    protected void onDisable() {
        sessionStore.flush(engine);
        engine.clearBaselines();
        engine.forgetXp();
        recorder.stop();
        lastLevel = null;
    }

    /**
     * Registers {@code /qtzealot reset|debug|record}.
     *
     * @param dispatcher the client command dispatcher
     */
    @Override
    public void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        LiteralArgumentBuilder<FabricClientCommandSource> reset = ClientCommands.literal("reset");
        reset.executes(this::executeReset);
        //Debug commands only exist for players who turned on debug mode with /qt debug
        LiteralArgumentBuilder<FabricClientCommandSource> debug = ClientCommands.literal("debug");
        debug.requires(source -> DebugMode.isEnabled());
        debug.executes(this::executeDebug);
        LiteralArgumentBuilder<FabricClientCommandSource> record = ClientCommands.literal("record");
        record.requires(source -> DebugMode.isEnabled() || recorder.isRecording());
        record.executes(this::executeRecord);

        RequiredArgumentBuilder<FabricClientCommandSource, Integer> percent =
                ClientCommands.argument("percent", IntegerArgumentType.integer(0, 200));
        percent.executes(this::executeEventXp);
        LiteralArgumentBuilder<FabricClientCommandSource> eventXpCommand = ClientCommands.literal("eventxp");
        eventXpCommand.then(percent);

        LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommands.literal("qtzealot");
        root.then(eventXpCommand);
        root.then(reset);
        root.then(debug);
        root.then(record);
        dispatcher.register(root);
    }

    /**
     * Resets the session.
     *
     * @param context the command context
     * @return {@code 1}
     */
    private int executeReset(CommandContext<FabricClientCommandSource> context) {
        engine.reset();
        pityCheck.reset();
        specialsAtPity = engine.specials();
        specialKillsAtPity = engine.specialKills();
        sessionStore.flush(engine);
        recorder.log(currentMillis(), "RESET", "");
        boolean hadStart = bestiary.hasStart();
        bestiary.reset();
        QtChat.info("Zealot Tracker session reset.");
        if (hadStart) {
            QtChat.action("The start Bestiary checkpoint was cleared.", "Open /be", "/be",
                    "Open the Bestiary to set a new start checkpoint");
        }
        return 1;
    }

    /**
     * Prints each source's state.
     *
     * @param context the command context
     * @return {@code 1}
     */
    private int executeDebug(CommandContext<FabricClientCommandSource> context) {
        QtChat.info("Zealot Tracker debug:");
        QtChat.detail("Scavenger " + scavengerLevel + ", Champion " + championLevel
                + ", XP enchant level " + xpEnchantLevel);
        for (String line : engine.describe()) {
            QtChat.detail(line);
        }
        for (String line : coinSources.describe()) {
            QtChat.detail(line);
        }
        return 1;
    }

    /**
     * Starts or stops a recording in the game folder.
     *
     * @param context the command context
     * @return {@code 1}
     */
    private int executeRecord(CommandContext<FabricClientCommandSource> context) {
        long now = currentMillis();
        if (recorder.isRecording()) {
            List<String> lines = engine.describe();
            for (String line : lines) {
                recorder.log(now, "SUMMARY", line);
            }
            recorder.stop();
            bestiary.reset();
            QtChat.info("Recording saved.");
            return 1;
        }
        Path folder = FabricLoader.getInstance().getGameDir();
        String name = "qtzealot-record-" + System.currentTimeMillis() + ".txt";
        Path file = folder.resolve(name);
        boolean started = recorder.start(file, now);
        worldRecorder.reset();
        recordedPurse = -1;
        recordedHeld = "";
        recordedWisdom = "";
        recordedEnchants = "";
        recordedMenu = "";
        recordedTabLines.clear();
        bestiary.reset();
        if (!started) {
            QtChat.info("Could not create the recording file in " + folder + ".");
            return 1;
        }
        QtChat.info("Recording started: " + name, file.toString());
        for (String line : coinSources.describe()) {
            recorder.log(now, "COINDATA", line);
        }
        QtChat.action("For a start checkpoint, open The End, then Endermite and Zealot.", "Open /be", "/be",
                "Open the Bestiary");
        return 1;
    }

    /**
     * Notes kill dings and records nearby sounds.
     *
     * @param soundId the sound identifier
     * @param x       x coordinate
     * @param y       y coordinate
     * @param z       z coordinate
     * @param volume  the volume
     * @param pitch   the pitch
     */
    @Override
    public void onSoundEvent(Identifier soundId, double x, double y, double z, float volume, float pitch) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        double distanceSquared = player.distanceToSqr(x, y, z);
        if (recorder.isRecording() && distanceSquared <= 1_600) {
            double distance = Math.sqrt(distanceSquared);
            String details = soundId + " pitch=" + pitch + " volume=" + volume + " distance=" + distance;
            recorder.log(currentMillis(), "SOUND", details);
        }
        boolean isDing = SOUND_EXP_PICKUP.equals(soundId) && pitch >= 1.45f && pitch <= 1.55f;
        if (isDing && distanceSquared <= 6.25) {
            long now = currentMillis();
            engine.onKillDing(now);
        }
    }

    /**
     * Polls the area, held item, tab list and purse.
     *
     * @param client the client
     */
    @Override
    public void onClientTick(Minecraft client) {
        LocalPlayer player = client.player;
        ClientLevel level = client.level;
        if (level == null || player == null) return;
        if (level != lastLevel) {
            engine.clearBaselines();
            engine.startLobby();
            worldRecorder.reset();
            coinStore.flush(coinSources);
            lastLevel = level;
            lastSeenAreaMillis = NEVER;
            lastTabReadMillis = NEVER;
            tabSaysEnd = null;
            //Tips for values still missing come back once in each new lobby until seen or dismissed
            promptedThisSession.clear();
            inAreaSinceMillis = NEVER;
        }
        long now = currentMillis();
        List<String> sidebar = readSidebarLines(client);
        updateArea(sidebar, now);
        updateHeld(player, now);
        updateTabWisdom(client, now);
        applyContext(now);
        if (effectiveArea(now) == ZealotKillEngine.Area.DRAGONS_NEST) {
            NestTagScanner.scan(level, player, engine, now);
        }
        readPurse(sidebar, now);
        engine.tick(now);
        readBestiary(client, now);
        menus.poll(client, now);
        readArmor(player, now);
        coinStore.tick(coinSources, now);
        sessionStore.tick(engine, now);
        if (recorder.isRecording()) worldRecorder.capture(level, player, recorder, now);
        promptForMissingValues(now);
        checkEventXp(now);
    }

    /**
     * After joining SkyBlock from another Hypixel lobby, compares the skill XP event Hypixel
     * announced with the Event XP Bonus setting, and offers to change the setting if they differ.
     *
     * @param now the current time
     */
    private void checkEventXp(long now) {
        int announced = eventXp.poll(now);
        if (announced == EventXpWatcher.PENDING) return;
        int current = eventPercent.getValue();
        if (announced == current) return;
        String keep = "/qtzealot eventxp " + current;
        String set = "/qtzealot eventxp " + announced;
        if (announced > 0) {
            String source = eventXp.eventName().isEmpty() ? "" : " (" + eventXp.eventName() + ")";
            QtChat.question("Hypixel is giving " + announced + "% more skill XP" + source + ". Change the Zealot Tracker's"
                            + " Event XP Bonus from " + current + "% to " + announced + "%?",
                    set, "Set Event XP Bonus to " + announced + "%",
                    keep, "Keep Event XP Bonus at " + current + "%");
        } else {
            QtChat.question("No skill XP boost was announced when you joined. Change the Zealot Tracker's"
                            + " Event XP Bonus from " + current + "% to 0%?",
                    set, "Set Event XP Bonus to 0%",
                    keep, "Keep Event XP Bonus at " + current + "%");
        }
    }

    /**
     * Sets the Event XP Bonus. Run by the event question's buttons, or typed.
     *
     * @param context the command context, with the percent
     * @return {@code 1}
     */
    private int executeEventXp(CommandContext<FabricClientCommandSource> context) {
        int percent = IntegerArgumentType.getInteger(context, "percent");
        boolean changed = percent != eventPercent.getValue();
        eventPercent.setValue(percent);
        ConfigManager.save(QTUtilsClient.FEATURES);
        String verb = changed ? "set to " : "stays at ";
        QtChat.info("Event XP Bonus " + verb + eventPercent.getValue() + "%.");
        return 1;
    }

    /**
     * Asks, one at a time, for values the tracker cannot read passively, each with a clickable
     * command that opens the menu that has it. Only runs in an End area, and only after the player
     * has been there a little while.
     *
     * @param now the current time
     */
    private void promptForMissingValues(long now) {
        if (effectiveArea(now) == ZealotKillEngine.Area.NONE) {
            inAreaSinceMillis = NEVER;
            return;
        }
        if (inAreaSinceMillis == NEVER) inAreaSinceMillis = now;
        if (now - inAreaSinceMillis < PROMPT_SETTLE_MS) return;
        if (now - lastPromptMillis < PROMPT_SPACING_MS) return;
        for (MissingValue missing : missingValues()) {
            if (!promptedThisSession.add(missing.id())) continue;
            boolean shown = QtChat.prompt(missing.id(), missing.message(), missing.label(),
                    missing.command(), missing.hover());
            if (shown) {
                lastPromptMillis = now;
                return;
            }
        }
    }

    /**
     * Returns the values the menu guide should lead to: those still missing and not dismissed. The
     * Combat Wisdom guide only runs in The End, the one place the tab list can show it.
     *
     * @return the prompt ids, empty when the tracker is off or has everything
     */
    private Set<String> guideTargets() {
        Set<String> targets = new HashSet<>();
        if (!isEnabled()) return targets;
        long now = currentMillis();
        for (MissingValue missing : missingValues()) {
            if (QtChat.dismissedPrompts().contains(missing.id())) continue;
            boolean endOnly = missing.id().equals(GuideSteps.COMBAT_WISDOM)
                    || missing.id().equals(GuideSteps.PITY_WIDGET);
            if (endOnly && !inTheEnd(now)) continue;
            //While recording, the checkpoint's own Bestiary outlines take over
            if (missing.id().equals(GuideSteps.BESTIARY) && recorder.isRecording()) continue;
            targets.add(missing.id());
        }
        return targets;
    }

    /**
     * Lists the values that are still unknown, in the order they matter for counting.
     *
     * @return the missing values, empty when everything is known
     */
    private List<MissingValue> missingValues() {
        List<MissingValue> missing = new ArrayList<>();
        if (tabWisdom < 0) {
            missing.add(new MissingValue(GuideSteps.COMBAT_WISDOM,
                    "Combat Wisdom isn't on your tab list; the Zealot Tracker needs it to tell mobs apart."
                            + " In /tablist open Widgets in The End (use the back arrow if you are elsewhere),"
                            + " right-click Stats Widget, open Shown Stats and turn on Combat Wisdom.",
                    "Open /tablist", "/tablist", "Open the tab list widget settings"));
        }
        if (!coinSources.knowsBestiary()) {
            missing.add(new MissingValue(GuideSteps.BESTIARY,
                    "The Zealot Tracker needs your Bestiary coin bonus. Open The End page once.",
                    "Open /be", "/be", "Open the Bestiary"));
        }
        if (!coinSources.knowsPets()) {
            missing.add(new MissingValue(GuideSteps.PETS,
                    "The Zealot Tracker needs to see your pets once to know their bonuses. Flip through every page.",
                    "Open /pets", "/pets", "Open your Pets menu"));
        }
        if (!coinSources.knowsAccessories()) {
            missing.add(new MissingValue(GuideSteps.ACCESSORIES,
                    "The Zealot Tracker looks for a Scavenger accessory. Flip through every Accessory Bag page once.",
                    "Open /ab", "/ab", "Open your Accessory Bag"));
        }
        if (!coinSources.knowsMidas()) {
            missing.add(new MissingValue(GuideSteps.MIDAS,
                    "If you have the Midas Touch attribute, open your Attribute Menu once.",
                    "Open /attributes", "/attributes", "Open the Attribute Menu"));
        }
        if (pityCorrect.getValue() && !pitySeen) {
            missing.add(new MissingValue(GuideSteps.PITY_WIDGET,
                    "Optional: turn on the Special Zealot pity widget and the Zealot Tracker can fix missed kills"
                            + " by itself. In /tablist open Widgets in The End and turn on the Special Zealot widget.",
                    "Open /tablist", "/tablist", "Open the tab list widget settings"));
        }
        return missing;
    }

    /**
     * Saves the kill counts and coin data when the game closes, so the session carries on next time.
     */
    @Override
    public void onShutdown() {
        sessionStore.flush(engine);
        coinStore.flush(coinSources);
    }

    /**
     * Lists the tracker's commands for {@code /qt help}.
     *
     * @return each command mapped to what it does
     */
    @Override
    public Map<String, String> getCommandHelp() {
        Map<String, String> help = new LinkedHashMap<>();
        help.put("/qtzealot reset", "Start a new Zealot Tracker session at 0 kills");
        help.put("/qtzealot eventxp <percent>", "Set the Event XP Bonus, 0 when no XP boost is running");
        if (DebugMode.isEnabled()) {
            help.put("/qtzealot record", "Start or stop a recording for bug reports");
            help.put("/qtzealot debug", "Show what the Zealot Tracker has read so far");
        }
        return help;
    }

    /**
     * Reads the worn armor about once a second.
     *
     * @param player the player
     * @param now    the current time
     */
    private void readArmor(LocalPlayer player, long now) {
        if (now - lastArmorReadMillis < TAB_READ_INTERVAL_MS) return;
        lastArmorReadMillis = now;
        List<ItemSnapshot> pieces = ItemReader.wornArmor(player);
        coinSources.readArmor(pieces);
    }

    /**
     * While recording, reads an open Bestiary menu, logs its text and reports checkpoint progress.
     *
     * @param client the client
     * @param now    the current time
     */
    private void readBestiary(Minecraft client, long now) {
        if (!recorder.isRecording()) return;
        String title = bestiaryScreen.openTitle(client);
        List<BestiaryCheckpoint.Entry> entries = bestiaryScreen.openEntries(client);
        BestiaryCheckpoint.Page page = BestiaryCheckpoint.pageOf(title, entries);
        logMenu(title, entries, now);

        List<String> messages = bestiary.update(page, entries, engine.total(), now);
        for (String message : messages) {
            recorder.log(now, "BESTIARY", message);
            QtChat.info(message);
        }
    }

    /**
     * Records the raw text of Bestiary menus whenever it changes, so counts can be checked later.
     *
     * @param title   the menu title
     * @param entries the menu items
     * @param now     the current time
     */
    private void logMenu(String title, List<BestiaryCheckpoint.Entry> entries, long now) {
        boolean relevant = title.contains("Bestiary") || title.contains("The End")
                || title.contains("Enderm");
        if (!relevant) return;
        String content = title + entries;
        if (content.equals(recordedMenu)) return;
        recordedMenu = content;
        recorder.log(now, "MENU", title + " tracked=" + engine.total());
        for (BestiaryCheckpoint.Entry entry : entries) {
            if (entry.lore().isEmpty()) continue;
            String lore = String.join(" | ", entry.lore());
            recorder.log(now, "MENUITEM", entry.slot() + " " + entry.name() + " | " + lore);
        }
    }

    /**
     * Forwards Action Bar text.
     *
     * @param message the message
     */
    @Override
    public void onActionBarMessage(Component message) {
        String text = plainText(message);
        long now = currentMillis();
        recorder.log(now, "ACTIONBAR", text);
        if (rememberAreaName(text, now)) applyContext(now);
        int before = engine.total();
        engine.onActionBar(now, text);
        int added = engine.total() - before;
        if (added != 0) recorder.log(now, "COUNTED", added + " total=" + engine.total());
    }

    /**
     * Passes chat to the observers.
     *
     * @param original the chat message
     * @return the message unchanged
     */
    @Override
    public Component onModifyGameMessage(Component original) {
        String text = plainText(original).trim();
        long now = currentMillis();
        chat.dispatch(text, now, false);
        return original;
    }

    /**
     * Renders the Zealot Tracker overlay card.
     *
     * @param graphics    the 26.2 GUI graphics extractor
     * @param partialTick the frame interpolation tick delta
     */
    @Override
    public void onRenderHud(GuiGraphicsExtractor graphics, float partialTick) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;

        long now = currentMillis();
        int totalKills = engine.total();
        ZealotKillEngine.Area area = effectiveArea(now);
        if (endOnly.getValue() && area == ZealotKillEngine.Area.NONE) return;

        List<Component> lines = buildHudLines(totalKills);

        Font font = client.font;
        //The HUD is drawn at 0,0 in its own space, moved to its position and scaled there
        float scale = hudScale.getValue() / 100f;
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(hudX.getValue(), hudY.getValue());
        pose.scale(scale, scale);
        int x = 0;
        int y = 0;

        int maxTextWidth = 0;
        for (Component line : lines) {
            int width = font.width(line);
            maxTextWidth = Math.max(maxTextWidth, width);
        }

        int padding = 6;
        int lineHeight = 11;
        int boxWidth = maxTextWidth + (padding * 2) + 2;
        int boxHeight = (lines.size() * lineHeight) + (padding * 2) - 2;
        int rightX = x + boxWidth;
        int bottomY = y + boxHeight;
        int accentRightX = x + 2;

        int backgroundColor = 0x88181825;
        //Blue and white, matching the [QT] chat style
        int accentColor = 0xFF5555FF;
        graphics.fill(x, y, rightX, bottomY, backgroundColor);
        graphics.fill(x, y, accentRightX, bottomY, accentColor);

        int textX = x + padding + 2;
        int textY = y + padding;
        int textColor = 0xFFFFFFFF;
        for (Component line : lines) {
            graphics.text(font, line, textX, textY, textColor);
            textY += lineHeight;
        }
        pose.popMatrix();
    }

    /**
     * Builds the overlay rows.
     *
     * @param totalKills the displayed total
     * @return the rows
     */
    private List<Component> buildHudLines(int totalKills) {
        List<Component> lines = new ArrayList<>();
        MutableComponent title = Component.literal("Zealot Tracker");
        title.withStyle(QtChat.PREFIX_COLOR, ChatFormatting.BOLD);
        lines.add(title);
        addStat(lines, "Kills", String.format(Locale.ROOT, "%,d", totalKills));
        if (showLobbyKills.getValue()) {
            addStat(lines, "Lobby Kills", String.format(Locale.ROOT, "%,d", engine.lobbyKills()));
        }
        addStat(lines, "Kills/Hr", String.format(Locale.ROOT, "%,d", engine.killsPerHour()));
        int sinceSpecial = pityCheck.sinceSpecial(engine.total(), engine.sinceSpecial());
        addStat(lines, "Since Last Special", String.format(Locale.ROOT, "%,d", sinceSpecial));
        //Eyes only count RARE DROP! Summoning Eye lines, so eyes placed or bought are left out
        addStat(lines, "Eyes", String.format(Locale.ROOT, "%,d", engine.eyes()));
        if (showZealotsPerEye.getValue()) {
            double perEye = engine.zealotsPerEye();
            addStat(lines, "Zealots/Eye", (perEye < 0) ? "-" : String.format(Locale.ROOT, "%,.0f", perEye));
        }
        if (showEyesPerHour.getValue()) {
            addStat(lines, "Eyes/Hr", String.format(Locale.ROOT, "%.2f", engine.eyesPerHour()));
        }
        if (DebugMode.isEnabled()) {
            addStat(lines, "Specials", String.format(Locale.ROOT, "%,d", engine.specials()));
            addStat(lines, "XP / Kill", String.format(Locale.ROOT, "%.1f", engine.lastXpPerKill()));
            if (pityCheck.hasDrift()) {
                addStat(lines, "Pity Drift", String.format(Locale.ROOT, "%+d", pityCheck.drift()));
            }
        }
        long seconds = engine.activeMillis() / 1_000L;
        addStat(lines, "Active Time", String.format(Locale.ROOT, "%d:%02d:%02d",
                seconds / 3600, (seconds / 60) % 60, seconds % 60));
        return lines;
    }

    /**
     * Appends one overlay row: the label in white, the value in blue.
     *
     * @param lines the rows being built
     * @param label the row label
     * @param value the row value
     */
    private static void addStat(List<Component> lines, String label, String value) {
        MutableComponent line = Component.literal(label + ": ");
        line.withStyle(QtChat.TEXT_COLOR);
        line.append(Component.literal(value).withStyle(QtChat.PREFIX_COLOR));
        lines.add(line);
    }


    /**
     * Remembers the farming area named on the sidebar, if any.
     *
     * @param sidebarLines the formatting-stripped sidebar rows
     * @param now          the current time in milliseconds
     */
    private void updateArea(List<String> sidebarLines, long now) {
        for (String line : sidebarLines) {
            if (line.contains(AREA_BRUISER_HIDEOUT)) {
                lastSeenArea = ZealotKillEngine.Area.BRUISER_HIDEOUT;
                lastSeenAreaMillis = now;
                return;
            }
            if (line.contains(AREA_DRAGONS_NEST)) {
                lastSeenArea = ZealotKillEngine.Area.DRAGONS_NEST;
                lastSeenAreaMillis = now;
                return;
            }
        }
    }

    /**
     * Remembers the farming area named in a line of text. The action bar names the area a moment
     * before the sidebar does, so a kill right after entering an area is not mistaken for the old
     * one. Void Slate is the zone of the Hideout, as the Bestiary counts of a recording showed.
     *
     * @param text the formatting-stripped line
     * @param now  the current time in milliseconds
     * @return {@code true} if the line named a farming area
     */
    private boolean rememberAreaName(String text, long now) {
        if (text.contains(AREA_BRUISER_HIDEOUT) || text.contains(ZONE_VOID_SLATE)) {
            lastSeenArea = ZealotKillEngine.Area.BRUISER_HIDEOUT;
        } else if (text.contains(AREA_DRAGONS_NEST)) {
            lastSeenArea = ZealotKillEngine.Area.DRAGONS_NEST;
        } else {
            return false;
        }
        lastSeenAreaMillis = now;
        return true;
    }

    /**
     * Returns the farming area, allowing a few seconds after leaving it for bolts still in flight.
     *
     * @param now the current time in milliseconds
     * @return the area, or {@code NONE}
     */
    private ZealotKillEngine.Area effectiveArea(long now) {
        boolean recent = now - lastSeenAreaMillis <= AREA_GRACE_MS;
        return recent ? lastSeenArea : ZealotKillEngine.Area.NONE;
    }

    /**
     * Tracks the held item and reads the Scavenger, Champion and Toxophilite levels of any
     * enchanted item. The Combat XP bonus is kept from the last weapon that had Champion or
     * Toxophilite.
     *
     * @param player the player
     * @param now    the current time
     */
    private void updateHeld(LocalPlayer player, long now) {
        ItemStack held = player.getMainHandItem();
        String name = held.isEmpty() ? "" : itemName(held);
        if (recorder.isRecording() && !name.equals(recordedHeld)) {
            recordedHeld = name;
            recorder.log(now, "HELD", name);
        }
        CompoundTag data = readCustomData(held);
        String itemId = (data == null) ? "" : data.getStringOr("id", "");
        boolean raider = itemId.toUpperCase(Locale.ROOT).contains("RAIDER");
        weaponCoins = raider ? CoinEngine.RAIDER_COINS : 0;
        if (data == null || !data.contains("enchantments")) return;
        CompoundTag enchantments = data.getCompoundOrEmpty("enchantments");
        scavengerLevel = enchantments.getIntOr("scavenger", 0);
        championLevel = enchantments.getIntOr("champion", 0);
        int toxophiliteLevel = enchantments.getIntOr("toxophilite", 0);
        int bonusLevel = Math.max(championLevel, toxophiliteLevel);
        if (bonusLevel > 0) xpEnchantLevel = bonusLevel;
        String summary = "scavenger=" + scavengerLevel + " champion=" + championLevel
                + " toxophilite=" + toxophiliteLevel;
        if (recorder.isRecording() && !summary.equals(recordedEnchants)) {
            recordedEnchants = summary;
            recorder.log(now, "ENCHANTS", summary);
        }
    }

    /**
     * Reads Combat Wisdom and the Area line from the tab list about once a second.
     *
     * @param client the client
     * @param now    the current time
     */
    private void updateTabWisdom(Minecraft client, long now) {
        if (now - lastTabReadMillis < TAB_READ_INTERVAL_MS) return;
        lastTabReadMillis = now;
        ClientPacketListener connection = client.getConnection();
        if (connection == null) return;

        Collection<PlayerInfo> entries = connection.getListedOnlinePlayers();
        boolean wisdomFound = false;
        Boolean saysEnd = null;
        for (PlayerInfo entry : entries) {
            Component displayName = entry.getTabListDisplayName();
            if (displayName == null) continue;
            String text = plainText(displayName).trim();
            // Widget lines have a colon; player names do not, so they are left out of recordings.
            boolean widget = text.contains(":");
            if (recorder.isRecording() && widget && recordedTabLines.add(text)) {
                recorder.log(now, "TAB", text);
            }
            int pity = PityCheck.parse(text);
            if (pity >= 0) {
                pitySeen = true;
                if (engine.specials() != specialsAtPity) {
                    specialsAtPity = engine.specials();
                    pityCheck.onSpecialSpawned();
                }
                if (engine.specialKills() != specialKillsAtPity) {
                    pityCheck.onSpecialKilled(engine.specialKills() - specialKillsAtPity);
                    specialKillsAtPity = engine.specialKills();
                }
                pityCheck.setCorrecting(pityCorrect.getValue());
                if (pityCheck.onPity(pity, engine.total(), now) && recorder.isRecording()) {
                    recorder.log(now, "PITY", text);
                }
                int correction = pityCheck.takeCorrection();
                if (correction != 0) {
                    engine.correct(correction);
                    recorder.log(now, "PITYFIX", String.valueOf(correction));
                    if (DebugMode.isEnabled()) {
                        QtChat.detail(String.format(Locale.ROOT,
                                "Zealot Tracker: corrected %+d from the pity widget.", correction));
                    }
                }
                continue;
            }
            if (text.startsWith(TAB_AREA_PREFIX)) {
                saysEnd = text.substring(TAB_AREA_PREFIX.length()).trim().equals(AREA_THE_END);
                continue;
            }
            // Anchored to the start so that chat-like text elsewhere in the row cannot match.
            if (wisdomFound) continue;
            Matcher matcher = TAB_WISDOM_PATTERN.matcher(text);
            if (!matcher.lookingAt()) continue;
            wisdomFound = true;
            String digits = matcher.group(1).replace(",", "");
            tabWisdom = Double.parseDouble(digits);
            if (recorder.isRecording() && !text.equals(recordedWisdom)) {
                recordedWisdom = text;
                recorder.log(now, "WISDOM", text);
            }
        }
        tabSaysEnd = saysEnd;
    }

    /**
     * Tells whether the player is in The End, where kills are always counted. The tab list's Area
     * line decides; without it, being in the Dragon's Nest or Zealot Bruiser Hideout counts.
     *
     * @param now the current time
     * @return {@code true} in The End
     */
    private boolean inTheEnd(long now) {
        if (effectiveArea(now) != ZealotKillEngine.Area.NONE) return true;
        return Boolean.TRUE.equals(tabSaysEnd);
    }

    /**
     * Sends settings and gating to the engine.
     *
     * @param now the current time
     */
    private void applyContext(long now) {
        ZealotKillEngine.Stats stats = new ZealotKillEngine.Stats();
        stats.petWisdom = coinSources.endermanPetWisdom();
        stats.comboWisdomPerTier = coinSources.comboWisdomPerTier();
        stats.eventXpPercent = eventPercent.getValue();
        stats.tabWisdom = tabWisdom;
        stats.xpEnchantLevel = xpEnchantLevel;
        stats.scavengerLevel = scavengerLevel;
        stats.championCoinLevel = championLevel;
        stats.weaponCoins = weaponCoins;
        stats.coinSources = coinSources.sources();
        stats.alternatePetCoins = coinSources.possiblePetCoins();

        //Kills count anywhere in The End; Only in End Areas just hides the HUD elsewhere
        engine.configure(stats, effectiveArea(now), inTheEnd(now));
    }

    /**
     * Reads the purse from the sidebar.
     *
     * @param sidebar the sidebar rows
     * @param now     the current time
     */
    private void readPurse(List<String> sidebar, long now) {
        for (String line : sidebar) {
            Matcher matcher = PURSE_PATTERN.matcher(line);
            if (!matcher.find()) continue;
            String digits = matcher.group(1).replace(",", "");
            double purse = Double.parseDouble(digits);
            if (recorder.isRecording() && purse != recordedPurse) {
                recordedPurse = purse;
                recorder.log(now, "PURSE", line);
            }
            int latestGain = readPurseGain(line);
            engine.onPurse(now, purse, latestGain);
            return;
        }
    }

    /**
     * Reads the {@code (+N)} the sidebar shows beside the purse after gaining coins.
     *
     * @param line the purse row
     * @return the coins of the latest gain, or {@code -1} if none is shown
     */
    private static int readPurseGain(String line) {
        Matcher matcher = PURSE_GAIN_PATTERN.matcher(line);
        if (!matcher.find()) return -1;
        String digits = matcher.group(1).replace(",", "");
        return Integer.parseInt(digits);
    }

    /**
     * Reads the sidebar rows as plain text. Only the team prefix and suffix are used where a team
     * exists, which keeps filler characters in the entry name out of area names.
     *
     * @param client the active Minecraft client instance
     * @return the sidebar rows, or an empty list
     */
    private static List<String> readSidebarLines(Minecraft client) {
        List<String> lines = new ArrayList<>();
        if (client.level == null) return lines;

        Scoreboard scoreboard = client.level.getScoreboard();
        Objective sidebar = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (sidebar == null) return lines;

        Collection<PlayerScoreEntry> entries = scoreboard.listPlayerScores(sidebar);
        for (PlayerScoreEntry entry : entries) {
            String owner = entry.owner();
            PlayerTeam team = scoreboard.getPlayersTeam(owner);
            String middle = (team == null) ? owner : "";
            Component middleComponent = Component.literal(middle);
            Component formatted = PlayerTeam.formatNameForTeam(team, middleComponent);
            String text = plainText(formatted);
            lines.add(text);
        }
        return lines;
    }

    /**
     * Returns an item's display name without formatting.
     *
     * @param stack the item
     * @return the plain name
     */
    private static String itemName(ItemStack stack) {
        Component hoverName = stack.getHoverName();
        return plainText(hoverName);
    }

    /**
     * Returns a copy of the SkyBlock data attached to an item.
     *
     * @param stack the item
     * @return the data tag, or {@code null} if the item has none
     */
    private static CompoundTag readCustomData(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return null;
        return customData.copyTag();
    }

    /**
     * Returns a component's text with legacy formatting codes removed.
     *
     * @param component the component
     * @return the plain text, never {@code null}
     */
    private static String plainText(Component component) {
        String raw = component.getString();
        String stripped = ChatFormatting.stripFormatting(raw);
        return (stripped == null) ? "" : stripped;
    }

    /**
     * Returns a monotonic millisecond clock that is unaffected by system time changes.
     *
     * @return milliseconds since this class was loaded
     */
    private static long currentMillis() {
        long elapsedNanos = System.nanoTime() - CLOCK_START_NANOS;
        return elapsedNanos / 1_000_000L;
    }
}
