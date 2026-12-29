package com.qtutils.client.features.util;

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
    //What was in the menu at the last look. The server puts a new stack in a slot it changes, so the same stacks are the same menu
    private AbstractContainerMenu lastMenu;
    private String lastTitle = "";
    private final List<ItemStack> lastStacks = new ArrayList<>();
    private final List<Integer> lastCounts = new ArrayList<>();

    //Creates a watcher with no observers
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
            if (lastMenu != null) forget();
            return;
        }
        Component titleComponent = screen.getTitle();
        String title = titleComponent.getString();
        if (!hasNewStacks(container.getMenu(), title)) return;
        List<ItemSnapshot> items = menuItems(container);
        String content = title + items;
        if (content.equals(lastContent)) return;
        lastContent = content;
        for (MenuObserver observer : observers) {
            observer.onMenu(title, items, now);
        }
    }

    private void forget() {
        lastContent = "";
        lastMenu = null;
        lastTitle = "";
        lastStacks.clear();
        lastCounts.clear();
    }

    //Notes the menu's stacks, and says whether any of them is another one than at the last look. Reading their text is the slow part
    private boolean hasNewStacks(AbstractContainerMenu menu, String title) {
        boolean changed = menu != lastMenu || !title.equals(lastTitle) || lastStacks.size() != menu.slots.size();
        if (changed) {
            lastMenu = menu;
            lastTitle = title;
            lastStacks.clear();
            lastCounts.clear();
        }
        boolean found = changed;
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            //The player's own items are not read
            ItemStack stack = slot.container instanceof Inventory ? ItemStack.EMPTY : slot.getItem();
            if (changed) {
                lastStacks.add(stack);
                lastCounts.add(stack.getCount());
            } else if (stack != lastStacks.get(i) || stack.getCount() != lastCounts.get(i)) {
                lastStacks.set(i, stack);
                lastCounts.set(i, stack.getCount());
                found = true;
            }
        }
        return found;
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
