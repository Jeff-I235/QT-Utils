package com.qtutils.client.features.end.zealot;

import com.qtutils.client.features.util.ItemSnapshot;
import com.qtutils.client.features.util.MenuObserver;

import java.util.List;

/**
 * While a recording runs, writes the menus that may hold coin information, with the item ids and
 * pet data that the plain lore does not show, so their format can be checked.
 */
final class CoinMenuRecorder implements MenuObserver {

    private static final String[] TITLES = {
        "Pets", "Accessory Bag", "Shard", "Hunting", "Attribute", "Bestiary", "The End"};

    private final ZealotRecorder recorder;

    /**
     * Creates the observer.
     *
     * @param recorder the recording to write to
     */
    CoinMenuRecorder(ZealotRecorder recorder) {
        this.recorder = recorder;
    }

    /**
     * Writes a menu if it may hold coin information.
     *
     * @param title the menu title
     * @param items the menu's own items
     * @param now   the current time in milliseconds
     */
    @Override
    public void onMenu(String title, List<ItemSnapshot> items, long now) {
        if (!recorder.isRecording()) return;
        boolean relevant = false;
        for (String wanted : TITLES) {
            if (title.contains(wanted)) relevant = true;
        }
        if (!relevant) return;
        recorder.log(now, "COINMENU", title);
        for (ItemSnapshot item : items) {
            String lore = String.join(" | ", item.lore());
            String line = item.name() + " | id=" + item.id() + " | petInfo=" + item.petInfo()
                    + " | " + lore;
            String oneLine = line.replace('\n', ' ').replace('\t', ' ');
            recorder.log(now, "COINITEM", oneLine);
        }
    }
}
