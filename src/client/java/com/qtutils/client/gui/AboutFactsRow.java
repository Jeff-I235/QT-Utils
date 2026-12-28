package com.qtutils.client.gui;

import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * One line on the About page with the version in the left half and the author in the right half,
 * each centered in its half.
 */
final class AboutFactsRow extends Row {

    private static final int HEIGHT = 20;

    private final String version;
    private final String author;

    /**
     * Creates the row.
     *
     * @param ui      the shared window state
     * @param version the installed version
     * @param author  who made the mod
     */
    AboutFactsRow(UiContext ui, String version, String author) {
        super(ui);
        this.version = version;
        this.author = author;
    }

    @Override
    String name() {
        return "Version " + version + " Author " + author;
    }

    @Override
    int measure(int width) {
        return HEIGHT;
    }

    @Override
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int y = bounds.y() + (bounds.h() - ui.font.lineHeight) / 2;
        int halfWidth = bounds.w() / 2;
        Component left = Component.literal("V. " + version).withStyle(ChatFormatting.BOLD);
        graphics.centeredText(ui.font, left, bounds.x() + halfWidth / 2, y, ui.color(ThemeColor.TEXT));

        Component right = Component.literal("Designed by ").withStyle(ChatFormatting.BOLD)
                .append(Component.literal(author).withColor(ui.color(ThemeColor.ACCENT)));
        graphics.centeredText(ui.font, right, bounds.x() + halfWidth + halfWidth / 2, y, ui.color(ThemeColor.TEXT));
    }
}
