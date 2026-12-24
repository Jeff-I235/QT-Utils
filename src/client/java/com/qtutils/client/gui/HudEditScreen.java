package com.qtutils.client.gui;

import com.qtutils.client.QTUtilsClient;
import com.qtutils.client.config.ConfigManager;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.gui.model.EditorGeometry;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.HudLayout;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ThemeColor;
import com.qtutils.client.hud.HudRenderer;
import com.qtutils.client.hud.HudWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The GUI editor: the whole screen is dimmed and every on-screen element is shown, on or off.
 * Drag an element to move it, scroll over it to resize it, Ctrl and right-click it to put its place
 * and size back, and click the small color square beside it to change its look: primary and secondary
 * color, alignment, background and chroma. Elements that can be widened or made taller, such as the
 * boss health bars, have a small square at each end of the sides that can change; dragging one pulls
 * that side in or out. The name and scale of an element show only while the mouse is over it.
 * Places and looks are saved when the editor closes.
 */
public class HudEditScreen extends Screen {

    private static final int BUTTON_WIDTH = 80;
    private static final int BUTTON_HEIGHT = 18;
    private static final int BUTTON_GAP = 8;
    private static final int BUTTON_BOTTOM_MARGIN = 14;
    private static final int HINT_TOP = 8;
    private static final int HINT_PADDING = 6;
    private static final int SWATCH_SIZE = 10;
    private static final int SWATCH_GAP = 4;
    //The size of a resize handle, and how far around it still counts as on it
    private static final int HANDLE_SIZE = 5;
    private static final int HANDLE_HIT = 9;
    private static final int LEFT_BUTTON = 0;
    private static final int RIGHT_BUTTON = 1;

    //Whether the tip box at the top is shown; kept while the game runs so it stays as you left it
    private static boolean showTips = true;

    private final Screen parent;
    private final List<Entry> entries = new ArrayList<>();

    private UiContext ui;
    private LookPopup popup;
    private Entry popupOwner;
    private Entry dragging;
    private int grabX;
    private int grabY;
    private Grab resizing;
    //Where the side opposite the handle being dragged is on the screen, which stays put
    private int resizeFixed;

    private enum Side { LEFT, RIGHT, TOP, BOTTOM }

    /**
     * A resize handle that was picked up: the element and which side it is on.
     */
    private record Grab(Entry entry, Side side) {}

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
        ui = new UiContext(this.font, () -> {}, () -> {});
        popup = new LookPopup(ui);
        popupOwner = null;
        entries.clear();
        for (Feature feature : QTUtilsClient.FEATURES.getFeatures()) {
            for (HudWidget widget : feature.getHudWidgets()) {
                entries.add(new Entry(feature, widget));
            }
        }
        dragging = null;
        resizing = null;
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

    //Where the part of an element that can be resized is on the screen, empty if there is none
    private Rect resizePart(Entry entry) {
        Rect box = entry.widget.resizeBox();
        if (box.w() <= 0 || box.h() <= 0) return Rect.EMPTY;
        float scale = HudLayout.current().get(entry.widget.id()).scale() / 100f;
        return new Rect(entry.bounds.x() + Math.round(box.x() * scale), entry.bounds.y() + Math.round(box.y() * scale),
                Math.round(box.w() * scale), Math.round(box.h() * scale));
    }

    //The sides of an element that have a handle
    private static List<Side> sidesOf(Entry entry) {
        List<Side> sides = new ArrayList<>();
        if (entry.widget.resizableWidth()) {
            sides.add(Side.LEFT);
            sides.add(Side.RIGHT);
        }
        if (entry.widget.resizableHeight()) {
            sides.add(Side.TOP);
            sides.add(Side.BOTTOM);
        }
        return sides;
    }

    //A square centered on the middle of one side of an element's resizable part
    private Rect handleOf(Entry entry, Side side, int size) {
        Rect part = resizePart(entry);
        if (part == Rect.EMPTY) return Rect.EMPTY;
        int centerX = part.x() + part.w() / 2;
        int centerY = part.y() + part.h() / 2;
        switch (side) {
            case LEFT -> centerX = part.x();
            case RIGHT -> centerX = part.right();
            case TOP -> centerY = part.y();
            case BOTTOM -> centerY = part.bottom();
        }
        return new Rect(centerX - size / 2, centerY - size / 2, size, size);
    }

    private Grab handleAt(double x, double y) {
        for (int index = entries.size() - 1; index >= 0; index--) {
            Entry entry = entries.get(index);
            for (Side side : sidesOf(entry)) {
                if (handleOf(entry, side, HANDLE_HIT).contains(x, y)) return new Grab(entry, side);
            }
        }
        return null;
    }

    //The screen position of the side opposite the one being dragged
    private int oppositeEdge(Grab grab) {
        Rect part = resizePart(grab.entry());
        return switch (grab.side()) {
            case RIGHT -> part.x();
            case LEFT -> part.right();
            case BOTTOM -> part.y();
            case TOP -> part.bottom();
        };
    }

    private void drawHandles(GuiGraphicsExtractor graphics, Entry entry, int mouseX, int mouseY, boolean canHover) {
        for (Side side : sidesOf(entry)) {
            Rect handle = handleOf(entry, side, HANDLE_SIZE);
            if (handle == Rect.EMPTY) continue;
            boolean held = resizing != null && resizing.entry() == entry && resizing.side() == side;
            boolean hover = resizing == null && canHover && handleOf(entry, side, HANDLE_HIT).contains(mouseX, mouseY);
            int fill = held || hover ? ui.color(ThemeColor.ACCENT) : ui.color(ThemeColor.TEXT);
            ui.box(graphics, handle, fill, ui.color(ThemeColor.BORDER));
        }
    }

    private Rect swatchOf(Entry entry) {
        return EditorGeometry.swatch(entry.bounds, this.width, SWATCH_SIZE, SWATCH_GAP);
    }

    private Entry swatchAt(double x, double y) {
        for (int index = entries.size() - 1; index >= 0; index--) {
            Entry entry = entries.get(index);
            if (!entry.widget.onlyMoves() && swatchOf(entry).contains(x, y)) return entry;
        }
        return null;
    }

    private void openLook(Entry entry) {
        popupOwner = entry;
        popup.open(entry.widget.title(), entry.widget.id(), swatchOf(entry), this.width, this.height);
    }

    private void closeLook() {
        popup.close();
        popupOwner = null;
    }

    //The three buttons sit in a row in the middle: tips, reset, done
    private Rect buttonAt(int index) {
        int total = BUTTON_WIDTH * 3 + BUTTON_GAP * 2;
        int x = (this.width - total) / 2 + index * (BUTTON_WIDTH + BUTTON_GAP);
        return new Rect(x, this.height - BUTTON_BOTTOM_MARGIN - BUTTON_HEIGHT, BUTTON_WIDTH, BUTTON_HEIGHT);
    }

    private Rect tipsButton() {
        return buttonAt(0);
    }

    private Rect resetButton() {
        return buttonAt(1);
    }

    private Rect doneButton() {
        return buttonAt(2);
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

        boolean popupHovered = popup.isOpen() && popup.panel().contains(mouseX, mouseY);
        Entry hovered = dragging != null ? dragging : resizing != null ? resizing.entry()
                : popupHovered ? null : entryAt(mouseX, mouseY);
        for (Entry entry : entries) {
            HudRenderer.draw(graphics, this.font, entry.widget, entry.bounds);
            boolean active = entry == hovered;
            int outline = active ? ui.color(ThemeColor.ACCENT) : GuiTheme.withAlpha(ui.color(ThemeColor.TEXT_DIM), 0xAA);
            graphics.outline(entry.bounds.x() - 1, entry.bounds.y() - 1, entry.bounds.w() + 2, entry.bounds.h() + 2, outline);
            if (active) drawLabel(graphics, entry);
        }

        for (Entry entry : entries) {
            drawHandles(graphics, entry, mouseX, mouseY, !popupHovered);
        }
        for (Entry entry : entries) {
            if (!entry.widget.onlyMoves()) drawSwatch(graphics, entry, mouseX, mouseY, !popupHovered);
        }

        if (showTips) drawHint(graphics);
        ui.button(graphics, tipsButton(), showTips ? "Hide Tips" : "Show Tips", tipsButton().contains(mouseX, mouseY), true);
        ui.button(graphics, resetButton(), "Reset All", resetButton().contains(mouseX, mouseY), true);
        ui.button(graphics, doneButton(), "Done", doneButton().contains(mouseX, mouseY), true);
        popup.render(graphics, mouseX, mouseY);
    }

    private void drawSwatch(GuiGraphicsExtractor graphics, Entry entry, int mouseX, int mouseY, boolean canHover) {
        Rect swatch = swatchOf(entry);
        boolean open = popup.isOpen() && popupOwner == entry;
        boolean hover = canHover && swatch.contains(mouseX, mouseY);
        int border = open || hover ? ui.color(ThemeColor.TEXT) : ui.color(ThemeColor.BORDER);
        ui.box(graphics, swatch, HudLayout.current().accent(entry.widget.id()), border);
    }

    private void drawLabel(GuiGraphicsExtractor graphics, Entry entry) {
        StringBuilder label = new StringBuilder(entry.widget.title());
        if (!entry.widget.onlyMoves()) {
            label.append("  ").append(HudLayout.current().get(entry.widget.id()).scale()).append('%');
        }
        Rect part = entry.widget.resizeBox();
        if (entry.widget.resizableWidth()) label.append("  W ").append(part.w());
        if (entry.widget.resizableHeight()) label.append("  H ").append(part.h());
        if (!entry.feature.isEnabled() || !entry.widget.isSwitchedOn()) label.append("  (off)");
        int textY = entry.bounds.y() - this.font.lineHeight - 3;
        //Not enough room above the element, so the name goes below it
        if (textY < 1) textY = entry.bounds.bottom() + 3;
        graphics.text(this.font, label.toString(), entry.bounds.x(), textY, ui.color(ThemeColor.TEXT), true);
    }

    private void drawHint(GuiGraphicsExtractor graphics) {
        String first = "Drag an element to move it. Scroll over it to resize it.";
        String second = "Click the small square beside it to change its colors, alignment, background and chroma.";
        String third = "Drag the squares on the sides of a bar to make it wider or narrower.";
        String fourth = "Ctrl and right-click an element to put its place and size back. Esc or Done saves.";
        int width = Math.max(Math.max(this.font.width(first), this.font.width(second)),
                Math.max(this.font.width(third), this.font.width(fourth))) + HINT_PADDING * 2;
        int height = this.font.lineHeight * 4 + 9 + HINT_PADDING * 2;
        Rect panel = new Rect((this.width - width) / 2, HINT_TOP, width, height);
        ui.box(graphics, panel, ui.color(ThemeColor.FIELD), ui.color(ThemeColor.BORDER));
        int textX = this.width / 2;
        graphics.centeredText(this.font, first, textX, panel.y() + HINT_PADDING, ui.color(ThemeColor.TEXT));
        graphics.centeredText(this.font, second, textX, panel.y() + HINT_PADDING + this.font.lineHeight + 3,
                ui.color(ThemeColor.TEXT));
        graphics.centeredText(this.font, third, textX, panel.y() + HINT_PADDING + (this.font.lineHeight + 3) * 2,
                ui.color(ThemeColor.TEXT));
        graphics.centeredText(this.font, fourth, textX, panel.y() + HINT_PADDING + (this.font.lineHeight + 3) * 3,
                ui.color(ThemeColor.TEXT_DIM));
    }

    /**
     * Starts dragging the element under the cursor, resets it on a Ctrl and right-click, or presses a button.
     *
     * @param event       the mouse event
     * @param doubleClick whether this was a double click
     * @return {@code true} if handled
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int x = (int) Math.floor(event.x());
        int y = (int) Math.floor(event.y());
        refresh();
        if (popup.isOpen()) {
            if (popup.mouseClicked(event, doubleClick)) return true;
            //A press anywhere else closes the panel; a press on its own square only closes it
            Entry owner = popupOwner;
            closeLook();
            if (owner != null && swatchOf(owner).contains(x, y)) return true;
        }
        if (event.button() == LEFT_BUTTON) {
            Entry colored = swatchAt(x, y);
            if (colored != null) {
                openLook(colored);
                return true;
            }
            if (tipsButton().contains(x, y)) {
                showTips = !showTips;
                return true;
            }
            if (doneButton().contains(x, y)) {
                onClose();
                return true;
            }
            if (resetButton().contains(x, y)) {
                HudLayout.current().resetAll();
                return true;
            }
        }
        if (event.button() == LEFT_BUTTON) {
            Grab grab = handleAt(event.x(), event.y());
            if (grab != null) {
                resizing = grab;
                resizeFixed = oppositeEdge(grab);
                //Drawn last so it stays on top while it is resized
                entries.remove(grab.entry());
                entries.add(grab.entry());
                return true;
            }
        }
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
        //Ctrl and right-click, so a stray right-click never throws away a place that took a while to set
        if (event.button() == RIGHT_BUTTON && event.hasControlDown()) {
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
        if (popup.isDragging()) {
            popup.mouseDragged(event);
            return true;
        }
        if (resizing != null) {
            resize(event.x(), event.y());
            return true;
        }
        if (dragging == null) return super.mouseDragged(event, dx, dy);
        int left = (int) Math.floor(event.x()) - grabX;
        int top = (int) Math.floor(event.y()) - grabY;
        HudLayout.Placement moved = HudLayout.placeAt(HudLayout.current().get(dragging.widget.id()),
                left, top, this.width, this.height, dragging.boxW, dragging.boxH);
        HudLayout.current().set(dragging.widget.id(), moved);
        return true;
    }

    /**
     * Moves the side being dragged to the cursor. The element is measured again at its new size and
     * moved so that the opposite side stays where it was.
     *
     * @param mouseX the cursor x
     * @param mouseY the cursor y
     */
    private void resize(double mouseX, double mouseY) {
        Entry entry = resizing.entry();
        HudWidget widget = entry.widget;
        String id = widget.id();
        HudLayout layout = HudLayout.current();
        HudLayout.Placement place = layout.get(id);
        float scale = place.scale() / 100f;
        Side side = resizing.side();
        int width = layout.width(id);
        int height = layout.height(id);
        switch (side) {
            case RIGHT -> width = Math.round((float) (mouseX - resizeFixed) / scale);
            case LEFT -> width = Math.round((float) (resizeFixed - mouseX) / scale);
            case BOTTOM -> height = Math.round((float) (mouseY - resizeFixed) / scale);
            case TOP -> height = Math.round((float) (resizeFixed - mouseY) / scale);
        }
        if (side == Side.LEFT || side == Side.RIGHT) width = Math.max(widget.minWidth(), Math.min(widget.maxWidth(), width));
        else height = Math.max(widget.minHeight(), Math.min(widget.maxHeight(), height));
        layout.setSize(id, width, height);

        HudWidget.Size size = widget.measure(this.font);
        entry.boxW = size.w();
        entry.boxH = size.h();
        Rect box = widget.resizeBox();
        int left = entry.bounds.x();
        int top = entry.bounds.y();
        switch (side) {
            case RIGHT -> left = resizeFixed - Math.round(box.x() * scale);
            case LEFT -> left = resizeFixed - Math.round((box.x() + box.w()) * scale);
            case BOTTOM -> top = resizeFixed - Math.round(box.y() * scale);
            case TOP -> top = resizeFixed - Math.round((box.y() + box.h()) * scale);
        }
        layout.set(id, HudLayout.placeAt(place, left, top, this.width, this.height, entry.boxW, entry.boxH));
    }

    /**
     * Drops the dragged element where it is.
     *
     * @param event the mouse event
     * @return {@code true} if an element was being dragged
     */
    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (popup.isDragging()) {
            popup.mouseReleased();
            return true;
        }
        if (resizing != null) {
            resizing = null;
            return true;
        }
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
        //Over the color panel a scroll does nothing, so the element behind it is not resized
        if (popup.isOpen() && popup.panel().contains(mouseX, mouseY)) return true;
        refresh();
        Entry hit = dragging != null ? dragging : entryAt(mouseX, mouseY);
        if (resizing != null || hit == null || scrollY == 0) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        if (hit.widget.onlyMoves()) return true;
        HudLayout.Placement place = HudLayout.current().get(hit.widget.id());
        int newScale = HudLayout.stepScale(place.scale(), scrollY > 0 ? 1 : -1);
        HudLayout.current().set(hit.widget.id(),
                HudLayout.rescaled(place, newScale, this.width, this.height, hit.boxW, hit.boxH));
        return true;
    }

    /**
     * Gives keys to the hex box while it has the keyboard, and lets Escape close the color panel
     * before it closes the editor.
     *
     * @param event the key
     * @return {@code true} if it was used
     */
    @Override
    public boolean keyPressed(KeyEvent event) {
        TextField editing = ui.focused();
        if (editing != null && editing.keyPressed(event)) return true;
        if (popup.isOpen() && event.isEscape()) {
            closeLook();
            return true;
        }
        return super.keyPressed(event);
    }

    /**
     * Passes typed characters to the hex box while it has the keyboard.
     *
     * @param event the character
     * @return {@code true} if it was used
     */
    @Override
    public boolean charTyped(CharacterEvent event) {
        TextField editing = ui.focused();
        if (editing != null && editing.charTyped(event)) return true;
        return super.charTyped(event);
    }

    /**
     * Saves the places and gives the elements back to the game.
     */
    @Override
    public void removed() {
        closeLook();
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
