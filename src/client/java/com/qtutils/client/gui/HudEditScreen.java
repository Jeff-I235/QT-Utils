package com.qtutils.client.gui;

import com.qtutils.client.QTUtilsClient;
import com.qtutils.client.config.ConfigManager;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.HudLayout;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ThemeColor;
import com.qtutils.client.hud.HudRenderer;
import com.qtutils.client.hud.HudWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The GUI editor: the whole screen is dimmed and every on-screen element is shown, on or off.
 * Drag an element to move it, scroll over it to resize it, right-click it to put it back. The
 * name and scale of an element show only while the mouse is over it. The places are saved when
 * the editor closes.
 */
public class HudEditScreen extends Screen {

    private static final int BUTTON_WIDTH = 80;
    private static final int BUTTON_HEIGHT = 18;
    private static final int BUTTON_GAP = 8;
    private static final int BUTTON_BOTTOM_MARGIN = 14;
    private static final int HINT_TOP = 8;
    private static final int HINT_PADDING = 6;
    private static final int LEFT_BUTTON = 0;
    private static final int RIGHT_BUTTON = 1;

    private final Screen parent;
    private final List<Entry> entries = new ArrayList<>();

    private UiContext ui;
    private Entry dragging;
    private int grabX;
    private int grabY;

    /**
     * One element in the editor: the widget, its feature, and where it is on screen this frame.
     */
    private static final class Entry {
        final Feature feature;
        final HudWidget widget;
        Rect bounds = Rect.EMPTY;
        int boxW;
        int boxH;

        Entry(Feature feature, HudWidget widget) {
            this.feature = feature;
            this.widget = widget;
        }
    }

    /**
     * Creates the editor.
     *
     * @param parent the screen to return to on close, or {@code null} to return to the game
     */
    public HudEditScreen(Screen parent) {
        super(Component.literal("QTUtils GUI Editor"));
        this.parent = parent;
    }

    /**
     * Collects every on-screen element and stops the game from drawing them while this is open.
     */
    @Override
    protected void init() {
        ui = new UiContext(this.font, () -> {});
        entries.clear();
        for (Feature feature : QTUtilsClient.FEATURES.getFeatures()) {
            for (HudWidget widget : feature.getHudWidgets()) {
                entries.add(new Entry(feature, widget));
            }
        }
        dragging = null;
        HudRenderer.setEditing(true);
    }

    /**
     * Works out what every element looks like and where it is on screen right now.
     */
    private void refresh() {
        for (Entry entry : entries) {
            HudWidget.Size size = entry.widget.measure(this.font);
            entry.boxW = size.w();
            entry.boxH = size.h();
            entry.bounds = HudLayout.bounds(HudLayout.current().get(entry.widget.id()),
                    this.width, this.height, entry.boxW, entry.boxH);
        }
    }

    /**
     * Returns the element on top at a point. Elements drawn later are on top.
     *
     * @param x the point's x
     * @param y the point's y
     * @return the element, or {@code null}
     */
    private Entry entryAt(double x, double y) {
        for (int index = entries.size() - 1; index >= 0; index--) {
            Entry entry = entries.get(index);
            if (entry.bounds.contains((int) Math.floor(x), (int) Math.floor(y))) return entry;
        }
        return null;
    }

    private Rect doneButton() {
        int x = this.width / 2 + BUTTON_GAP / 2;
        return new Rect(x, this.height - BUTTON_BOTTOM_MARGIN - BUTTON_HEIGHT, BUTTON_WIDTH, BUTTON_HEIGHT);
    }

    private Rect resetButton() {
        int x = this.width / 2 - BUTTON_GAP / 2 - BUTTON_WIDTH;
        return new Rect(x, this.height - BUTTON_BOTTOM_MARGIN - BUTTON_HEIGHT, BUTTON_WIDTH, BUTTON_HEIGHT);
    }

    /**
     * Draws the dimmed screen, every element with its outline and name, and the buttons.
     *
     * @param graphics    the 26.2 GUI graphics extractor
     * @param mouseX      the current cursor x-coordinate
     * @param mouseY      the current cursor y-coordinate
     * @param partialTick the frame interpolation tick delta
     */
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        GuiTheme theme = GuiTheme.current();
        graphics.fill(0, 0, this.width, this.height, theme.get(ThemeColor.SCRIM));
        refresh();

        Entry hovered = dragging != null ? dragging : entryAt(mouseX, mouseY);
        for (Entry entry : entries) {
            HudRenderer.draw(graphics, this.font, entry.widget, entry.bounds);
            boolean active = entry == hovered;
            int outline = active ? ui.color(ThemeColor.ACCENT) : GuiTheme.withAlpha(ui.color(ThemeColor.TEXT_DIM), 0xAA);
            graphics.outline(entry.bounds.x() - 1, entry.bounds.y() - 1, entry.bounds.w() + 2, entry.bounds.h() + 2, outline);
            if (active) drawLabel(graphics, entry);
        }

        drawHint(graphics);
        ui.button(graphics, resetButton(), "Reset All", resetButton().contains(mouseX, mouseY), true);
        ui.button(graphics, doneButton(), "Done", doneButton().contains(mouseX, mouseY), true);
    }

    private void drawLabel(GuiGraphicsExtractor graphics, Entry entry) {
        StringBuilder label = new StringBuilder(entry.widget.title());
        label.append("  ").append(HudLayout.current().get(entry.widget.id()).scale()).append('%');
        if (!entry.feature.isEnabled()) label.append("  (off)");
        int textY = entry.bounds.y() - this.font.lineHeight - 3;
        //Not enough room above the element, so the name goes below it
        if (textY < 1) textY = entry.bounds.bottom() + 3;
        graphics.text(this.font, label.toString(), entry.bounds.x(), textY, ui.color(ThemeColor.TEXT), true);
    }

    private void drawHint(GuiGraphicsExtractor graphics) {
        String first = "Drag an element to move it. Scroll over it to resize it.";
        String second = "Right-click an element to put it back. Esc or Done saves.";
        int width = Math.max(this.font.width(first), this.font.width(second)) + HINT_PADDING * 2;
        int height = this.font.lineHeight * 2 + 3 + HINT_PADDING * 2;
        Rect panel = new Rect((this.width - width) / 2, HINT_TOP, width, height);
        ui.box(graphics, panel, ui.color(ThemeColor.FIELD), ui.color(ThemeColor.BORDER));
        int textX = this.width / 2;
        graphics.centeredText(this.font, first, textX, panel.y() + HINT_PADDING, ui.color(ThemeColor.TEXT));
        graphics.centeredText(this.font, second, textX, panel.y() + HINT_PADDING + this.font.lineHeight + 3,
                ui.color(ThemeColor.TEXT_DIM));
    }

    /**
     * Starts dragging the element under the cursor, resets it on a right-click, or presses a button.
     *
     * @param event       the mouse event
     * @param doubleClick whether this was a double click
     * @return {@code true} if handled
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int x = (int) Math.floor(event.x());
        int y = (int) Math.floor(event.y());
        if (event.button() == LEFT_BUTTON) {
            if (doneButton().contains(x, y)) {
                onClose();
                return true;
            }
            if (resetButton().contains(x, y)) {
                HudLayout.current().resetAll();
                return true;
            }
        }
        refresh();
        Entry hit = entryAt(event.x(), event.y());
        if (hit == null) return super.mouseClicked(event, doubleClick);
        if (event.button() == LEFT_BUTTON) {
            dragging = hit;
            grabX = x - hit.bounds.x();
            grabY = y - hit.bounds.y();
            //Drawn last so it stays on top of the others while it is moved
            entries.remove(hit);
            entries.add(hit);
            return true;
        }
        if (event.button() == RIGHT_BUTTON) {
            HudLayout.current().reset(hit.widget.id());
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /**
     * Moves the dragged element with the cursor, keeping it on the screen.
     *
     * @param event the mouse event
     * @param dx    how far the cursor moved sideways
     * @param dy    how far the cursor moved up or down
     * @return {@code true} if an element was being dragged
     */
    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(event, dx, dy);
        int left = (int) Math.floor(event.x()) - grabX;
        int top = (int) Math.floor(event.y()) - grabY;
        HudLayout.Placement moved = HudLayout.placeAt(HudLayout.current().get(dragging.widget.id()),
                left, top, this.width, this.height, dragging.boxW, dragging.boxH);
        HudLayout.current().set(dragging.widget.id(), moved);
        return true;
    }

    /**
     * Drops the dragged element where it is.
     *
     * @param event the mouse event
     * @return {@code true} if an element was being dragged
     */
    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging == null) return super.mouseReleased(event);
        dragging = null;
        return true;
    }

    /**
     * Resizes the element under the cursor by one step per scroll notch.
     *
     * @param mouseX  the cursor x-coordinate
     * @param mouseY  the cursor y-coordinate
     * @param scrollX the sideways scroll
     * @param scrollY the vertical scroll; positive is up
     * @return {@code true} if an element was resized
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        refresh();
        Entry hit = dragging != null ? dragging : entryAt(mouseX, mouseY);
        if (hit == null || scrollY == 0) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        HudLayout.Placement place = HudLayout.current().get(hit.widget.id());
        int newScale = HudLayout.stepScale(place.scale(), scrollY > 0 ? 1 : -1);
        HudLayout.current().set(hit.widget.id(),
                HudLayout.rescaled(place, newScale, this.width, this.height, hit.boxW, hit.boxH));
        return true;
    }

    /**
     * Saves the places and gives the elements back to the game.
     */
    @Override
    public void removed() {
        HudRenderer.setEditing(false);
        ConfigManager.save(QTUtilsClient.FEATURES);
        super.removed();
    }

    /**
     * Closes the editor and returns to the previous screen, or the game.
     */
    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreenAndShow(this.parent);
        }
    }
}
