package com.qtutils.client.features.chat;

import com.qtutils.client.featuremanager.core.Guard;
import com.mojang.blaze3d.platform.InputConstants;
import com.qtutils.client.features.chat.search.ChatFilter;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.hud.HudRenderer;
import com.qtutils.client.hud.HudWidget;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;

/**
 * Chat History's search box for the open chat window, opened with Ctrl+F. Only the drawn lines are
 * filtered: the messages the chat window keeps are never touched, so closing the chat brings
 * everything back.
 */
public final class ChatSearch {

    private static final int BOX_WIDTH = 150;
    private static final int BOX_HEIGHT = 14;
    //Right side, just above the chat input at any window size
    private static final double DEFAULT_X = 1.0;
    private static final double DEFAULT_Y = 0.88;
    private static final int MAX_QUERY = 64;
    private static final Component LABEL = Component.literal("Search chat");

    private static final ChatFilter FILTER = new ChatFilter();

    private final BooleanSupplier on;
    private final HudWidget place = new Place();
    //The chat screen the box is open on, null while closed
    private Screen openScreen;
    private EditBox box;
    private final Guard guard;

    /**
     * Creates the search and watches for chat screens.
     *
     * @param guard the guard of the feature it belongs to
     * @param on    whether the player has it switched on
     */
    ChatSearch(Guard guard, BooleanSupplier on) {
        this.guard = guard;
        this.on = on;
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof ChatScreen) guard.run(() -> watch(screen));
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

    //Stands for the box in the GUI editor
    HudWidget place() {
        return place;
    }

    private void watch(Screen screen) {
        ScreenKeyboardEvents.allowKeyPress(screen).register((chat, event) -> guard.ask(true, () -> onKey(chat, event)));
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
        if (!on.getAsBoolean()) return true;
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
        Font font = Screens.getFont(screen);
        Rect bounds = HudRenderer.measure(place, font, screen.width, screen.height);
        box = new EditBox(font, bounds.x(), bounds.y(), bounds.w(), bounds.h(), LABEL);
        box.setMaxLength(MAX_QUERY);
        box.setHint(LABEL);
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

    //Where the box goes. The game draws the real one, so this draws only in the GUI editor
    private final class Place extends HudWidget {

        private static final int BACKGROUND = 0xFF000000;
        private static final int BORDER = 0xFFA0A0A0;
        private static final int HINT = 0xFF707070;

        private Place() {
            super("chat_search", "Chat Search", DEFAULT_X, DEFAULT_Y);
        }

        @Override
        public boolean isShown() {
            return false;
        }

        @Override
        public boolean isSwitchedOn() {
            return on.getAsBoolean();
        }

        @Override
        public boolean onlyMoves() {
            return true;
        }

        @Override
        public Size measure(Font font) {
            return new Size(BOX_WIDTH, BOX_HEIGHT);
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font) {
            graphics.fill(0, 0, BOX_WIDTH, BOX_HEIGHT, BACKGROUND);
            graphics.outline(0, 0, BOX_WIDTH, BOX_HEIGHT, BORDER);
            graphics.text(font, LABEL, 4, (BOX_HEIGHT - font.lineHeight) / 2 + 1, HINT, true);
        }
    }
}
