package com.qtutils.client.gui;

import com.qtutils.client.ModInfo;

import java.util.List;

/**
 * The page the settings window opens on: the mod's name and description, its version and author,
 * and the button for the GUI editor. It has no title bar of its own because the name is its heading.
 */
final class AboutPage extends Page {

    private final List<Row> rows;

    /**
     * Builds the page.
     *
     * @param ui         the shared window state
     * @param openEditor opens the GUI editor
     */
    AboutPage(UiContext ui, Runnable openEditor) {
        rows = List.of(
                new AboutTitleRow(ui, ModInfo.NAME, ModInfo.DESCRIPTION),
                new AboutFactsRow(ui, ModInfo.version(), ModInfo.AUTHOR),
                new AboutEditRow(ui, openEditor));
    }

    @Override
    String key() {
        return "about";
    }

    @Override
    String title() {
        return "About";
    }

    @Override
    String description() {
        return ModInfo.DESCRIPTION;
    }

    @Override
    String group() {
        return "General";
    }

    @Override
    boolean showHeader() {
        return false;
    }

    @Override
    List<Row> rows() {
        return rows;
    }
}
