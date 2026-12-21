package com.qtutils.client.hud;

import com.qtutils.client.gui.model.HudAlign;
import com.qtutils.client.gui.model.HudLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * An on-screen health bar for a boss: its name in the element's primary color, then a bar in a
 * color the player picks with the health written across it. Moved and restyled in the GUI editor
 * like any element; the bar's own color is a setting of the feature that owns it.
 */
public final class HealthBarWidget extends HudWidget {

    /**
     * What the bar shows.
     *
     * @param name     the boss's name
     * @param fraction how full the bar is, 0 to 1
     * @param value    the text across the bar
     */
    public record Display(String name, double fraction, String value) {}

    private static final int BAR_WIDTH = 120;
    private static final int BAR_HEIGHT = 11;
    private static final int TRACK = 0xFF1A1A24;
    private static final int EDGE = 0xFF000000;

    private final BooleanSupplier on;
    private final Supplier<Display> live;
    private final IntSupplier barColor;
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
     * @param barColor the color of the filled part
     * @param sample   what the GUI editor shows when there is nothing live
     */
    public HealthBarWidget(String id, String title, double x, double y, BooleanSupplier on, Supplier<Display> live,
                           IntSupplier barColor, Display sample) {
        super(id, title, x, y);
        this.on = on;
        this.live = live;
        this.barColor = barColor;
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
        nameLine = primaryText(shown.name(), true);
        barWidth = Math.max(BAR_WIDTH, font.width(shown.value()) + 8);
        int width = Math.max(font.width(nameLine), barWidth) + CARD_PADDING * 2;
        int height = CARD_PADDING * 2 + CARD_LINE_HEIGHT + BAR_HEIGHT - 1;
        size = new Size(width, height);
        return size;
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
        if (filled > 0) {
            graphics.fill(barX + 1, barY + 1, barX + 1 + filled, barY + BAR_HEIGHT - 1, barColor.getAsInt() | 0xFF000000);
        }
        String value = shown.value();
        int valueX = barX + (barWidth - font.width(value)) / 2;
        graphics.text(font, value, valueX, barY + (BAR_HEIGHT - font.lineHeight) / 2 + 1, secondaryColor(), true);
    }
}
