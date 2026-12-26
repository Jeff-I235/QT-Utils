package com.qtutils.client.hud;

import com.qtutils.client.gui.model.HudAlign;
import com.qtutils.client.gui.model.HudLayout;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.TextContrast;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * An on-screen health bar for a boss: its name in the element's primary color, then a bar filled in
 * its secondary color with the health written across it. The health is white, or black over a
 * fill that is too bright for white. Moved and restyled in the GUI editor like any element. A
 * feature can override both colors, such as with the color of the dragon.
 */
public final class HealthBarWidget extends HudWidget {

    /**
     * What the bar shows.
     *
     * @param name     the boss's name
     * @param fraction how full the bar is, 0 to 1
     * @param value    the text across the bar
     * @param lines    where to draw a line across the bar, each 0 to 1
     * @param notches  where to draw a small notch at the top and bottom of the bar, each 0 to 1
     */
    public record Display(String name, double fraction, String value, List<Double> lines, List<Double> notches) {

        /**
         * A bar without lines or notches.
         *
         * @param name     the boss's name
         * @param fraction how full the bar is, 0 to 1
         * @param value    the text across the bar
         */
        public Display(String name, double fraction, String value) {
            this(name, fraction, value, List.of(), List.of());
        }
    }

    private static final int BAR_WIDTH = 120;
    private static final int BAR_HEIGHT = 11;
    private static final int TRACK = 0xFF1A1A24;
    private static final int EDGE = 0xFF000000;
    private static final int TEXT_ON_TRACK = 0xFFFFFFFF;
    private static final int MARK_ON_TRACK = 0xFF6C6C80;
    //How far a notch reaches into the bar
    private static final int NOTCH = 2;

    private final BooleanSupplier on;
    private final Supplier<Display> live;
    private final IntSupplier colorOverride;
    private final Display sample;
    private Display shown;
    private Component nameLine = Component.empty();
    private int barWidth = BAR_WIDTH;
    private Size size = new Size(0, 0);

    /**
     * Creates the element.
     *
     * @param id       the element's id
     * @param title    its name in the GUI editor
     * @param x        where it starts across the screen, 0 to 1
     * @param y        where it starts down the screen, 0 to 1
     * @param on       whether its setting is on
     * @param live     what to show now, or {@code null} while there is no boss
     * @param colorOverride a color for the name and the bar that replaces the element's own, or 0 for none
     * @param sample   what the GUI editor shows when there is nothing live
     */
    public HealthBarWidget(String id, String title, double x, double y, BooleanSupplier on, Supplier<Display> live,
                           IntSupplier colorOverride, Display sample) {
        super(id, title, x, y);
        this.on = on;
        this.live = live;
        this.colorOverride = colorOverride;
        this.sample = sample;
        this.shown = sample;
    }

    @Override
    public boolean isShown() {
        return on.getAsBoolean() && live.get() != null;
    }

    @Override
    public boolean isSwitchedOn() {
        return on.getAsBoolean();
    }

    @Override
    public Size measure(Font font) {
        Display current = live.get();
        shown = current != null ? current : sample;
        int override = colorOverride.getAsInt();
        nameLine = override == 0 ? primaryText(shown.name(), true)
                : Component.literal(shown.name()).withStyle(style -> style.withColor(override & 0xFFFFFF).withBold(true));
        //The bar can be widened and narrowed in the GUI editor, but never below what its text needs
        barWidth = Math.max(customWidth(BAR_WIDTH), font.width(shown.value()) + 8);
        int width = Math.max(font.width(nameLine), barWidth) + CARD_PADDING * 2;
        int height = CARD_PADDING * 2 + CARD_LINE_HEIGHT + BAR_HEIGHT - 1;
        size = new Size(width, height);
        return size;
    }

    @Override
    public boolean resizableWidth() {
        return true;
    }

    @Override
    public Rect resizeBox() {
        int contentWidth = size.w() - CARD_PADDING * 2;
        int barX = CARD_PADDING + HudLayout.current().align(id()).offset(contentWidth, barWidth);
        return new Rect(barX, CARD_PADDING + CARD_LINE_HEIGHT, barWidth, BAR_HEIGHT);
    }

    @Override
    public void draw(GuiGraphicsExtractor graphics, Font font) {
        drawCardBackground(graphics, size);
        boolean background = HudLayout.current().background(id());
        HudAlign align = HudLayout.current().align(id());
        int contentWidth = size.w() - CARD_PADDING * 2;
        int nameX = CARD_PADDING + align.offset(contentWidth, font.width(nameLine));
        graphics.text(font, nameLine, nameX, CARD_PADDING, secondaryColor(), !background);

        int barX = CARD_PADDING + align.offset(contentWidth, barWidth);
        int barY = CARD_PADDING + CARD_LINE_HEIGHT;
        graphics.fill(barX, barY, barX + barWidth, barY + BAR_HEIGHT, EDGE);
        graphics.fill(barX + 1, barY + 1, barX + barWidth - 1, barY + BAR_HEIGHT - 1, TRACK);
        int filled = (int) Math.round(Math.max(0, Math.min(1, shown.fraction())) * (barWidth - 2));
        int override = colorOverride.getAsInt();
        int fill = override != 0 ? override | 0xFF000000 : secondaryDrawColor();
        if (filled > 0) {
            graphics.fill(barX + 1, barY + 1, barX + 1 + filled, barY + BAR_HEIGHT - 1, fill);
        }
        //Each character is colored for what it sits on: white on the dark track, and white or black on the fill
        int onFill = TextContrast.onColor(fill);
        int top = barY + 1;
        int bottom = barY + BAR_HEIGHT - 1;
        for (double at : shown.lines()) {
            int markX = barX + 1 + (int) Math.round(at * (barWidth - 2));
            graphics.fill(markX, top, markX + 1, bottom, markX < barX + 1 + filled ? onFill : MARK_ON_TRACK);
        }
        for (double at : shown.notches()) {
            int markX = barX + 1 + (int) Math.round(at * (barWidth - 2));
            int color = markX < barX + 1 + filled ? onFill : MARK_ON_TRACK;
            graphics.fill(markX, top, markX + 1, top + NOTCH, color);
            graphics.fill(markX, bottom - NOTCH, markX + 1, bottom, color);
        }
        String value = shown.value();
        int textX = barX + (barWidth - font.width(value)) / 2;
        int textY = barY + (BAR_HEIGHT - font.lineHeight) / 2 + 1;
        int fillEdge = barX + 1 + filled;
        for (int offset = 0; offset < value.length(); ) {
            int codePoint = value.codePointAt(offset);
            offset += Character.charCount(codePoint);
            String character = new String(Character.toChars(codePoint));
            int width = font.width(character);
            int color = textX + width / 2 < fillEdge ? onFill : TEXT_ON_TRACK;
            graphics.text(font, character, textX, textY, color, color == TEXT_ON_TRACK);
            textX += width;
        }
    }
}
