package com.qtutils.client.features.util;

import com.qtutils.client.features.domain.ItemSnapshot;

import java.util.List;

/** Something that wants to read each menu the player opens. */
public interface MenuObserver {

    /**
     * Called when an open menu first shows, and again whenever its items change.
     *
     * @param title the menu title
     * @param items the menu's own items, without the player's inventory
     * @param now   the current time in milliseconds
     */
    void onMenu(String title, List<ItemSnapshot> items, long now);
}
