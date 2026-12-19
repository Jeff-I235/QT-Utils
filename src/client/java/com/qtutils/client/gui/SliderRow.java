package com.qtutils.client.gui;

import com.qtutils.client.featuremanager.settings.IntSetting;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.SliderMath;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * A row for a whole-number setting: a slider and a box to type the number in.
 */
final class SliderRow extends LabeledRow {

    private static final int FIELD_WIDTH = 58;
    private static final int FIELD_HEIGHT = 16;
    private static final int NAME_COLUMN_MIN = 110;
    private static final int UNIT_SLACK = 12;
    private static final int KNOB = 8;

    private final IntSetting setting;
    private final TextField field;
    private final Runnable onCommit;
    private int unitWidth;
    private Rect track = Rect.EMPTY;
    private int unitX;
    private boolean dragging;

    /**
     * Creates the row.
     *
     * @param ui      the shared window state
     * @param setting the setting it edits
     */
    SliderRow(UiContext ui, IntSetting setting) {
        this(ui, setting, () -> { });
    }

    /**
     * Creates the row with something to do once a new value is final: when the slider is let go
     * or a typed number is accepted.
     *
     * @param ui       the shared window state
     * @param setting  the setting it edits
     * @param onCommit what to do then
     */
    SliderRow(UiContext ui, IntSetting setting, Runnable onCommit) {
        super(ui, setting.getName(), setting.getDescription());
        this.setting = setting;
        this.onCommit = onCommit;
        this.field = new TextField(ui, 11, this::commitTyped).numeric();
        this.field.setText(String.valueOf(setting.getValue()));
    }

    @Override
    protected int controlReserve() {
        return FIELD_WIDTH + 4 + unitWidth;
    }

    @Override
    int measure(int width) {
        unitWidth = unit().isEmpty() ? 0 : ui.font.width(unit()) + UNIT_SLACK;
        return super.measure(width);
    }

    @Override
    void layout(Rect area) {
        super.layout(area);
        int fieldX = area.right() - unitWidth - (unitWidth > 0 ? 4 : 0) - FIELD_WIDTH;
        field.setBounds(new Rect(fieldX, nameTop() - 4, FIELD_WIDTH, FIELD_HEIGHT));
        unitX = fieldX + FIELD_WIDTH + 4;
        int trackLeft = area.x() + Math.max(NAME_COLUMN_MIN, ui.font.width(name()) + 14);
        int trackRight = Math.max(trackLeft + 40, fieldX - 12);
        track = new Rect(trackLeft, nameTop() + 3, trackRight - trackLeft, 4);
    }

    /**
     * Returns the unit shown after the number, such as {@code ticks (1.25s)}.
     *
     * @return the unit text, possibly empty
     */
    private String unit() {
        String formatted = setting.formatValue();
        String number = String.valueOf(setting.getValue());
        return formatted.startsWith(number) ? formatted.substring(number.length()).trim() : "";
    }

    @Override
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        drawLabel(graphics);
        if (!field.isFocused()) field.setText(String.valueOf(setting.getValue()));

        int accent = ui.color(ThemeColor.ACCENT);
        graphics.fill(track.x(), track.y(), track.right(), track.bottom(), ui.color(ThemeColor.TRACK));
        double ratio = SliderMath.toRatio(setting.getValue(), setting.getMin(), setting.getMax());
        int knobCenter = track.x() + (int) Math.round(ratio * track.w());
        graphics.fill(track.x(), track.y(), knobCenter, track.bottom(), GuiTheme.darken(accent, 0.25f));

        boolean hovered = dragging || hitArea().contains(mouseX, mouseY);
        int knobX = knobCenter - KNOB / 2;
        int knobY = track.y() + track.h() / 2 - KNOB / 2;
        int knobColor = hovered ? GuiTheme.lighten(accent, 0.20f) : accent;
        //A rounded square: the body plus the body with its corners left out
        graphics.fill(knobX + 1, knobY, knobX + KNOB - 1, knobY + KNOB, knobColor);
        graphics.fill(knobX, knobY + 1, knobX + KNOB, knobY + KNOB - 1, knobColor);

        field.render(graphics, mouseX, mouseY);
        String unit = unit();
        if (!unit.isEmpty()) {
            graphics.text(ui.font, unit, unitX, nameTop(), ui.color(ThemeColor.TEXT_DIM), false);
        }
    }

    private Rect hitArea() {
        return new Rect(track.x() - 5, track.y() - 6, track.w() + 10, track.h() + 12);
    }

    @Override
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (field.mouseClicked(event, doubleClick)) return true;
        if (event.button() == 0 && hitArea().contains(event.x(), event.y())) {
            ui.clearFocus();
            dragging = true;
            applyAt(event.x());
            return true;
        }
        return false;
    }

    @Override
    void mouseDragged(MouseButtonEvent event) {
        if (dragging) applyAt(event.x());
    }

    @Override
    void mouseReleased(MouseButtonEvent event) {
        if (!dragging) return;
        dragging = false;
        ui.save();
        onCommit.run();
    }

    private void applyAt(double mouseX) {
        double ratio = (mouseX - track.x()) / Math.max(1, track.w());
        setting.setValue(SliderMath.fromRatio(ratio, setting.getMin(), setting.getMax(), setting.getStep()));
    }

    /**
     * Takes the number the player typed. Text that is not a number puts the old value back.
     *
     * @param text the typed text
     */
    private void commitTyped(String text) {
        Integer typed = SliderMath.parse(text);
        if (typed != null) {
            setting.setValue(SliderMath.snap(typed, setting.getMin(), setting.getMax(), setting.getStep()));
            ui.save();
        }
        field.setText(String.valueOf(setting.getValue()));
        if (typed != null) onCommit.run();
    }

    /**
     * Returns the typing box, so a page can pass key presses to it.
     *
     * @return the field
     */
    TextField field() {
        return field;
    }
}
