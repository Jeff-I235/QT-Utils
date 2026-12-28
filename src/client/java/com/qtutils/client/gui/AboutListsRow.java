package com.qtutils.client.gui;

import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The buttons on the About page that open the lists window, three in a row. In a narrow window their labels take two lines.
 */
final class AboutListsRow extends Row {

    private static final int GAP = 6;
    private static final int PAD = 8;
    private static final int MARGIN = 4;
    private static final int LINE = 10;
    private static final int LOW = 20;
    private static final int HIGH = 30;
    //In the order of the window's tabs
    private static final List<String> LABELS = List.of("Edit Keybinds", "Edit Waypoints", "Edit Player Notifications");

    private final Consumer<ListsScreen.Tab> open;

    AboutListsRow(UiContext ui, Consumer<ListsScreen.Tab> open) {
        super(ui);
        this.open = open;
    }

    @Override
    String name() {
        return String.join(" ", LABELS);
    }

    private int widthOnOneLine() {
        int width = GAP * (LABELS.size() - 1);
        for (String label : LABELS) width += ui.font.width(label) + PAD * 2;
        return width;
    }

    @Override
    int measure(int width) {
        return (widthOnOneLine() <= width ? LOW : HIGH) + MARGIN * 2;
    }

    private List<Rect> buttons() {
        List<Rect> buttons = new ArrayList<>();
        boolean fits = widthOnOneLine() <= bounds.w();
        int share = (bounds.w() - GAP * (LABELS.size() - 1)) / LABELS.size();
        int x = fits ? bounds.x() + (bounds.w() - widthOnOneLine()) / 2 : bounds.x();
        for (String label : LABELS) {
            int width = fits ? ui.font.width(label) + PAD * 2 : share;
            buttons.add(new Rect(x, bounds.y() + MARGIN, width, fits ? LOW : HIGH));
            x += width + GAP;
        }
        return buttons;
    }

    @Override
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        List<Rect> buttons = buttons();
        for (int i = 0; i < buttons.size(); i++) {
            Rect button = buttons.get(i);
            ui.button(graphics, button, "", button.contains(mouseX, mouseY), true);
            List<FormattedCharSequence> lines = ui.font.split(Component.literal(LABELS.get(i)), button.w() - 6);
            int y = button.y() + (button.h() - lines.size() * LINE) / 2 + 1;
            for (FormattedCharSequence line : lines) {
                graphics.text(ui.font, line, button.x() + (button.w() - ui.font.width(line)) / 2, y, ui.color(ThemeColor.TEXT), false);
                y += LINE;
            }
        }
    }

    @Override
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) return false;
        List<Rect> buttons = buttons();
        for (int i = 0; i < buttons.size(); i++) {
            if (!buttons.get(i).contains(event.x(), event.y())) continue;
            open.accept(ListsScreen.Tab.values()[i]);
            return true;
        }
        return false;
    }
}
