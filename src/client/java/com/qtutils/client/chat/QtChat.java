package com.qtutils.client.chat;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

/**
 * The one place QTUtils writes to chat, so every message looks the same. Messages start with
 * {@code [QT]}, where {@code QT} is bold blue and opens the settings when clicked. Text is white, details are gray. A green bold
 * {@code [BUTTON]} runs a command when clicked; a red bold one declines or dismisses.
 *
 * <p>Prompts ask the player to open a menu once, for values the mod cannot read passively. Each
 * prompt has an id; once the player clicks "don't ask again" it is never shown again. The
 * dismissed ids are saved with the config.
 */
public final class QtChat {

    //Color of QT in the prefix
    public static final ChatFormatting PREFIX_COLOR = ChatFormatting.BLUE;
    //Color of buttons that do what a prompt suggests
    public static final ChatFormatting ACCEPT_COLOR = ChatFormatting.DARK_GREEN;
    //Color of buttons that decline or dismiss
    public static final ChatFormatting DECLINE_COLOR = ChatFormatting.DARK_RED;
    //Color of ordinary message text
    public static final ChatFormatting TEXT_COLOR = ChatFormatting.WHITE;
    //Color of secondary detail lines
    public static final ChatFormatting DETAIL_COLOR = ChatFormatting.GRAY;
    //Color of clickable phrases placed inside other players' chat lines
    public static final ChatFormatting HIGHLIGHT_COLOR = ChatFormatting.GREEN;
    //Color of the hover text on those phrases
    public static final ChatFormatting HIGHLIGHT_HOVER_COLOR = ChatFormatting.YELLOW;
    //Command run by a prompt's "don't ask again" button, followed by the prompt id
    public static final String DISMISS_COMMAND = "/qt dontask ";

    private static final String DISMISS_LABEL = "I get it, don't ask again";
    private static final Set<String> DISMISSED = new TreeSet<>();

    private QtChat() {
    }

    /**
     * Builds the {@code [QT] } prefix: white brackets around a bold blue {@code QT} that opens the settings, then a space.
     *
     * @return a new prefix component
     */
    public static MutableComponent prefix() {
        MutableComponent prefix = Component.literal("[").withStyle(TEXT_COLOR);
        prefix.append(Component.literal("QT").withStyle(Style.EMPTY
                .withColor(PREFIX_COLOR)
                .withBold(true)
                .withClickEvent(new ClickEvent.RunCommand("/qt"))
                .withHoverEvent(hoverText("Open QTUtils"))));
        //One space after the bracket so the message never touches it
        prefix.append(Component.literal("] ").withStyle(TEXT_COLOR));
        return prefix;
    }

    /**
     * Builds a prefixed line of white text, ready for more parts such as buttons.
     *
     * @param text the message
     * @return the line
     */
    public static MutableComponent line(String text) {
        return prefix().append(Component.literal(text).withStyle(TEXT_COLOR));
    }

    /**
     * Shows a prefixed white message.
     *
     * @param text the message
     */
    public static void info(String text) {
        send(line(text));
    }

    /**
     * Shows a prefixed gray detail line, for debug output and secondary information.
     *
     * @param text the detail
     */
    public static void detail(String text) {
        send(prefix().append(Component.literal(text).withStyle(DETAIL_COLOR)));
    }

    /**
     * Shows a prefixed white message with extra text when the mouse is over it.
     *
     * @param text  the message
     * @param hover the text shown on hover
     */
    public static void info(String text, String hover) {
        MutableComponent body = Component.literal(text);
        body.setStyle(Style.EMPTY.withColor(TEXT_COLOR).withHoverEvent(hoverText(hover)));
        send(prefix().append(body));
    }

    /**
     * Builds a green bold {@code [LABEL]} button that runs a command when clicked.
     *
     * @param label   the button text, without brackets
     * @param command the command to run, with its leading slash
     * @param hover   the text shown on hover
     * @return the button
     */
    public static MutableComponent accept(String label, String command, String hover) {
        return button(label, command, hover, ACCEPT_COLOR);
    }

    /**
     * Builds a red bold {@code [LABEL]} button that runs a command when clicked.
     *
     * @param label   the button text, without brackets
     * @param command the command to run, with its leading slash
     * @param hover   the text shown on hover
     * @return the button
     */
    public static MutableComponent decline(String label, String command, String hover) {
        return button(label, command, hover, DECLINE_COLOR);
    }

    /**
     * Shows a prefixed line of text followed by one green button.
     *
     * @param message the message
     * @param label   the button text, without brackets
     * @param command the command the button runs, with its leading slash
     * @param hover   the text shown on hover
     * @return {@code true} if the line was shown
     */
    public static boolean action(String message, String label, String command, String hover) {
        MutableComponent line = line(message + " ");
        line.append(accept(label, command, hover));
        return send(line);
    }

    /**
     * Builds a clickable phrase to place inside a chat line that is not ours, such as another
     * player's message. Clicking runs the command.
     *
     * @param text    the phrase, shown as it was
     * @param command the command to run, with its leading slash
     * @param hover   the text shown on hover
     * @return the phrase, colored and clickable
     */
    public static MutableComponent clickable(String text, String command, String hover) {
        MutableComponent phrase = Component.literal(text);
        phrase.setStyle(Style.EMPTY
                .withColor(HIGHLIGHT_COLOR)
                .withHoverEvent(new HoverEvent.ShowText(
                        Component.literal(hover).withStyle(HIGHLIGHT_HOVER_COLOR)))
                .withClickEvent(new ClickEvent.RunCommand(command)));
        return phrase;
    }

    /**
     * Shows a help line: the command in green, which puts it in the chat box when clicked, then
     * what it does.
     *
     * @param command     the command, with its slash
     * @param description what it does
     */
    public static void commandHelp(String command, String description) {
        MutableComponent name = Component.literal(command);
        name.setStyle(Style.EMPTY
                .withColor(ACCEPT_COLOR)
                .withClickEvent(new ClickEvent.SuggestCommand(command))
                .withHoverEvent(hoverText("Click to put " + command + " in the chat box")));
        MutableComponent help = prefix().append(name);
        help.append(Component.literal(" - " + description).withStyle(TEXT_COLOR));
        send(help);
    }

    /**
     * Asks a yes or no question, with a green {@code [YES]} and a red {@code [NO]} button.
     *
     * @param question   the question
     * @param yesCommand the command the yes button runs, with its leading slash
     * @param yesHover   what yes does, shown on hover
     * @param noCommand  the command the no button runs, with its leading slash
     * @param noHover    what no does, shown on hover
     * @return {@code true} if the question was shown
     */
    public static boolean question(String question, String yesCommand, String yesHover,
                                   String noCommand, String noHover) {
        MutableComponent line = line(question + " ");
        line.append(accept("YES", yesCommand, yesHover));
        line.append(decline("NO", noCommand, noHover));
        return send(line);
    }

    /**
     * Asks the player to open a menu, unless they asked not to be asked about it again. The line
     * ends with a green button that runs the command and a red "don't ask again" button.
     *
     * @param id      a stable id for the prompt, letters, digits and underscores only
     * @param message what the mod needs and why, in one or two short sentences
     * @param label   the green button's text, without brackets
     * @param command the command the green button runs, with its leading slash
     * @param hover   the text shown on the green button
     * @return {@code true} if the prompt was shown
     */
    public static boolean prompt(String id, String message, String label, String command, String hover) {
        if (DISMISSED.contains(id)) return false;
        MutableComponent line = line(message + " ");
        line.append(accept(label, command, hover));
        line.append(decline(DISMISS_LABEL, DISMISS_COMMAND + id, "Stop showing this prompt"));
        return send(line);
    }

    /**
     * Shows a tip once ever: the line ends with a green button, and the tip is marked as seen as
     * soon as it is shown. Save the config afterwards so it stays seen.
     *
     * @param id      a stable id for the tip, letters, digits and underscores only
     * @param message the tip
     * @param label   the green button's text, without brackets
     * @param command the command the button runs, with its leading slash
     * @param hover   the text shown on the button
     * @return {@code true} if the tip was shown and now needs saving
     */
    public static boolean tipOnce(String id, String message, String label, String command, String hover) {
        if (DISMISSED.contains(id)) return false;
        if (!action(message, label, command, hover)) return false;
        DISMISSED.add(id);
        return true;
    }

    /**
     * Stops a prompt from being shown again.
     *
     * @param id the prompt id
     * @return {@code true} if it was not dismissed before
     */
    public static boolean dismiss(String id) {
        return DISMISSED.add(id);
    }

    //Lets every dismissed prompt be shown again
    public static void restorePrompts() {
        DISMISSED.clear();
    }

    /**
     * Returns the ids of the dismissed prompts, for saving.
     *
     * @return the ids, sorted
     */
    public static Collection<String> dismissedPrompts() {
        return Collections.unmodifiableSet(DISMISSED);
    }

    /**
     * Restores the dismissed prompts read from the config.
     *
     * @param ids the saved ids
     */
    public static void loadDismissedPrompts(Collection<String> ids) {
        DISMISSED.clear();
        DISMISSED.addAll(ids);
    }

    /**
     * Shows a line in the local chat only. Nothing is sent to the server.
     *
     * @param message the line
     * @return {@code true} if a player was there to show it to
     */
    public static boolean send(Component message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;
        player.sendSystemMessage(message);
        return true;
    }

    /**
     * Builds a bold bracketed button in the given color.
     *
     * @param label   the button text, without brackets
     * @param command the command to run, with its leading slash
     * @param hover   the text shown on hover
     * @param color   the button color
     * @return the button
     */
    private static MutableComponent button(String label, String command, String hover, ChatFormatting color) {
        MutableComponent button = Component.literal("[" + label + "]");
        button.setStyle(Style.EMPTY
                .withColor(color)
                .withBold(true)
                .withClickEvent(new ClickEvent.RunCommand(command))
                .withHoverEvent(hoverText(hover)));
        return button;
    }

    /**
     * Builds a hover event showing white text.
     *
     * @param text the text
     * @return the hover event
     */
    private static HoverEvent hoverText(String text) {
        return new HoverEvent.ShowText(Component.literal(text).withStyle(TEXT_COLOR));
    }
}
