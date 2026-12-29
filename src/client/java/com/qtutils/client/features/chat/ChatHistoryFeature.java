package com.qtutils.client.features.chat;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.serialization.JsonOps;
import com.qtutils.client.QTUtilsClient;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.ConfigManager;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.HeadingSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;
import com.qtutils.client.features.chat.history.CarryOver;
import com.qtutils.client.features.chat.history.ChatLogRecord;
import com.qtutils.client.features.chat.history.ChatLogStore;
import com.qtutils.client.features.chat.history.SentFilter;
import com.qtutils.client.features.chat.history.ServerKey;
import com.qtutils.client.mixin.ChatComponentAccessor;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.RegistryOps;

import java.nio.file.Path;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Keeps far more chat than Minecraft's 100 lines, and keeps it between sessions. Every message the
 * chat window shows is saved, per server, in a daily compressed log; messages another mod removed
 * are saved too, marked hidden, and never shown again. When the player joins a server again, the
 * newest saved messages are put back in the chat window, as they were shown, and the lines the
 * player sent are put back in the up-arrow history.
 *
 * <p>Restored lines are put straight into the chat window and never go through the message events,
 * so other mods and QTUtils' own trackers do not see them a second time.
 */
public class ChatHistoryFeature extends Feature {

    //The heading of the chat pages in the settings window
    static final String SUBGROUP = "Chat";

    private static final int VANILLA_LIMIT = 100;
    private static final int MAX_SENT_RESTORED = 2000;
    //Ticks between writes to the disk (20 ticks = 1 s)
    private static final int FLUSH_TICKS = 40;
    //Ticks to wait with a player in the world before putting the history back
    private static final int RESTORE_SETTLE_TICKS = 10;
    //Restored lines are given this age so they do not flash and fade away
    private static final int OLD_AGE_TICKS = 1_000_000;
    //How long (ms) after the server asks to set the connection up again a new connection counts as the one that follows
    private static final long CARRY_WINDOW_MS = 60_000L;
    private static final String MOD_LINE_PREFIX = "[QT] ";
    private static final String TIP_ID = "chat_history";
    private static final String DIVIDER_TEXT = "---- restored from your last session ----";

    private final IntSetting historyLines;
    private final BooleanSetting saveHidden;
    private final BooleanSetting restoreSent;

    private final CarryOver carryOver = new CarryOver(CARRY_WINDOW_MS);
    private final Path root = FabricLoader.getInstance().getGameDir().resolve("qtutils-chat");
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "QTUtils-chat-history");
        thread.setDaemon(true);
        return thread;
    });

    private ClientPacketListener lastConnection;
    private boolean sessionStarted;
    private volatile ChatLogStore store;
    private volatile Restore pending;
    private int settleTicks;
    private int flushTicks;
    private String lastSent = "";

    /**
     * What was read from the disk for a join, waiting to be put into the chat window.
     *
     * @param connection the connection it belongs to
     * @param visible    the messages to show, oldest first
     * @param sent       the lines the player sent, oldest first
     */
    private record Restore(ClientPacketListener connection, List<ChatLogRecord> visible,
                           List<ChatLogRecord> sent) {
    }

    /**
     * Creates the feature, its settings and the hook for removed messages.
     */
    public ChatHistoryFeature() {
        super("Chat History",
                "Keeps more chat and brings it back when you rejoin a server.",
                Category.GENERAL,
                false);
        this.historyLines = registerSetting(new IntSetting(
                "History Lines", "",
                5000, 100, 20000, 100, " lines"));
        this.saveHidden = registerSetting(new BooleanSetting(
                "Save Hidden Messages",
                "Also saves messages other mods hide. They still don't show in chat.",
                false));
        this.restoreSent = registerSetting(new BooleanSetting(
                "Restore Sent Messages",
                "Brings back what you typed, for the up arrow.",
                false));
        registerSetting(new HeadingSetting("Search"));
        BooleanSetting searchOn = registerSetting(new BooleanSetting(
                "Chat Search",
                "Press Ctrl+F in chat to search it.",
                false).formerFeature("chat_search"));
        registerHudWidget(new ChatSearch(guard(), () -> isEnabled() && searchOn.getValue()).place(), searchOn);
        ChatHistoryHooks.bind(this);
        ClientReceiveMessageEvents.GAME_CANCELED.register((message, overlay) -> guard().run(() -> onHidden(message, overlay)));
    }

    @Override
    public String getSubgroup() {
        return SUBGROUP;
    }

    /**
     * Returns how many messages and wrapped lines the chat window may keep.
     *
     * @return the History Lines setting
     */
    int historyLines() {
        return historyLines.getValue();
    }

    /**
     * Called when the server asks the game to set the connection up again, which is how the
     * proxy moves a player to another server. The chat window is kept through it.
     */
    void onReconfiguration() {
        carryOver.note(System.currentTimeMillis());
    }

    /**
     * Returns how many sent lines the up-arrow history may keep.
     *
     * @return the larger of Minecraft's limit and the History Lines setting, up to 2000
     */
    int sentLines() {
        return Math.max(VANILLA_LIMIT, Math.min(MAX_SENT_RESTORED, historyLines.getValue()));
    }

    /**
     * Closes the log when the feature is turned off, so nothing is saved while it is off.
     */
    @Override
    protected void onDisable() {
        closeStore();
        sessionStarted = false;
        pending = null;
    }

    /**
     * Starts the log for a new connection, puts the history back once the player is in the world
     * and writes the log to the disk every couple of seconds.
     *
     * @param client the client
     */
    @Override
    public void onClientTick(Minecraft client) {
        ClientPacketListener connection = client.getConnection();
        if (connection != lastConnection) {
            lastConnection = connection;
            closeStore();
            pending = null;
            sessionStarted = false;
            settleTicks = 0;
            if (connection != null) {
                //A server switch keeps the chat window, so the history is already in it
                boolean carried = carryOver.consume(System.currentTimeMillis());
                startSession(connection, !carried);
            }
        } else if (connection != null && !sessionStarted) {
            //Turned on while already connected: save from now on, nothing to restore
            startSession(connection, false);
        }

        Restore ready = pending;
        if (ready != null) {
            if (ready.connection() != connection) {
                pending = null;
            } else if (client.level != null && client.player != null && ++settleTicks >= RESTORE_SETTLE_TICKS) {
                pending = null;
                restore(client, ready);
            }
        }

        ChatLogStore current = store;
        if (current != null && ++flushTicks >= FLUSH_TICKS) {
            flushTicks = 0;
            current.flush();
        }
    }

    /**
     * Flushes and closes the log when the game closes.
     */
    @Override
    public void onShutdown() {
        closeStore();
        worker.shutdown();
    }

    /**
     * Adds {@code /qt clearchat}, which deletes the saved history after asking.
     *
     * @param dispatcher the client command dispatcher
     */
    @Override
    public void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        for (String root : new String[]{"qt", "qtutils"}) {
            LiteralArgumentBuilder<FabricClientCommandSource> confirm = ClientCommands.literal("confirm");
            confirm.executes(this::executeClearConfirmed);
            LiteralArgumentBuilder<FabricClientCommandSource> keep = ClientCommands.literal("keep");
            keep.executes(context -> {
                QtChat.info("Your chat history was kept.");
                return 1;
            });
            LiteralArgumentBuilder<FabricClientCommandSource> clear = ClientCommands.literal("clearchat");
            clear.executes(this::executeClear);
            clear.then(confirm);
            clear.then(keep);
            dispatcher.register(ClientCommands.literal(root).then(clear));
        }
    }

    /**
     * Lists the command for {@code /qt help}.
     *
     * @return the command and what it does
     */
    @Override
    public Map<String, String> getCommandHelp() {
        return Map.of("/qt clearchat", "Delete the saved chat history of every server");
    }

    /**
     * Saves a message the chat window is about to keep. Lines the mod wrote itself are left out,
     * since they hold buttons that only make sense at the moment they were shown.
     *
     * @param message the message
     */
    void onMessageStored(GuiMessage message) {
        ChatLogStore current = store;
        if (current == null) return;
        Component content = message.content();
        String text = content.getString();
        if (message.source() == GuiMessageSource.SYSTEM_CLIENT && text.startsWith(MOD_LINE_PREFIX)) return;
        current.append(new ChatLogRecord(System.currentTimeMillis(), ChatLogRecord.Kind.VISIBLE, text, toJson(content)));
    }

    /**
     * Saves a line the player typed, message or command, so the up-arrow history can come back in
     * the order it was typed. Commands that carry a password, such as logins, are never saved.
     *
     * @param text the line, with a leading slash for a command
     */
    void onSent(String text) {
        ChatLogStore current = store;
        if (current == null || !restoreSent.getValue()) return;
        if (!SentFilter.shouldSave(text) || text.equals(lastSent)) return;
        lastSent = text;
        current.append(new ChatLogRecord(System.currentTimeMillis(), ChatLogRecord.Kind.SENT, text, ""));
    }

    /**
     * Saves a message another mod removed, marked hidden.
     *
     * @param message the removed message
     * @param overlay {@code true} for an action bar message, which is not saved
     */
    private void onHidden(Component message, boolean overlay) {
        ChatLogStore current = store;
        if (current == null || overlay || !isEnabled() || !saveHidden.getValue()) return;
        current.append(new ChatLogRecord(System.currentTimeMillis(), ChatLogRecord.Kind.HIDDEN,
                message.getString(), toJson(message)));
    }

    /**
     * Opens the log for a server and reads its history in the background. Singleplayer worlds are
     * not saved.
     *
     * @param connection the new connection
     * @param restore    {@code true} to put the saved history back
     */
    private void startSession(ClientPacketListener connection, boolean restore) {
        sessionStarted = true;
        ServerData data = connection.getServerData();
        if (data == null || data.ip == null) return;
        ChatLogStore opened = new ChatLogStore(root.resolve(ServerKey.of(data.ip)),
                System::currentTimeMillis, ZoneId.systemDefault());
        store = opened;
        long startedAt = System.currentTimeMillis();
        int lines = historyLines.getValue();
        int sentCount = restoreSent.getValue() ? sentLines() : 0;
        worker.execute(() -> {
            opened.compressFinishedDays();
            if (!restore) return;
            List<ChatLogRecord> visible = before(opened.readTail(lines, EnumSet.of(ChatLogRecord.Kind.VISIBLE)), startedAt);
            List<ChatLogRecord> sent = sentCount == 0 ? List.of()
                    : before(opened.readTail(sentCount, EnumSet.of(ChatLogRecord.Kind.SENT)), startedAt);
            if (store == opened) pending = new Restore(connection, visible, sent);
        });
    }

    /**
     * Drops records saved after the join started, so this session's own messages are not restored
     * a second time.
     *
     * @param records the records
     * @param limit   the time the join started
     * @return the older records
     */
    private static List<ChatLogRecord> before(List<ChatLogRecord> records, long limit) {
        List<ChatLogRecord> older = new ArrayList<>(records.size());
        for (ChatLogRecord record : records) {
            if (record.time() < limit) older.add(record);
        }
        return older;
    }

    /**
     * Puts the saved messages behind the ones already in the chat window, then the sent lines in
     * the up-arrow history. Runs on the game thread.
     *
     * @param client the client
     * @param ready  what was read from the disk
     */
    private void restore(Minecraft client, Restore ready) {
        ChatComponent chat = client.gui.hud.getChat();
        HolderLookup.Provider registries = ready.connection().registryAccess();
        int oldTick = client.gui.hud.getGuiTicks() - OLD_AGE_TICKS;
        if (!ready.visible().isEmpty()) {
            //The chat window keeps its messages newest first, so older ones go on the end
            List<GuiMessage> all = ((ChatComponentAccessor) chat).qtutils$getAllMessages();
            MutableComponent divider = Component.literal(DIVIDER_TEXT).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC);
            all.add(new GuiMessage(oldTick, divider, null, GuiMessageSource.SYSTEM_CLIENT, null));
            List<ChatLogRecord> visible = ready.visible();
            for (int i = visible.size() - 1; i >= 0; i--) {
                ChatLogRecord record = visible.get(i);
                Component content = withoutCommandClicks(fromJson(record.json(), registries, record.text()));
                all.add(new GuiMessage(oldTick, content, null, GuiMessageSource.SYSTEM_SERVER, null));
            }
            chat.rescaleChat();
        }
        restoreSentLines(chat.getRecentChat(), ready.sent());
        if (QtChat.tipOnce(TIP_ID,
                "QTUtils now keeps your chat history between sessions. It is saved on this computer only; delete it any time with /qt clearchat.",
                "Open /qt", "/qt", "Open the QTUtils settings")) {
            ConfigManager.save(QTUtilsClient.FEATURES);
        }
    }

    /**
     * Rebuilds the up-arrow history. The saved lines come back in the order they were typed. Lines
     * Minecraft kept itself, which are its last 50 commands, stay in front when the log does not
     * hold them, because they are older than anything saved.
     *
     * @param history the chat window's own up-arrow list, changed in place
     * @param saved   the saved lines, oldest first
     */
    private void restoreSentLines(List<String> history, List<ChatLogRecord> saved) {
        if (saved.isEmpty()) return;
        Set<String> savedText = new HashSet<>();
        for (ChatLogRecord record : saved) savedText.add(record.text());
        List<String> merged = new ArrayList<>();
        for (String own : history) {
            if (!savedText.contains(own)) merged.add(own);
        }
        for (ChatLogRecord record : saved) merged.add(record.text());
        int excess = merged.size() - sentLines();
        if (excess > 0) merged = new ArrayList<>(merged.subList(excess, merged.size()));
        history.clear();
        history.addAll(merged);
    }

    /**
     * Turns a message into JSON that keeps its colors, hover text and click events.
     *
     * @param message the message
     * @return the JSON, or an empty string if it could not be written, in which case only the
     *         plain text is saved
     */
    private String toJson(Component message) {
        ClientPacketListener connection = lastConnection;
        if (connection == null) return "";
        try {
            RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, connection.registryAccess());
            Optional<JsonElement> json = ComponentSerialization.CODEC.encodeStart(ops, message).result();
            return json.map(JsonElement::toString).orElse("");
        } catch (RuntimeException e) {
            return "";
        }
    }

    /**
     * Builds a message back from saved JSON.
     *
     * @param json       the saved JSON, possibly empty
     * @param registries the registries of the current connection
     * @param text       the plain text, used when the JSON is missing or no longer reads
     * @return the message
     */
    private static Component fromJson(String json, HolderLookup.Provider registries, String text) {
        if (!json.isEmpty()) {
            try {
                RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registries);
                Optional<Component> parsed = ComponentSerialization.CODEC.parse(ops, JsonParser.parseString(json)).result();
                if (parsed.isPresent()) return parsed.get();
            } catch (RuntimeException e) {
                //Falls back to the plain text below
            }
        }
        return Component.literal(text);
    }

    /**
     * Copies a message without the click events that run a command, so an old clickable button
     * from a previous session cannot run anything. Colors, hover text and the text stay.
     *
     * @param message the message
     * @return the copy
     */
    private static Component withoutCommandClicks(Component message) {
        Style style = message.getStyle();
        if (style.getClickEvent() instanceof ClickEvent.RunCommand) style = style.withClickEvent(null);
        MutableComponent copy = MutableComponent.create(message.getContents()).setStyle(style);
        for (Component sibling : message.getSiblings()) {
            copy.append(withoutCommandClicks(sibling));
        }
        return copy;
    }

    private void closeStore() {
        ChatLogStore current = store;
        store = null;
        if (current != null) current.close();
    }

    /**
     * Asks before deleting the history.
     *
     * @param context the command context
     * @return {@code 1}
     */
    private int executeClear(CommandContext<FabricClientCommandSource> context) {
        QtChat.question("Delete the saved chat history of every server? Chat now on screen is not touched.",
                "/qt clearchat confirm", "Delete the saved history for good",
                "/qt clearchat keep", "Keep it");
        return 1;
    }

    /**
     * Deletes the saved history of every server.
     *
     * @param context the command context
     * @return {@code 1}
     */
    private int executeClearConfirmed(CommandContext<FabricClientCommandSource> context) {
        closeStore();
        sessionStarted = false;
        //Deleted on the worker, after anything it is still writing or compressing, then reported on the game thread
        worker.execute(() -> {
            boolean gone = ChatLogStore.deleteTree(root);
            Minecraft.getInstance().execute(() ->
                    QtChat.info(gone ? "Saved chat history deleted." : "Could not delete all of the saved history."));
        });
        return 1;
    }
}
