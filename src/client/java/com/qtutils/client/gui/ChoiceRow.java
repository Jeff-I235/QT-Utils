package com.qtutils.client.gui;

import com.qtutils.client.featuremanager.settings.ChoiceSetting;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

import java.util.List;

/**
 * A row with a drop-down list: a button showing the chosen option that opens the list of options
 * below it. The list opens inside the row, which grows to hold it.
 */
final class ChoiceRow extends LabeledRow {

    private static final int BUTTON_WIDTH = 104;
    private static final int BUTTON_HEIGHT = 18;
    private static final int ITEM_HEIGHT = 16;
    private static final int LIST_GAP = 2;
    //Offset of the button below the row's top, in line with the name
    private static final int BUTTON_OFFSET = PAD_Y - 3;
    private static final int ARROW_MARGIN = 7;

    private final ChoiceSetting setting;
    private boolean open;

    /**
     * Creates the row.
     *
     * @param ui      the shared window state
     * @param setting the setting it edits
     */
    ChoiceRow(UiContext ui, ChoiceSetting setting) {
        super(ui, setting.getName(), setting.getDescription());
        this.setting = setting;
    }

    @Override
    protected int controlReserve() {
        return BUTTON_WIDTH;
    }

    @Override
    int measure(int width) {
        int base = super.measure(width);
        if (!open) return base;
        int listBottom = BUTTON_OFFSET + BUTTON_HEIGHT + LIST_GAP + setting.options().size() * ITEM_HEIGHT + PAD_Y;
        return Math.max(base, listBottom);
    }

    private Rect button() {
        return new Rect(bounds.right() - BUTTON_WIDTH, bounds.y() + BUTTON_OFFSET, BUTTON_WIDTH, BUTTON_HEIGHT);
    }

    private Rect item(int index) {
        Rect button = button();
        return new Rect(button.x(), button.bottom() + LIST_GAP + index * ITEM_HEIGHT, BUTTON_WIDTH, ITEM_HEIGHT);
    }

    @Override
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        drawLabel(graphics);
        Rect button = button();
        ui.button(graphics, button, fitting(setting.label(), BUTTON_WIDTH - 2 * (ARROW_MARGIN + 4)), button.contains(mouseX, mouseY), true);
        drawArrow(graphics, button);
        if (!open) return;
        List<ChoiceSetting.Option> options = setting.options();
        int accent = ui.color(ThemeColor.ACCENT);
        for (int i = 0; i < options.size(); i++) {
            Rect item = item(i);
            ui.button(graphics, item, fitting(options.get(i).label(), BUTTON_WIDTH - 8), item.contains(mouseX, mouseY), true);
            if (i == setting.index()) graphics.outline(item.x(), item.y(), item.w(), item.h(), accent);
        }
    }

    //A label cut to a width, for the names of windows, which can be long
    private String fitting(String label, int width) {
        if (ui.font.width(label) <= width) return label;
        return ui.font.plainSubstrByWidth(label, width - ui.font.width("..")) + "..";
    }

    //A small triangle pointing down, or up while the list is open
    private void drawArrow(GuiGraphicsExtractor graphics, Rect button) {
        int color = ui.color(ThemeColor.TEXT_DIM);
        int centerX = button.right() - ARROW_MARGIN;
        int top = button.y() + (button.h() - 3) / 2;
        for (int row = 0; row < 3; row++) {
            int half = open ? row : 2 - row;
            graphics.fill(centerX - half, top + row, centerX + half + 1, top + row + 1, color);
        }
    }

    @Override
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) return false;
        double x = event.x();
        double y = event.y();
        if (button().contains(x, y)) {
            open = !open;
            if (open) setting.refresh();
            ui.relayout();
            return true;
        }
        if (!open) return false;
        for (int i = 0; i < setting.options().size(); i++) {
            if (item(i).contains(x, y)) {
                setting.select(i);
                open = false;
                ui.relayout();
                ui.save();
                return true;
            }
        }
        //A press anywhere else closes the list and still goes on to whatever was pressed
        open = false;
        ui.relayout();
        return false;
    }
}
