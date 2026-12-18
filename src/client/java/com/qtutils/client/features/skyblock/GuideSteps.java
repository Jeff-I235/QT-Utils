package com.qtutils.client.features.skyblock;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Decides which menu items to outline so a player can find a value the tracker still needs, one
 * click at a time. Each missing value has a path through Hypixel's menus; this picks the next step
 * from the menu that is open. No game code, so it can be tested on recorded menus.
 */
final class GuideSteps {

    /** Prompt id for Combat Wisdom on the tab list. */
    static final String COMBAT_WISDOM = "combat_wisdom";
    /** Prompt id for the Bestiary coin bonus. */
    static final String BESTIARY = "bestiary";
    /** Prompt id for the Pets menu. */
    static final String PETS = "pets";
    /** Prompt id for the Accessory Bag. */
    static final String ACCESSORIES = "accessories";
    /** Prompt id for the Midas Touch attribute. */
    static final String MIDAS = "midas";
    /** Prompt id for the Special Zealot pity tab widget. */
    static final String PITY_WIDGET = "pity_widget";

    private static final String NEXT_PAGE = "Next Page";
    private static final String GO_BACK = "Go Back";

    /**
     * A menu item: its slot and its name as shown.
     *
     * @param slot the slot index in the menu
     * @param name the item name
     */
    record Item(int slot, String name) {
    }

    private GuideSteps() {
    }

    /**
     * Returns the slots to outline in the open menu.
     *
     * @param title   the menu title
     * @param items   the menu items
     * @param missing the ids of the values still missing and not dismissed
     * @return the slots, empty if this menu holds no step
     */
    static List<Integer> slotsToOutline(String title, List<Item> items, Set<String> missing) {
        List<Integer> slots = new ArrayList<>();
        if (missing.contains(COMBAT_WISDOM)) combatWisdom(title, items, slots);
        if (missing.contains(PITY_WIDGET)) pityWidget(title, items, slots);
        if (missing.contains(BESTIARY) && title.equals("Bestiary")) addExact(items, "The End", slots);
        if (missing.contains(PETS) && title.endsWith("Pets")) addExact(items, NEXT_PAGE, slots);
        if (missing.contains(ACCESSORIES) && title.contains("Accessory Bag")) addExact(items, NEXT_PAGE, slots);
        if (missing.contains(MIDAS) && title.contains("Attribute") && !hasContaining(items, "Midas Touch")) {
            addExact(items, NEXT_PAGE, slots);
        }
        return slots;
    }

    /**
     * The path to Combat Wisdom on the tab list: Tablist Widgets, Widgets in The End, Stats Widget
     * (right-click), Shown Stats, Combat Wisdom. {@code /tablist} opens the widgets of the area the
     * player is in, so elsewhere the first step is the back arrow.
     *
     * @param title the menu title
     * @param items the menu items
     * @param slots the slots to outline, added to
     */
    private static void combatWisdom(String title, List<Item> items, List<Integer> slots) {
        if (title.equals("Tablist Widgets")) {
            addContaining(items, "Widgets in The End", slots);
        } else if (title.equals("Widgets in The End")) {
            addContaining(items, "Stats Widget", slots);
        } else if (title.startsWith("Widgets in ")) {
            addExact(items, GO_BACK, slots);
        } else if (title.startsWith("Stats Widget Settings")) {
            addContaining(items, "Shown Stats", slots);
        } else if (title.startsWith("Shown Stats Setting")) {
            if (hasContaining(items, "Combat Wisdom")) {
                addContaining(items, "Combat Wisdom", slots);
            } else {
                addExact(items, NEXT_PAGE, slots);
            }
        }
    }

    /**
     * The path to the Special Zealot pity widget: Tablist Widgets, Widgets in The End, then the
     * widget itself. The widget's exact name is not confirmed, so any item mentioning Special
     * Zealot or pity is outlined, and the next page is outlined while none is on the page.
     *
     * @param title the menu title
     * @param items the menu items
     * @param slots the slots to outline, added to
     */
    private static void pityWidget(String title, List<Item> items, List<Integer> slots) {
        if (title.equals("Tablist Widgets")) {
            addContaining(items, "Widgets in The End", slots);
        } else if (title.equals("Widgets in The End")) {
            boolean found = false;
            for (Item item : items) {
                if (item.name().contains("Special Zealot") || item.name().contains("Pity")) {
                    slots.add(item.slot());
                    found = true;
                }
            }
            if (!found) addExact(items, NEXT_PAGE, slots);
        } else if (title.startsWith("Widgets in ")) {
            addExact(items, GO_BACK, slots);
        }
    }

    /**
     * Adds the slots of items with exactly this name.
     *
     * @param items the menu items
     * @param name  the name
     * @param slots the slots, added to
     */
    private static void addExact(List<Item> items, String name, List<Integer> slots) {
        for (Item item : items) {
            if (item.name().trim().equals(name)) slots.add(item.slot());
        }
    }

    /**
     * Adds the slots of items whose name contains this text, such as {@code Stats Widget} in
     * {@code ✔ Stats Widget}.
     *
     * @param items the menu items
     * @param text  the text
     * @param slots the slots, added to
     */
    private static void addContaining(List<Item> items, String text, List<Integer> slots) {
        for (Item item : items) {
            if (item.name().contains(text)) slots.add(item.slot());
        }
    }

    /**
     * Tells whether any item's name contains this text.
     *
     * @param items the menu items
     * @param text  the text
     * @return {@code true} if one does
     */
    private static boolean hasContaining(List<Item> items, String text) {
        for (Item item : items) {
            if (item.name().contains(text)) return true;
        }
        return false;
    }
}
