package com.qtutils.client.gui;

import com.qtutils.client.gui.model.GuiTheme;

import java.util.ArrayList;
import java.util.List;

/**
 * The Theme page: the accent and secondary colors, how solid the backgrounds are, the size of the
 * text and the chroma speed.
 */
final class ThemePage extends Page {

    private final List<Row> rows = new ArrayList<>();

    /**
     * Builds the page.
     *
     * @param ui the shared window state
     */
    ThemePage(UiContext ui) {
        GuiTheme theme = GuiTheme.current();
        rows.add(new ColorRow(ui, theme));
        rows.add(new ColorRow(ui, "Secondary Color", "The values of HUD elements.",
                theme::secondary, theme::setSecondary, GuiTheme.DEFAULT_SECONDARY));
        rows.add(new SliderRow(ui, theme.backgroundOpacity()));
        rows.add(new SliderRow(ui, theme.textSize(), ui::themeCommitted));
        rows.add(new SliderRow(ui, theme.chromaSpeed()));
        rows.add(new ButtonRow(ui, "Reset appearance", () -> {
            //Finish a half-typed value first, so it cannot come back after the reset
            ui.clearFocus();
            theme.resetAll();
            ui.save();
            ui.themeCommitted();
        }));
    }

    @Override
    String key() {
        return "theme";
    }

    @Override
    String title() {
        return "Theme";
    }

    @Override
    String description() {
        return "How this window looks.";
    }

    @Override
    String group() {
        return "Mod Settings";
    }

    @Override
    List<Row> rows() {
        return rows;
    }
}
