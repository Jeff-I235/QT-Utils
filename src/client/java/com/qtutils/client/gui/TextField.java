package com.qtutils.client.gui;

import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * A one-line text box in the window's colors. It uses Minecraft's text box for the editing, so
 * selecting, copying and pasting work as everywhere else, and draws its own background.
 */
final class TextField {

    private final UiContext ui;
    private final EditBox box;
    private final Consumer<String> onCommit;
    private Rect bounds = Rect.EMPTY;
    private boolean numeric;
    private boolean decimal;
    private boolean clearOnEscape;
    private boolean flat;
    private BooleanSupplier dimmed = () -> false;
    private String hint;
    private String committed = "";
    private boolean hit;

    /**
     * Creates a field.
     *
     * @param ui        the shared window state
     * @param maxLength the most characters it takes
     * @param onCommit  called with the text when the player presses Enter or clicks away
     */
    TextField(UiContext ui, int maxLength, Consumer<String> onCommit) {
        this.ui = ui;
        this.onCommit = onCommit;
        this.box = new EditBox(ui.font, 0, 0, 10, 12, Component.empty());
        this.box.setBordered(false);
        this.box.setTextShadow(false);
        this.box.setMaxLength(maxLength);
    }

    /**
     * Makes the field take only digits and a minus sign when typed into.
     *
     * @return this field
     */
    TextField numeric() {
        this.numeric = true;
        return this;
    }

    //Lets a numeric field take a point as well
    TextField decimal() {
        this.decimal = true;
        return this;
    }

    /**
     * Makes Escape clear the text instead of putting the old text back, and pass through when
     * the field is already empty. For a search box.
     *
     * @return this field
     */
    TextField clearOnEscape() {
        this.clearOnEscape = true;
        return this;
    }

    /**
     * Makes the field look like plain text until the cursor is over it or it is being edited. For a table.
     *
     * @param dimmed tells whether the text is gray
     * @return this field
     */
    TextField flat(BooleanSupplier dimmed) {
        this.flat = true;
        this.dimmed = dimmed;
        return this;
    }

    /**
     * Sets the gray text shown while the field is empty.
     *
     * @param text the hint
     * @return this field
     */
    TextField hint(String text) {
        this.hint = text;
        return this;
    }

    /**
     * Calls a function every time the text changes while typing.
     *
     * @param responder the function
     */
    void onChange(Consumer<String> responder) {
        box.setResponder(responder);
    }

    /**
     * Moves and sizes the field.
     *
     * @param area the field's rectangle, border included
     */
    void setBounds(Rect area) {
        this.bounds = area;
        Rect inner = area.inset(4, 0, 4, 0);
        //The text box draws its text at its top edge, so it is only as tall as a line and centered
        int textHeight = ui.font.lineHeight;
        box.setX(inner.x());
        box.setY(inner.y() + (inner.h() - textHeight) / 2 + 1);
        box.setWidth(inner.w());
        box.setHeight(textHeight);
        //Text set while the box was still narrow is scrolled to its end: show it from the start
        if (!box.isFocused()) box.moveCursorToStart(false);
    }

    /**
     * Returns the field's rectangle.
     *
     * @return the rectangle
     */
    Rect bounds() {
        return bounds;
    }

    /**
     * Replaces the text, which also becomes the text Escape goes back to.
     *
     * @param text the new text
     */
    void setText(String text) {
        if (!box.getValue().equals(text)) {
            box.setValue(text);
            if (!box.isFocused()) box.moveCursorToStart(false);
        }
        committed = text;
    }

    /**
     * Returns the text now in the box.
     *
     * @return the text
     */
    String text() {
        return box.getValue();
    }

    /**
     * Tells whether the field has the keyboard.
     *
     * @return {@code true} if focused
     */
    boolean isFocused() {
        return box.isFocused();
    }

    /**
     * Gives the field the keyboard.
     */
    void focus() {
        ui.focus(this);
        box.setFocused(true);
    }

    /**
     * Finishes an edit: hands the text to the owner and gives up the keyboard.
     */
    void blur() {
        if (!box.isFocused()) return;
        box.setFocused(false);
        ui.released(this);
        onCommit.accept(box.getValue());
    }

    /**
     * Tells whether the last mouse press landed on this field.
     *
     * @return {@code true} if it did
     */
    boolean wasHit() {
        return hit;
    }

    /**
     * Forgets the last mouse press.
     */
    void clearHit() {
        hit = false;
    }

    /**
     * Draws the field.
     *
     * @param graphics the graphics
     * @param mouseX   the cursor x
     * @param mouseY   the cursor y
     */
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int border = box.isFocused() ? ui.color(ThemeColor.ACCENT) : ui.color(ThemeColor.BORDER);
        if (!flat || box.isFocused() || bounds.contains(mouseX, mouseY)) ui.box(graphics, bounds, ui.color(ThemeColor.FIELD), border);
        box.setTextColor(ui.color(dimmed.getAsBoolean() ? ThemeColor.TEXT_DIM : ThemeColor.TEXT));
        if (hint != null) {
            box.setHint(Component.literal(hint).withStyle(style -> style.withColor(ui.color(ThemeColor.TEXT_DIM) & 0xFFFFFF)));
        }
        box.extractRenderState(graphics, mouseX, mouseY, 0f);
    }

    /**
     * Handles a mouse press.
     *
     * @param event       the press, in the same coordinates as the field
     * @param doubleClick whether it is a double click
     * @return {@code true} if it landed on the field
     */
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        hit = bounds.contains(event.x(), event.y());
        if (!hit) return false;
        focus();
        box.mouseClicked(event, doubleClick);
        return true;
    }

    /**
     * Handles a key press while the field has the keyboard.
     *
     * @param event the key
     * @return {@code true} if the field used it
     */
    boolean keyPressed(KeyEvent event) {
        if (!box.isFocused()) return false;
        if (event.isConfirmation()) {
            blur();
            return true;
        }
        if (event.isEscape()) {
            if (clearOnEscape) {
                if (box.getValue().isEmpty()) return false;
                box.setValue("");
                return true;
            }
            box.setValue(committed);
            box.setFocused(false);
            ui.released(this);
            return true;
        }
        return box.keyPressed(event);
    }

    /**
     * Handles a typed character while the field has the keyboard.
     *
     * @param event the character
     * @return {@code true} if the field used it
     */
    boolean charTyped(CharacterEvent event) {
        if (!box.isFocused()) return false;
        if (numeric && !Character.isDigit(event.codepoint()) && event.codepoint() != '-' && !(decimal && event.codepoint() == '.')) return true;
        return box.charTyped(event);
    }
}
