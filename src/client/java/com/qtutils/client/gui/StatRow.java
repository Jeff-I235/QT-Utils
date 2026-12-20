package com.qtutils.client.gui;

import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/**
 * A line of figures: a name on the left and its value on the right, or a heading when there is
 * no value.
 */
final class StatRow extends Row {

    private static final int HEIGHT = 20;
    private static final int HEADING_HEIGHT = 28;

    private final String label;
    private final Supplier<String> value;

    /**
     * Creates the row.
     *
     * @param ui    the shared window state
     * @param label the name, or the heading
     * @param value reads the value, {@code null} for a heading
     */
    StatRow(UiContext ui, String label, Supplier<String> value) {
        super(ui);
        this.label = label;
        this.value = value;
    }

    @Override
    String name() {
        return label;
    }

    @Override
    int measure(int width) {
        return value == null ? HEADING_HEIGHT : HEIGHT;
    }

    @Override
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (value == null) {
            int y = bounds.y() + bounds.h() - ui.font.lineHeight - 4;
            graphics.text(ui.font, Component.literal(label).withStyle(ChatFormatting.BOLD), bounds.x(), y,
                    ui.color(ThemeColor.ACCENT));
            return;
        }
        int y = bounds.y() + (bounds.h() - ui.font.lineHeight) / 2;
        graphics.text(ui.font, label, bounds.x(), y, ui.color(ThemeColor.TEXT));
        String text = value.get();
        graphics.text(ui.font, text, bounds.x() + bounds.w() - ui.font.width(text), y, ui.color(ThemeColor.ACCENT));
    }
}
