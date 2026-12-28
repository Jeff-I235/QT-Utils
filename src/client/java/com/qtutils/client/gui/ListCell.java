package com.qtutils.client.gui;

import com.qtutils.client.features.lists.Keybind;
import com.qtutils.client.features.lists.KeybindHooks;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.UnaryOperator;

/**
 * One cell of a line in the lists window. A cell edits its value through what it was given and saves right away.
 */
abstract class ListCell {

    private static final int CONTROL_HEIGHT = 14;

    protected final UiContext ui;
    protected Rect bounds = Rect.EMPTY;

    ListCell(UiContext ui) {
        this.ui = ui;
    }

    //Places the cell in its column, in content coordinates
    void layout(Rect area) {
        this.bounds = area;
    }

    abstract void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY);

    //Handles a left click inside the line. True if the cell used it
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return false;
    }

    //What to show beside the cursor while it is over the cell, or null
    String tooltip() {
        return null;
    }

    protected final Rect control() {
        return new Rect(bounds.x(), bounds.y() + (bounds.h() - CONTROL_HEIGHT) / 2, bounds.w(), CONTROL_HEIGHT);
    }

    protected final int textY() {
        return bounds.y() + (bounds.h() - ui.font.lineHeight) / 2 + 1;
    }

    protected final String fit(String text, int width) {
        if (ui.font.width(text) <= width) return text;
        return ui.font.plainSubstrByWidth(text, Math.max(0, width - ui.font.width(".."))) + "..";
    }

    //A small on and off switch in the middle of its column
    static final class Switch extends ListCell {

        private static final int WIDTH = 18;
        private static final int HEIGHT = 9;
        private static final int KNOB = 7;

        private final BooleanSupplier getter;
        private final Consumer<Boolean> setter;

        Switch(UiContext ui, BooleanSupplier getter, Consumer<Boolean> setter) {
            super(ui);
            this.getter = getter;
            this.setter = setter;
        }

        @Override
        void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
            boolean on = getter.getAsBoolean();
            int x = bounds.x() + (bounds.w() - WIDTH) / 2;
            int y = bounds.y() + (bounds.h() - HEIGHT) / 2;
            int track = ui.color(on ? ThemeColor.ACCENT : ThemeColor.TRACK);
            if (bounds.contains(mouseX, mouseY)) track = GuiTheme.lighten(track, 0.15f);
            graphics.fill(x, y, x + WIDTH, y + HEIGHT, track);
            int knob = on ? x + WIDTH - KNOB - 1 : x + 1;
            graphics.fill(knob, y + 1, knob + KNOB, y + 1 + KNOB, ui.color(on ? ThemeColor.TEXT : ThemeColor.TEXT_DIM));
        }

        @Override
        boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            setter.accept(!getter.getAsBoolean());
            ui.save();
            return true;
        }
    }

    //Text that turns into a text box when it is clicked
    static final class Text extends ListCell {

        private final UnaryOperator<String> setter;
        private final TextField field;

        //The setter returns the text to show, since it may not take what was typed
        Text(UiContext ui, int maxLength, String value, UnaryOperator<String> setter, BooleanSupplier dimmed) {
            super(ui);
            this.setter = setter;
            this.field = new TextField(ui, maxLength, this::commit).flat(dimmed);
            field.setText(value);
        }

        private void commit(String typed) {
            field.setText(setter.apply(typed));
            ui.save();
        }

        TextField field() {
            return field;
        }

        Text hint(String hint) {
            field.hint(hint);
            return this;
        }

        @Override
        void layout(Rect area) {
            super.layout(area);
            field.setBounds(control());
        }

        @Override
        void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
            field.render(graphics, mouseX, mouseY);
        }

        @Override
        boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            return field.mouseClicked(event, doubleClick);
        }
    }

    //One of a few choices, picked from a drop-down list
    static final class Drop extends ListCell {

        private static final int ARROW_SPACE = 13;

        private final ListHost host;
        private final List<String> options;
        private final IntSupplier getter;
        private final IntConsumer setter;
        private final BooleanSupplier dimmed;

        Drop(UiContext ui, ListHost host, List<String> options, IntSupplier getter, IntConsumer setter, BooleanSupplier dimmed) {
            super(ui);
            this.host = host;
            this.options = options;
            this.getter = getter;
            this.setter = setter;
            this.dimmed = dimmed;
        }

        @Override
        void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
            Rect box = control();
            boolean hovered = box.contains(mouseX, mouseY);
            ui.box(graphics, box, ui.color(ThemeColor.FIELD), ui.color(hovered ? ThemeColor.ACCENT : ThemeColor.BORDER));
            String label = fit(options.get(getter.getAsInt()), box.w() - ARROW_SPACE - 4);
            graphics.text(ui.font, label, box.x() + 4, textY(), ui.color(dimmed.getAsBoolean() ? ThemeColor.TEXT_DIM : ThemeColor.TEXT), false);
            int middle = box.right() - 7;
            int top = box.y() + (box.h() - 3) / 2;
            for (int row = 0; row < 3; row++) {
                graphics.fill(middle - 2 + row, top + row, middle + 3 - row, top + row + 1, ui.color(ThemeColor.TEXT_DIM));
            }
        }

        @Override
        boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (!control().contains(event.x(), event.y())) return false;
            host.openMenu(control(), options, getter.getAsInt(), index -> {
                setter.accept(index);
                ui.save();
            });
            return true;
        }
    }

    //The key of a keybind. A click waits for a new one
    static final class Key extends ListCell {

        private static final String WAITING = "> ... <";
        private static final String NONE = "none";
        private static final int WAITING_COLOR = 0xFFFFE066;
        //For a key something else uses too
        private static final int SHARED_COLOR = 0xFFFFAA55;

        private final ListHost host;
        private final Keybind bind;

        Key(UiContext ui, ListHost host, Keybind bind) {
            super(ui);
            this.host = host;
            this.bind = bind;
        }

        @Override
        void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
            boolean waiting = host.isCapturing(bind);
            String label = waiting ? WAITING : bind.key.isEmpty() ? NONE : fit(KeybindHooks.label(bind), bounds.w() - 8);
            int color = ui.color(bind.on && !bind.key.isEmpty() ? ThemeColor.TEXT : ThemeColor.TEXT_DIM);
            if (waiting) color = WAITING_COLOR;
            else if (bind.on && KeybindHooks.usedBy(bind) != null) color = SHARED_COLOR;
            Rect box = control();
            Rect cap = new Rect(box.x(), box.y() + 1, ui.font.width(label) + 7, box.h() - 2);
            int edge = ui.color(bounds.contains(mouseX, mouseY) || waiting ? ThemeColor.ACCENT : ThemeColor.BORDER);
            ui.box(graphics, cap, ui.color(ThemeColor.FIELD), GuiTheme.lighten(edge, 0.2f));
            graphics.fill(cap.x(), cap.bottom() - 1, cap.right(), cap.bottom(), GuiTheme.lighten(edge, 0.5f));
            graphics.text(ui.font, label, cap.x() + 4, textY(), color, false);
        }

        @Override
        boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            host.capture(bind);
            return true;
        }

        @Override
        String tooltip() {
            if (host.isCapturing(bind)) return "Press a key or mouse button. Escape for none.";
            String other = KeybindHooks.usedBy(bind);
            if (other != null) return "Also used by " + other;
            String label = KeybindHooks.label(bind);
            return ui.font.width(label) > bounds.w() - 8 ? label : null;
        }
    }

    //A color swatch that opens the color picker
    static final class Swatch extends ListCell {

        private static final int SIZE = 11;

        private final String title;
        private final IntSupplier getter;
        private final IntConsumer setter;
        private final IntSupplier normal;

        Swatch(UiContext ui, String title, IntSupplier getter, IntConsumer setter, IntSupplier normal) {
            super(ui);
            this.title = title;
            this.getter = getter;
            this.setter = setter;
            this.normal = normal;
        }

        private Rect square() {
            return new Rect(bounds.x() + (bounds.w() - SIZE) / 2, bounds.y() + (bounds.h() - SIZE) / 2, SIZE, SIZE);
        }

        @Override
        void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
            int border = ui.color(square().contains(mouseX, mouseY) ? ThemeColor.TEXT : ThemeColor.BORDER);
            ui.box(graphics, square(), getter.getAsInt(), border);
        }

        @Override
        boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            ui.openColor(title, getter, setter, () -> getter.getAsInt() != normal.getAsInt(),
                    () -> setter.accept(normal.getAsInt()), square());
            return true;
        }
    }

    //A small square that is green while something is so
    static final class Mark extends ListCell {

        private static final int SIZE = 6;
        private static final int GREEN = 0xFF55FF55;

        private final BooleanSupplier lit;
        private final String tip;

        Mark(UiContext ui, BooleanSupplier lit, String tip) {
            super(ui);
            this.lit = lit;
            this.tip = tip;
        }

        @Override
        void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
            int x = bounds.x() + (bounds.w() - SIZE) / 2;
            int y = bounds.y() + (bounds.h() - SIZE) / 2;
            graphics.fill(x, y, x + SIZE, y + SIZE, lit.getAsBoolean() ? GREEN : ui.color(ThemeColor.BORDER));
        }

        @Override
        String tooltip() {
            return lit.getAsBoolean() ? tip : null;
        }
    }

    //Removes the line on the second click
    static final class Delete extends ListCell {

        private static final int RED = 0xFFFF7777;
        private static final long SURE_MILLIS = 3_000;

        private final ListHost host;
        private final Object entry;
        private long clickedAt = -SURE_MILLIS;

        Delete(UiContext ui, ListHost host, Object entry) {
            super(ui);
            this.host = host;
            this.entry = entry;
        }

        private boolean isAsking() {
            return System.nanoTime() / 1_000_000 - clickedAt < SURE_MILLIS;
        }

        @Override
        void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
            Rect box = new Rect(bounds.x() + (bounds.w() - 12) / 2, bounds.y() + (bounds.h() - 12) / 2, 12, 12);
            boolean asking = isAsking();
            if (asking) graphics.fill(box.x(), box.y(), box.right(), box.bottom(), RED);
            else if (bounds.contains(mouseX, mouseY)) graphics.outline(box.x(), box.y(), box.w(), box.h(), RED);
            graphics.text(ui.font, "x", box.x() + 4, textY() - 1, asking ? ui.color(ThemeColor.PAGE) : RED, false);
        }

        @Override
        boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (isAsking()) host.remove(entry);
            else clickedAt = System.nanoTime() / 1_000_000;
            return true;
        }

        @Override
        String tooltip() {
            return isAsking() ? "Click again to delete" : "Delete";
        }
    }
}
