package com.qtutils.client.features.chat;

import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.mixin.ChatComponentAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

/**
 * Copy Messages: a left click on a message in the open chat copies all of it. A click on something that already does
 * something, such as a link, still only does that, unless Ctrl is held.
 */
public final class CopyMessagesFeature extends Feature {

    private static final int LEFT_BUTTON = 0;

    public CopyMessagesFeature() {
        super("Copy Messages", "Left-click a message in chat to copy it. Hold Ctrl for links and other clickable text.", Category.GENERAL, false);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            ScreenMouseEvents.afterMouseClick(screen).register((chat, event, used) -> guard().ask(used, () -> onClick(chat, event, used)));
            //Before the game sees the click, so a link under the mouse is not opened as well
            ScreenMouseEvents.allowMouseClick(screen).register((chat, event) -> !event.hasControlDownWithQuirk() || !guard().test(() -> copy(event)));
        });
    }

    @Override
    public String getSubgroup() {
        return ChatHistoryFeature.SUBGROUP;
    }

    private boolean onClick(Screen screen, MouseButtonEvent event, boolean used) {
        return used || copy(event);
    }

    //Whether there was a message to copy
    private boolean copy(MouseButtonEvent event) {
        if (!isEnabled() || event.button() != LEFT_BUTTON) return false;
        Minecraft client = Minecraft.getInstance();
        String text = messageAt(client, event.x(), event.y());
        if (text == null || text.isEmpty()) return false;
        client.keyboardHandler.setClipboard(text);
        return true;
    }

    //The whole message, also when it takes several lines, without colors
    private static String messageAt(Minecraft client, double x, double y) {
        ChatComponent chat = client.gui.hud.getChat();
        LineFinder finder = new LineFinder(client.font, (float) x, (float) y);
        chat.captureClickableText(finder, client.getWindow().getGuiScaledHeight(), client.gui.hud.getGuiTicks(),
                ChatComponent.DisplayMode.FOREGROUND);
        if (finder.found == null) return null;
        for (GuiMessage.Line line : ((ChatComponentAccessor) chat).qtutils$getLines()) {
            if (line.content() != finder.found) continue;
            String text = ChatFormatting.stripFormatting(line.parent().content().getString());
            return text == null ? null : text.strip();
        }
        return null;
    }

    /**
     * Finds the chat line under the mouse. The chat window hands over each line it shows with the place it draws it, so
     * chat scale, width and scrolling are already in it.
     */
    private static final class LineFinder implements ActiveTextCollector {

        private final Font font;
        private final float x;
        private final float y;
        private Parameters parameters = new Parameters(new Matrix3x2f());
        private FormattedCharSequence found;

        private LineFinder(Font font, float x, float y) {
            this.font = font;
            this.x = x;
            this.y = y;
        }

        @Override
        public Parameters defaultParameters() {
            return parameters;
        }

        @Override
        public void defaultParameters(Parameters changed) {
            parameters = changed;
        }

        @Override
        public void accept(TextAlignment alignment, int left, int top, Parameters at, FormattedCharSequence line) {
            Vector2f mouse = at.pose().invert(new Matrix3x2f()).transformPosition(x, y, new Vector2f());
            if (mouse.y >= top && mouse.y < top + font.lineHeight && mouse.x >= left && mouse.x < left + font.width(line)) found = line;
        }

        @Override
        public void acceptScrolling(Component text, int center, int left, int right, int top, int bottom, Parameters at) {
        }
    }
}
