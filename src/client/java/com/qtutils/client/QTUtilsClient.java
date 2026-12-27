package com.qtutils.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.qtutils.client.features.cooldown.ItemCooldownFeature;
import com.qtutils.client.features.hud.HudInfoFeature;
import com.qtutils.client.features.players.OnlineFeature;
import com.qtutils.client.features.players.PlayersFeature;
import com.qtutils.client.features.players.TagStyleFeature;
import com.qtutils.client.features.price.PriceFeature;
import com.qtutils.client.features.sound.MuteSoundsFeature;
import com.qtutils.client.features.render.HideArrowsFeature;
import com.qtutils.client.features.render.HideCloseParticlesFeature;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.ConfigManager;
import com.qtutils.client.record.ChunkTimer;
import com.qtutils.client.record.Recorder;
import com.qtutils.client.record.ViewRecorder;
import com.qtutils.client.data.Chat;
import com.qtutils.client.data.GameData;
import com.qtutils.client.features.end.EndServices;
import com.qtutils.client.visibility.EntityVisibility;
import com.qtutils.client.features.highlight.Highlights;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.core.FeatureManager;
import com.qtutils.client.features.chat.ChatHistoryFeature;
import com.qtutils.client.features.chat.DadJokeFeature;
import com.qtutils.client.features.end.dragon.DragonFeature;
import com.qtutils.client.features.end.dragon.DragonTrackerFeature;
import com.qtutils.client.features.end.golem.GolemFeature;
import com.qtutils.client.features.end.golem.GolemSharingFeature;
import com.qtutils.client.features.end.golem.GolemTrackerFeature;
import com.qtutils.client.features.end.slayer.VoidgloomFeature;
import com.qtutils.client.features.end.zealot.LobbyZealotsFeature;
import com.qtutils.client.features.end.zealot.ZealotHighlightFeature;
import com.qtutils.client.features.end.zealot.ZealotSharingFeature;
import com.qtutils.client.features.end.zealot.ZealotTrackerFeature;
import com.qtutils.client.features.render.CustomHandFeature;
import com.qtutils.client.features.render.HudFpsLimiterFeature;
import com.qtutils.client.features.render.SmoothSkinsFeature;
import com.qtutils.client.features.render.SmoothStepFeature;
import com.qtutils.client.features.render.dark.DarkModeFeature;
import com.qtutils.client.features.util.RareDropTest;
import com.qtutils.client.features.util.ServerClock;
import com.qtutils.client.features.warp.WarpCooldownFeature;
import com.qtutils.client.gui.HudEditScreen;
import com.qtutils.client.gui.QTUtilsConfigScreen;
import com.qtutils.client.hud.RareDropAlert;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Map;

public class QTUtilsClient implements ClientModInitializer {

    public static final FeatureManager FEATURES = new FeatureManager();

    //Id of the one-time welcome tip, saved with the dismissed prompts
    private static final String WELCOME_TIP = "welcome";
    //Ticks in a world before the welcome tip, so it lands after the join messages (20 ticks = 1 s)
    private static final int WELCOME_DELAY_TICKS = 100;

    private int worldTicks;

    /**
     * Initializes all client-side features, loads persisted settings, and registers Fabric event observers.
     */
    @Override
    public void onInitializeClient() {
        DadJokeFeature dadJokeFeature = new DadJokeFeature();
        FEATURES.register(dadJokeFeature);

        ChatHistoryFeature chatHistoryFeature = new ChatHistoryFeature();
        FEATURES.register(chatHistoryFeature);

        HudInfoFeature hudInfoFeature = new HudInfoFeature();
        FEATURES.register(hudInfoFeature);

        HudFpsLimiterFeature hudFpsLimiterFeature = new HudFpsLimiterFeature();
        FEATURES.register(hudFpsLimiterFeature);

        CustomHandFeature customHandFeature = new CustomHandFeature();
        FEATURES.register(customHandFeature);
        FEATURES.register(new SmoothStepFeature());
        FEATURES.register(new SmoothSkinsFeature());

        FEATURES.register(new PriceFeature());
        FEATURES.register(new ItemCooldownFeature());

        FEATURES.register(new DarkModeFeature());

        FEATURES.register(new HideArrowsFeature());
        FEATURES.register(new HideCloseParticlesFeature());

        EndServices end = new EndServices();
        GolemFeature golemFeature = new GolemFeature(end.bosses(), end.golemLoot(), end.stage4());
        FEATURES.register(golemFeature);

        GolemTrackerFeature golemTrackerFeature =
                new GolemTrackerFeature(end.bosses(), end.golemLoot());
        FEATURES.register(golemTrackerFeature);

        DragonFeature dragonFeature = new DragonFeature(end.bosses(), end.dragonLoot());
        FEATURES.register(dragonFeature);

        DragonTrackerFeature dragonTrackerFeature = new DragonTrackerFeature(end.bosses(), end.dragonLoot());
        FEATURES.register(dragonTrackerFeature);

        //After the golem and dragon features, so the settings window lists them before it under End
        ZealotTrackerFeature zealotTrackerFeature = new ZealotTrackerFeature();
        FEATURES.register(zealotTrackerFeature);
        FEATURES.register(new ZealotHighlightFeature());
        LobbyZealotsFeature lobbyZealots = new LobbyZealotsFeature();
        FEATURES.register(lobbyZealots);

        FEATURES.register(new VoidgloomFeature());

        WarpCooldownFeature warpCooldownFeature = new WarpCooldownFeature();
        FEATURES.register(warpCooldownFeature);

        OnlineFeature onlineFeature = new OnlineFeature();
        FEATURES.register(onlineFeature);
        PlayersFeature playersFeature = new PlayersFeature(onlineFeature);
        FEATURES.register(playersFeature);
        FEATURES.register(new TagStyleFeature(playersFeature));
        FEATURES.register(new GolemSharingFeature(end.stage4(), onlineFeature));
        FEATURES.register(new ZealotSharingFeature(lobbyZealots, onlineFeature));

        FEATURES.register(MuteSoundsFeature.portals());
        FEATURES.register(MuteSoundsFeature.endermen());
        FEATURES.register(MuteSoundsFeature.voidstormThunder());

        ConfigManager.load(FEATURES);

        GameData data = GameData.shared();
        data.arrows().register();
        //The features read a message before the services, so a spawn is known before a death is announced
        data.chat().observe(FEATURES::dispatchChat);
        data.chat().observeHidden(FEATURES::dispatchChat);
        data.chat().observe((text, now, hidden) -> end.bosses().onChat(text));

        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> overlay || !FEATURES.hidesChat(Chat.plain(message)));
        ClientReceiveMessageEvents.MODIFY_GAME.register(this::handleGameMessage);
        ClientReceiveMessageEvents.GAME_CANCELED.register((message, overlay) -> {
            if (!overlay) data.chat().receive(message, Recorder.now(), true);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> ServerClock.shared().onClientTick());
        ClientTickEvents.END_CLIENT_TICK.register(FEATURES::dispatchClientTick);
        ClientTickEvents.END_CLIENT_TICK.register(end::tick);
        //After the features, so what they hide and highlight follows what they saw this tick
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            EntityVisibility.shared().refresh();
            Highlights.refresh();
        });
        ClientTickEvents.END_CLIENT_TICK.register(this::showWelcomeTip);
        //After the features, so it sees what they saw this tick
        ViewRecorder views = new ViewRecorder();
        views.register();
        new ChunkTimer().register();
        ClientTickEvents.END_CLIENT_TICK.register(views::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            Recorder.shared().stop();
            FEATURES.dispatchShutdown();
        });

        Identifier hudId = Identifier.fromNamespaceAndPath("qtutils", "hud");
        HudElement hudElement = (graphics, tickCounter) -> {
            float partialTick = tickCounter.getGameTimeDeltaPartialTick(true);
            FEATURES.dispatchRenderHud(graphics, partialTick);
            RareDropAlert.draw(graphics);
        };
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, hudId, hudElement);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            registerMainCommand(dispatcher, "qtutils");
            registerMainCommand(dispatcher, "qt");
            FEATURES.registerAllCommands(dispatcher);
        });
    }

    /**
     * Shows a one-time tip a few seconds after the player first enters a world with the mod, so a
     * new player learns where the settings are.
     *
     * @param client the client
     */
    private void showWelcomeTip(Minecraft client) {
        if (client.player == null || client.level == null) {
            worldTicks = 0;
            return;
        }
        if (++worldTicks != WELCOME_DELAY_TICKS) return;
        boolean shown = QtChat.tipOnce(WELCOME_TIP,
                "QTUtils is on. Open the settings with /qt, and see every command with /qt help.",
                "Open /qt", "/qt", "Open the QTUtils settings");
        if (shown) ConfigManager.save(FEATURES);
    }

    /**
     * Registers a main command: on its own it opens the settings screen; {@code help} lists every
     * command, {@code dontask <id>} hides a prompt for good, and {@code resetprompts} brings hidden
     * prompts back. {@code /qt} and {@code /qtutils} are the same command.
     *
     * @param dispatcher the client command dispatcher
     * @param name       the command name, without the slash
     */
    private void registerMainCommand(CommandDispatcher<FabricClientCommandSource> dispatcher, String name) {
        LiteralArgumentBuilder<FabricClientCommandSource> help = ClientCommands.literal("help");
        help.executes(this::showHelp);

        RequiredArgumentBuilder<FabricClientCommandSource, String> promptId =
                ClientCommands.argument("id", StringArgumentType.word());
        promptId.executes(this::dismissPrompt);
        LiteralArgumentBuilder<FabricClientCommandSource> dontAsk = ClientCommands.literal("dontask");
        dontAsk.then(promptId);

        LiteralArgumentBuilder<FabricClientCommandSource> resetPrompts = ClientCommands.literal("resetprompts");
        resetPrompts.executes(this::resetPrompts);

        LiteralArgumentBuilder<FabricClientCommandSource> gui = ClientCommands.literal("gui");
        gui.executes(this::openHudEditor);

        LiteralArgumentBuilder<FabricClientCommandSource> debug = ClientCommands.literal("debug");
        debug.executes(this::toggleDebug);

        //A debug command: it only exists while debug mode is on
        RequiredArgumentBuilder<FabricClientCommandSource, String> dropItem =
                ClientCommands.argument("item", StringArgumentType.word());
        dropItem.suggests((context, builder) -> {
            for (String id : RareDropTest.ids()) {
                if (id.startsWith(builder.getRemainingLowerCase())) builder.suggest(id);
            }
            return builder.buildFuture();
        });
        dropItem.executes(this::testRareDrop);
        LiteralArgumentBuilder<FabricClientCommandSource> rareDropTest = ClientCommands.literal("raredroptest");
        rareDropTest.requires(source -> DebugMode.isEnabled());
        rareDropTest.then(dropItem);

        //Not a literal, so that tab completion never offers it
        RequiredArgumentBuilder<FabricClientCommandSource, String> hidden =
                ClientCommands.argument("page", StringArgumentType.word());
        hidden.executes(this::openHiddenPage);

        LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommands.literal(name);
        root.executes(this::openConfigScreen);
        root.then(rareDropTest);
        root.then(help);
        root.then(gui);
        root.then(debug);
        root.then(dontAsk);
        root.then(resetPrompts);
        root.then(hidden);
        dispatcher.register(root);
    }

    /**
     * Lists every QTUtils command with what it does.
     *
     * @param context the command context
     * @return {@code 1}
     */
    private int showHelp(CommandContext<FabricClientCommandSource> context) {
        QtChat.info("QTUtils commands (click one to put it in the chat box):");
        QtChat.commandHelp("/qt", "Open the QTUtils settings (same as /qtutils)");
        QtChat.commandHelp("/qt gui", "Move and resize the on-screen elements");
        QtChat.commandHelp("/qt help", "Show this list");
        QtChat.commandHelp("/qt resetprompts", "Show the tips you chose not to see again");
        QtChat.commandHelp("/qt debug", "Turn debug mode " + (DebugMode.isEnabled() ? "off" : "on")
                + " (extra commands and HUD lines)");
        if (DebugMode.isEnabled()) {
            QtChat.commandHelp("/qt raredroptest <item>", "Show the rare drop notice for an item without a kill");
        }
        for (Feature feature : FEATURES.getFeatures()) {
            for (Map.Entry<String, String> entry : feature.getCommandHelp().entrySet()) {
                QtChat.commandHelp(entry.getKey(), entry.getValue());
            }
        }
        return 1;
    }

    /**
     * Shows the rare drop notice for an item. Debug mode only.
     *
     * @param context the command context, with the item
     * @return {@code 1} if shown, {@code 0} for an unknown item
     */
    private int testRareDrop(CommandContext<FabricClientCommandSource> context) {
        String item = StringArgumentType.getString(context, "item");
        if (RareDropTest.show(item)) return 1;
        QtChat.info("Unknown item. Try one of: " + String.join(", ", RareDropTest.ids()) + ".");
        return 0;
    }

    /**
     * Turns the global debug mode on or off.
     *
     * @param context the command context
     * @return {@code 1}
     */
    private int toggleDebug(CommandContext<FabricClientCommandSource> context) {
        DebugMode.setEnabled(!DebugMode.isEnabled());
        ConfigManager.save(FEATURES);
        if (!DebugMode.isEnabled() && Recorder.shared().isRecording()) {
            Recorder.shared().stop();
            QtChat.info("Recording saved.");
        }
        if (DebugMode.isEnabled()) {
            QtChat.info("Debug mode on. Debug commands and extra HUD lines are shown; see /qt help.");
        } else {
            QtChat.info("Debug mode off.");
        }
        return 1;
    }

    /**
     * Opens the recorder page for {@code /qt record} in debug mode. Anything else is answered like
     * any other command that does not exist.
     *
     * @param context the command context, with the word typed
     * @return {@code 1} if the page was opened
     */
    private int openHiddenPage(CommandContext<FabricClientCommandSource> context) {
        String word = StringArgumentType.getString(context, "page");
        if (!DebugMode.isEnabled() || !word.equals("record")) {
            QtChat.info("Unknown command. See /qt help.");
            return 0;
        }
        Minecraft client = Minecraft.getInstance();
        QTUtilsConfigScreen screen = QTUtilsConfigScreen.forRecorder();
        client.execute(() -> client.setScreenAndShow(screen));
        return 1;
    }

    /**
     * Hides a prompt for good. Run by the prompt's red button.
     *
     * @param context the command context, with the prompt id
     * @return {@code 1}
     */
    private int dismissPrompt(CommandContext<FabricClientCommandSource> context) {
        String id = StringArgumentType.getString(context, "id");
        QtChat.dismiss(id);
        ConfigManager.save(FEATURES);
        QtChat.info("Got it, that tip won't show again. Use /qt resetprompts to bring tips back.");
        return 1;
    }

    /**
     * Brings back every prompt the player hid.
     *
     * @param context the command context
     * @return {@code 1}
     */
    private int resetPrompts(CommandContext<FabricClientCommandSource> context) {
        QtChat.restorePrompts();
        ConfigManager.save(FEATURES);
        QtChat.info("Tips you hid will show again when they apply.");
        return 1;
    }

    /**
     * Routes incoming game messages to either Action Bar handlers or regular chat modifiers.
     *
     * @param message the incoming chat or Action Bar component
     * @param overlay {@code true} if the message is an Action Bar overlay, otherwise {@code false}
     * @return the resulting chat component after active feature modifications
     */
    private Component handleGameMessage(Component message, boolean overlay) {
        if (overlay) {
            FEATURES.dispatchActionBarMessage(message);
            return message;
        }
        GameData.shared().chat().receive(message, Recorder.now(), false);
        return FEATURES.dispatchModifyGameMessage(message);
    }

    /**
     * Schedules the GUI editor, where the on-screen elements are moved and resized, to open on the
     * next client tick.
     *
     * @param context the active command execution context
     * @return {@code 1} indicating successful command execution
     */
    private int openHudEditor(CommandContext<FabricClientCommandSource> context) {
        Minecraft client = Minecraft.getInstance();
        HudEditScreen editor = new HudEditScreen(null);
        client.execute(() -> client.setScreenAndShow(editor));
        return 1;
    }

    /**
     * Schedules the main QTUtils configuration screen to open on the next client tick.
     *
     * @param context the active command execution context
     * @return {@code 1} indicating successful command execution
     */
    private int openConfigScreen(CommandContext<FabricClientCommandSource> context) {
        Minecraft client = Minecraft.getInstance();
        QTUtilsConfigScreen configScreen = new QTUtilsConfigScreen(null);
        client.execute(() -> client.setScreenAndShow(configScreen));
        return 1;
    }
}