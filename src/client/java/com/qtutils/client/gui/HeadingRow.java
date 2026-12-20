package com.qtutils.client.gui;

import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * A bold heading in the accent color that starts a group of settings on a page.
 */
final class HeadingRow extends Row {

    private static final int HEIGHT = 28;

    private final String title;

    /**
     * Creates the row.
     *
     * @param ui    the shared window state
     * @param title the heading
     */
    HeadingRow(UiContext ui, String title) {
        super(ui);
        this.title = title;
    }

    @Override
    String name() {
        return title;
    }

    @Override
    int measure(int width) {
        return HEIGHT;
    }

    @Override
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int y = bounds.y() + bounds.h() - ui.font.lineHeight - 4;
        graphics.text(ui.font, Component.literal(title).withStyle(ChatFormatting.BOLD), bounds.x(), y,
                ui.color(ThemeColor.ACCENT));
    }
}
