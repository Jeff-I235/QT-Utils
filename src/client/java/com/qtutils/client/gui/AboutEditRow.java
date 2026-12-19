package com.qtutils.client.gui;

import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The GUI editor line on the About page: its name in the left half and a button in the right
 * half, each centered in its half.
 */
final class AboutEditRow extends Row {

    private static final int HEIGHT = 40;
    private static final int BUTTON_WIDTH = 72;
    private static final int BUTTON_HEIGHT = 20;
    private static final String LABEL = "Edit GUI";
    private static final String BUTTON = "Edit";

    private final Runnable action;

    /**
     * Creates the row.
     *
     * @param ui     the shared window state
     * @param action what the button does
     */
    AboutEditRow(UiContext ui, Runnable action) {
        super(ui);
        this.action = action;
    }

    @Override
    String name() {
        return LABEL;
    }

    @Override
    String description() {
        return "Move and resize the on-screen elements. Also opens with /qt gui.";
    }

    @Override
    int measure(int width) {
        return HEIGHT;
    }

    private Rect button() {
        int halfWidth = bounds.w() / 2;
        int centerX = bounds.x() + halfWidth + halfWidth / 2;
        return new Rect(centerX - BUTTON_WIDTH / 2, bounds.y() + (bounds.h() - BUTTON_HEIGHT) / 2, BUTTON_WIDTH, BUTTON_HEIGHT);
    }

    @Override
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int halfWidth = bounds.w() / 2;
        int y = bounds.y() + (bounds.h() - ui.font.lineHeight) / 2;
        graphics.centeredText(ui.font, Component.literal(LABEL).withStyle(ChatFormatting.BOLD),
                bounds.x() + halfWidth / 2, y, ui.color(ThemeColor.TEXT));
        Rect button = button();
        ui.button(graphics, button, BUTTON, button.contains(mouseX, mouseY), true);
    }

    @Override
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0 || !button().contains(event.x(), event.y())) return false;
        action.run();
        return true;
    }
}
