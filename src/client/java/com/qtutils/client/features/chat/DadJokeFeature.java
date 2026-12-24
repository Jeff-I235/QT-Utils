package com.qtutils.client.features.chat;

import com.qtutils.client.chat.QtChat;
import com.qtutils.client.chat.ServerChat;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.IntSetting;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DadJokeFeature extends Feature {

    //How long a highlighted reply stays valid, and how many are kept
    private static final long OFFER_MS = 60_000L;
    private static final int MAX_OFFERS = 20;

    private static final List<String> IGNORED_PREFIXES = List.of(
            "[NPC]", "[BOSS]", "[Bazaar]", "[Auction]",
            "From ", "To ", "Co-op > ", "Officer > "
    );

    private static final Pattern IM_END_PATTERN =
            Pattern.compile("(?i)\\b(?:i'm|im|i\\s+am)\\s+([a-z0-9_'-]+)[.!?]*$");

    private static final Pattern SENDER_PATTERN = Pattern.compile(
            "^(?:.+?\\s+)?([A-Za-z0-9_]{3,16})(?:\\s+\\[[^\\]]+\\])?:\\s+(.+)$"
    );

    private final IntSetting replyDelaySetting;
    //The greetings the highlighted replies send, by command, and when each was offered
    private final Map<String, Long> offers = new LinkedHashMap<>();

    private String pendingChannel = null;
    private String pendingFollowUp = null;
    private int ticksRemaining = 0;

    /**
     * Initializes the Dad Joke Responder feature and registers its reply delay sub-setting.
     */
    public DadJokeFeature() {
        super(
                "Dad Joke Responder",
                "Highlights 'I'm <word>' in chat with a clickable reply.",
                Category.GENERAL,
                false
        );
        //The reply link sends two messages for one click
        markAyor();

        IntSetting delaySetting = new IntSetting(
                "Reply Delay",
                "The wait between the two parts of the reply.",
                25,
                5,
                100,
                5,
                " ticks"
        ).showSeconds();
        this.replyDelaySetting = registerSetting(delaySetting);
    }

    /**
     * Marks this feature as an easter egg: its settings page appears only after the Konami Code is
     * entered in the settings window.
     *
     * @return {@code true}
     */
    @Override
    public boolean isSecret() {
        return true;
    }

    /**
     * Clears any queued follow-up message and resets the delay timer when disabled.
     */
    @Override
    protected void onDisable() {
        pendingChannel = null;
        pendingFollowUp = null;
        ticksRemaining = 0;
        offers.clear();
    }

    /**
     * Watches for the greeting a highlighted reply sends. When the game sends it, the {@code I'm <username>}
     * follow-up is queued. The click itself runs the ordinary chat command, so nothing is registered.
     *
     * @param command the command without its slash
     */
    @Override
    public void onCommandSent(String command) {
        String key = command.startsWith("/") ? command.substring(1).trim() : command.trim();
        Long offeredAt = offers.remove(key.toLowerCase(Locale.ROOT));
        if (offeredAt == null || nowMillis() - offeredAt > OFFER_MS) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;

        pendingChannel = key.substring(0, key.indexOf(' ')).toLowerCase(Locale.ROOT);
        pendingFollowUp = "I'm " + client.player.getName().getString();
        ticksRemaining = replyDelaySetting.getValue();
    }

    private static long nowMillis() {
        return System.nanoTime() / 1_000_000L;
    }

    /**
     * Decrements the delay counter each client tick and dispatches the queued follow-up message once elapsed.
     *
     * @param client the active Minecraft client instance
     */
    @Override
    public void onClientTick(Minecraft client) {
        if (pendingFollowUp == null || pendingChannel == null) return;

        ticksRemaining--;
        if (ticksRemaining <= 0) {
            String fullCommand = pendingChannel + " " + pendingFollowUp;
            pendingChannel = null;
            pendingFollowUp = null;

            ServerChat.sendCommand(fullCommand);
        }
    }

    /**
     * Inspects incoming player chat messages and highlights trailing {@code I'm <word>} phrases with a clickable reply action.
     *
     * @param original the incoming game chat component
     * @return the modified component with a green clickable highlight, or {@code original} if no match applies
     */
    @Override
    public Component onModifyGameMessage(Component original) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return original;

        String raw = ChatFormatting.stripFormatting(original.getString());
        if (raw == null || raw.isEmpty() || isIgnoredMessage(raw)) {
            return original;
        }

        Matcher senderMatcher = SENDER_PATTERN.matcher(raw);
        if (!senderMatcher.matches()) return original;

        String sender = senderMatcher.group(1);
        String body = senderMatcher.group(2);
        String selfName = client.player.getName().getString();
        if (sender.equalsIgnoreCase(selfName)) return original;

        Matcher imMatcher = IM_END_PATTERN.matcher(body);
        if (!imMatcher.find()) return original;

        String channel = detectChannel(raw);
        String matchedPhrase = imMatcher.group(0);
        String targetWord = imMatcher.group(1);

        String preview = "Hi " + targetWord + " ... I'm " + selfName;
        String hoverLabel = "Click to say (/" + channel + "): " + preview;
        String greeting = channel + " Hi " + targetWord;
        String clickCommand = "/" + greeting;
        offer(greeting);

        MutableComponent result = stripTrailingChars(original, matchedPhrase.length());
        result.append(QtChat.clickable(matchedPhrase, clickCommand, hoverLabel));
        return result;
    }

    //Remembers a greeting a link was just made for, dropping the old ones
    private void offer(String greeting) {
        long now = nowMillis();
        offers.put(greeting.toLowerCase(Locale.ROOT), now);
        Iterator<Long> times = offers.values().iterator();
        while (times.hasNext()) {
            if (now - times.next() > OFFER_MS || offers.size() > MAX_OFFERS) times.remove();
        }
    }

    /**
     * Checks whether a stripped chat line belongs to an NPC, system announcement, direct message, or unsupported channel.
     *
     * @param raw the formatting-stripped chat message string
     * @return {@code true} if the message should be skipped, otherwise {@code false}
     */
    private boolean isIgnoredMessage(String raw) {
        if (!raw.contains(": ")) {
            return true;
        }
        for (String prefix : IGNORED_PREFIXES) {
            if (raw.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Determines the Hypixel chat channel command corresponding to the incoming message prefix.
     *
     * @param strippedRaw the formatting-stripped chat message string
     * @return {@code "pc"} for party chat, {@code "gc"} for guild chat, or {@code "ac"} for all chat
     */
    private static String detectChannel(String strippedRaw) {
        if (strippedRaw.startsWith("Party > ")) return "pc";
        if (strippedRaw.startsWith("Guild > ")) return "gc";
        return "ac";
    }

    /**
     * Removes a given number of characters from the end of a chat component tree while preserving earlier sibling styles and events.
     *
     * @param original      the source chat component
     * @param charsToRemove the number of trailing characters to trim
     * @return a mutable copy of {@code original} with the trailing characters removed
     */
    private MutableComponent stripTrailingChars(Component original, int charsToRemove) {
        MutableComponent copy = original.copy();
        List<Component> siblings = copy.getSiblings();

        for (int i = siblings.size() - 1; i >= 0 && charsToRemove > 0; i--) {
            Component sib = siblings.get(i);
            String sibStr = sib.getString();
            int sibLength = sibStr.length();

            if (sibLength <= charsToRemove) {
                charsToRemove -= sibLength;
                siblings.remove(i);
            } else {
                String trimmedText = sibStr.substring(0, sibLength - charsToRemove);
                MutableComponent trimmedSib = Component.literal(trimmedText);
                trimmedSib.setStyle(sib.getStyle());

                siblings.set(i, trimmedSib);
                charsToRemove = 0;
            }
        }

        if (charsToRemove > 0 && copy.getContents() instanceof PlainTextContents.LiteralContents(String text)) {
            int keepLength = Math.max(0, text.length() - charsToRemove);
            String keptText = text.substring(0, keepLength);

            MutableComponent rebuilt = Component.literal(keptText);
            rebuilt.setStyle(copy.getStyle());
            siblings.forEach(rebuilt::append);
            return rebuilt;
        }

        return copy;
    }
}
