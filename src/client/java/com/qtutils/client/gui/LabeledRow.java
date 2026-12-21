package com.qtutils.client.gui;

import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.RiskTag;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * A row with a name, a description under it and a control on the right. The description wraps
 * and keeps clear of the control.
 */
abstract class LabeledRow extends Row {

    protected static final int PAD_Y = 7;
    private static final int DESC_GAP = 3;
    private static final int CONTROL_GAP = 16;

    private final String name;
    private final String description;
    private List<FormattedCharSequence> descriptionLines = List.of();

    LabeledRow(UiContext ui, String name, String description) {
        super(ui);
        this.name = name;
        this.description = description == null ? "" : description;
    }

    @Override
    String name() {
        return name;
    }

    @Override
    String description() {
        return description;
    }

    /**
     * Returns how much room the control takes at the right, so the description stays out of it.
     *
     * @return the width in pixels
     */
    protected abstract int controlReserve();

    @Override
    int measure(int width) {
        int wrapWidth = Math.max(60, width - controlReserve() - CONTROL_GAP);
        descriptionLines = description.isEmpty() ? List.of() : ui.font.split(Component.literal(description), wrapWidth);
        int lineHeight = ui.font.lineHeight;
        int height = PAD_Y + lineHeight + PAD_Y + 1;
        if (!descriptionLines.isEmpty()) height += DESC_GAP + descriptionLines.size() * (lineHeight + 1);
        return Math.max(height, PAD_Y + 18 + PAD_Y);
    }

    /**
     * Returns the top of the name line, which the control lines up with.
     *
     * @return the y in content coordinates
     */
    protected int nameTop() {
        return bounds.y() + PAD_Y;
    }

    @Override
    String tooltipAt(double x, double y) {
        return isRisky() && tagArea().contains(x, y) ? RiskTag.TIP : null;
    }

    //The tag after the name
    private Rect tagArea() {
        Component tag = riskTag();
        return RiskTag.area(bounds.x(), ui.font.width(name), ui.font.width(" "), nameTop(), ui.font.width(tag),
                ui.font.lineHeight);
    }

    private static Component riskTag() {
        return Component.literal(RiskTag.TEXT).withStyle(ChatFormatting.BOLD);
    }

    /**
     * Draws the name, the description and the line under the row.
     *
     * @param graphics the graphics
     */
    protected void drawLabel(GuiGraphicsExtractor graphics) {
        graphics.text(ui.font, name, bounds.x(), nameTop(), ui.color(ThemeColor.TEXT));
        if (isRisky()) {
            Rect tag = tagArea();
            graphics.text(ui.font, riskTag(), tag.x(), tag.y(), RiskTag.COLOR);
        }
        int y = nameTop() + ui.font.lineHeight + DESC_GAP;
        for (FormattedCharSequence line : descriptionLines) {
            graphics.text(ui.font, line, bounds.x(), y, ui.color(ThemeColor.TEXT_DIM), false);
            y += ui.font.lineHeight + 1;
        }
        int separator = GuiTheme.withAlpha(ui.color(ThemeColor.BORDER), 0x90);
        graphics.fill(bounds.x(), bounds.bottom() - 1, bounds.right(), bounds.bottom(), separator);
    }
}
