package com.qtutils.client.gui;

import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * The top of the About page: the mod's name in large letters and its description under it, both
 * centered.
 */
final class AboutTitleRow extends Row {

    private static final float TITLE_SCALE = 3f;
    private static final int TOP_PAD = 16;
    private static final int TITLE_GAP = 14;
    private static final int BOTTOM_PAD = 20;
    private static final int MAX_TEXT_WIDTH = 300;

    private final String title;
    private final String description;
    private List<FormattedCharSequence> lines = List.of();

    /**
     * Creates the row.
     *
     * @param ui          the shared window state
     * @param title       the mod's name
     * @param description what the mod is
     */
    AboutTitleRow(UiContext ui, String title, String description) {
        super(ui);
        this.title = title;
        this.description = description;
    }

    @Override
    String name() {
        return title;
    }

    @Override
    String description() {
        return description;
    }

    @Override
    int measure(int width) {
        lines = ui.font.split(Component.literal(description), Math.min(width, MAX_TEXT_WIDTH));
        int titleHeight = Math.round(ui.font.lineHeight * TITLE_SCALE);
        return TOP_PAD + titleHeight + TITLE_GAP + lines.size() * (ui.font.lineHeight + 2) + BOTTOM_PAD;
    }

    @Override
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int centerX = bounds.x() + bounds.w() / 2;
        Component heading = Component.literal(title).withStyle(ChatFormatting.BOLD);
        float titleWidth = ui.font.width(heading) * TITLE_SCALE;
        graphics.pose().pushMatrix();
        graphics.pose().translate(centerX - titleWidth / 2f, (float) (bounds.y() + TOP_PAD));
        graphics.pose().scale(TITLE_SCALE, TITLE_SCALE);
        graphics.text(ui.font, heading, 0, 0, ui.color(ThemeColor.TEXT));
        graphics.pose().popMatrix();

        int y = bounds.y() + TOP_PAD + Math.round(ui.font.lineHeight * TITLE_SCALE) + TITLE_GAP;
        for (FormattedCharSequence line : lines) {
            graphics.centeredText(ui.font, line, centerX, y, ui.color(ThemeColor.TEXT_DIM));
            y += ui.font.lineHeight + 2;
        }
    }
}
