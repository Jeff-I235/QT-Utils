package com.qtutils.client.features.end.zealot;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Decides which menu items to outline so a player can find a value the tracker still needs, one
 * click at a time. Each missing value has a path through Hypixel's menus; this picks the next step
 * from the menu that is open. No game code, so it can be tested on recorded menus.
 */
final class GuideSteps {

    //Prompt id for Combat Wisdom on the tab list
    static final String COMBAT_WISDOM = "combat_wisdom";
    //Prompt id for the Bestiary coin bonus
    static final String BESTIARY = "bestiary";
    //Prompt id for the Pets menu
    static final String PETS = "pets";
    //Prompt id for the Accessory Bag
    static final String ACCESSORIES = "accessories";
    //Prompt id for the Midas Touch attribute
    static final String MIDAS = "midas";
    //Prompt id for the Special Zealot pity tab widget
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
     * Tells from its title alone whether a menu can hold a step, so the items of any other are not looked at.
     *
     * @param title   the menu title
     * @param missing the ids of the values still missing and not dismissed
     * @return {@code false} if {@link #slotsToOutline} finds nothing in it, whatever is in the menu
     */
    static boolean mayHoldStep(String title, Set<String> missing) {
        boolean wisdom = missing.contains(COMBAT_WISDOM);
        boolean pity = missing.contains(PITY_WIDGET);
        if ((wisdom || pity) && (title.equals("Tablist Widgets") || title.startsWith("Widgets in "))) return true;
        if (wisdom && (title.startsWith("Stats Widget Settings") || title.startsWith("Shown Stats Setting"))) return true;
        if (pity && (title.startsWith("Pity Widget Settings") || title.startsWith("Shown Pity Setting"))) return true;
        return missing.contains(BESTIARY) && title.equals("Bestiary")
                || missing.contains(PETS) && title.endsWith("Pets")
                || missing.contains(ACCESSORIES) && title.contains("Accessory Bag")
                || missing.contains(MIDAS) && title.contains("Attribute");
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
     * The path to the Special Zealots pity line on the tab list: Tablist Widgets, Widgets in The End,
     * Pity Widget (right-click), Shown Pity, The End Pity Trackers, Special Zealots. The next page is
     * outlined while the widget is not on the page.
     *
     * @param title the menu title
     * @param items the menu items
     * @param slots the slots to outline, added to
     */
    private static void pityWidget(String title, List<Item> items, List<Integer> slots) {
        if (title.equals("Tablist Widgets")) {
            addContaining(items, "Widgets in The End", slots);
        } else if (title.equals("Widgets in The End")) {
            if (hasContaining(items, "Pity Widget")) {
                addContaining(items, "Pity Widget", slots);
            } else {
                addExact(items, NEXT_PAGE, slots);
            }
        } else if (title.startsWith("Widgets in ")) {
            addExact(items, GO_BACK, slots);
        } else if (title.startsWith("Pity Widget Settings")) {
            addContaining(items, "Shown Pity", slots);
        } else if (title.startsWith("Shown Pity Setting")) {
            if (hasContaining(items, "Special Zealots")) {
                addContaining(items, "Special Zealots", slots);
            } else {
                addContaining(items, "The End Pity Trackers", slots);
            }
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
