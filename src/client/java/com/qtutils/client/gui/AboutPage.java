package com.qtutils.client.gui;

import com.qtutils.client.ModInfo;

import java.util.List;
import java.util.function.Consumer;

/**
 * The page the settings window opens on: the mod's name and description, its version and author,
 * the buttons for the GUI editor and the lists, a note and a tip. It has no title bar of its own because the name is its heading.
 */
final class AboutPage extends Page {

    private final List<Row> rows;

    /**
     * Builds the page.
     *
     * @param ui         the shared window state
     * @param openEditor opens the GUI editor
     * @param openList   opens the lists window on a tab
     */
    AboutPage(UiContext ui, Runnable openEditor, Consumer<ListsScreen.Tab> openList) {
        rows = List.of(
                new AboutTitleRow(ui, ModInfo.NAME, ModInfo.DESCRIPTION),
                new AboutFactsRow(ui, ModInfo.version(), ModInfo.AUTHOR),
                new AboutEditRow(ui, openEditor),
                new AboutListsRow(ui, openList),
                new AboutTipRow(ui));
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
        return "";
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
