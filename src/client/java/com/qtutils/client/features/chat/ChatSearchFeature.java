package com.qtutils.client.features.chat;

import com.mojang.blaze3d.platform.InputConstants;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.features.chat.search.ChatFilter;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;

/**
 * A search box for the open chat window, opened with Ctrl+F. Only the drawn lines are filtered:
 * the messages the chat window keeps are never touched, so closing the chat brings everything back.
 */
public class ChatSearchFeature extends Feature {

    private static final int BOX_WIDTH = 150;
    private static final int BOX_HEIGHT = 14;
    //Distance from the bottom of the screen, just above the chat input
    private static final int BOX_BOTTOM = 30;
    private static final int MAX_QUERY = 64;

    private static final ChatFilter FILTER = new ChatFilter();

    //The chat screen the box is open on, null while closed
    private Screen openScreen;
    private EditBox box;

    /**
     * Creates the feature and watches for chat screens.
     */
    public ChatSearchFeature() {
        super("Chat Search",
                "Press Ctrl+F in chat to show only the messages containing what you type.",
                Category.CHAT,
                false);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof ChatScreen) watch(screen);
        });
    }

    /**
     * Called for every message about to be drawn in the chat window.
     *
     * @param message the message
     * @return {@code false} if the search hides it
     */
    public static boolean shows(GuiMessage message) {
        return FILTER.matches(message.content().getString());
    }

    @Override
    protected void onDisable() {
        if (openScreen != null) Screens.getWidgets(openScreen).remove(box);
        close();
    }

    private void watch(Screen screen) {
        ScreenKeyboardEvents.allowKeyPress(screen).register(this::onKey);
        ScreenEvents.remove(screen).register(closed -> {
            if (closed == openScreen) close();
        });
        //A window resize rebuilds the screen, so an open box is put back with its text
        if (screen == openScreen) open(screen, box.getValue());
    }

    /**
     * Opens the box on Ctrl+F, and keeps the keys typed into it away from the chat screen, which
     * would otherwise send the message on Enter or step through sent lines on the arrows.
     *
     * @param screen the chat screen
     * @param event  the key press
     * @return {@code false} if the chat screen should not get the key
     */
    private boolean onKey(Screen screen, KeyEvent event) {
        if (!isEnabled()) return true;
        if (event.key() == InputConstants.KEY_F && event.hasControlDownWithQuirk() && !event.hasAltDown()) {
            if (screen == openScreen) screen.setFocused(box);
            else open(screen, "");
            return false;
        }
        if (screen != openScreen || screen.getFocused() != box) return true;
        //Escape closes the chat and the page keys scroll it, the same as without the box
        if (event.isEscape() || event.key() == InputConstants.KEY_PAGEUP
                || event.key() == InputConstants.KEY_PAGEDOWN) return true;
        box.keyPressed(event);
        return false;
    }

    private void open(Screen screen, String text) {
        for (AbstractWidget widget : Screens.getWidgets(screen)) {
            //Minecraft keeps the chat input focused for good; let the focus move to the box
            if (widget instanceof EditBox input) input.setCanLoseFocus(true);
        }
        Component label = Component.literal("Search chat");
        box = new EditBox(Screens.getFont(screen), screen.width - BOX_WIDTH - 4, screen.height - BOX_BOTTOM,
                BOX_WIDTH, BOX_HEIGHT, label);
        box.setMaxLength(MAX_QUERY);
        box.setHint(label);
        box.setValue(text);
        box.setResponder(this::search);
        Screens.getWidgets(screen).add(box);
        screen.setFocused(box);
        openScreen = screen;
    }

    private void close() {
        openScreen = null;
        box = null;
        search("");
    }

    private void search(String text) {
        if (FILTER.set(text)) Minecraft.getInstance().gui.hud.getChat().rescaleChat();
    }
}
