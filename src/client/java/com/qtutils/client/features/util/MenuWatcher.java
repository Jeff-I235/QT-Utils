package com.qtutils.client.features.util;

import com.qtutils.client.features.domain.ItemSnapshot;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Watches the open container menu and tells every observer when it shows or changes. It only looks
 * at what the client already has and never clicks, opens or closes anything.
 */
public final class MenuWatcher {

    private final List<MenuObserver> observers = new ArrayList<>();
    private String lastContent = "";

    /** Creates a watcher with no observers. */
    public MenuWatcher() {
    }

    /**
     * Adds an observer.
     *
     * @param observer the observer to call from now on
     */
    public void add(MenuObserver observer) {
        observers.add(observer);
    }

    /**
     * Reads the open menu and notifies the observers if it is new or has changed. Call every tick.
     *
     * @param client the client
     * @param now    the current time in milliseconds
     */
    public void poll(Minecraft client, long now) {
        Screen screen = client.gui.screen();
        if (!(screen instanceof AbstractContainerScreen<?> container)) {
            lastContent = "";
            return;
        }
        Component titleComponent = screen.getTitle();
        String title = titleComponent.getString();
        List<ItemSnapshot> items = menuItems(container);
        String content = title + items;
        if (content.equals(lastContent)) return;
        lastContent = content;
        for (MenuObserver observer : observers) {
            observer.onMenu(title, items, now);
        }
    }

    /**
     * Reads the menu's own items.
     *
     * @param container the open menu screen
     * @return the items, without the player's inventory
     */
    private static List<ItemSnapshot> menuItems(AbstractContainerScreen<?> container) {
        List<ItemSnapshot> items = new ArrayList<>();
        AbstractContainerMenu menu = container.getMenu();
        for (Slot slot : menu.slots) {
            if (slot.container instanceof Inventory) continue;
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) continue;
            items.add(ItemReader.snapshot(stack));
        }
        return items;
    }
}
