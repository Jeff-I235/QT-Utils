package com.qtutils.client.features.end.zealot;

import com.qtutils.client.featuremanager.core.Guard;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Outlines, in green, the next item to click in a menu while the tracker still needs a value from
 * it, so new players can follow a prompt without knowing the menus. {@link GuideSteps} picks the
 * items; nothing is clicked for the player. The outlines stop once the value has been read.
 */
final class PromptGuideScreen {

    private static final int PANEL_WIDTH = 176;
    private static final int PANEL_BASE_HEIGHT = 114;
    private static final int SLOT_SIZE = 18;
    private static final int SLOTS_PER_ROW = 9;
    //The green of the prompts' accept buttons, brightened to stand out on the menu
    private static final int COLOR_GUIDE = 0xFF55FF55;

    private final Supplier<Set<String>> missing;

    /**
     * Creates the guide.
     *
     * @param missing the ids of the values still missing and not dismissed
     */
    PromptGuideScreen(Supplier<Set<String>> missing) {
        this.missing = missing;
    }

    //Hooks the outline drawing into every screen
    void register(Guard guard) {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
                ScreenEvents.afterExtract(screen).register(
                        (current, graphics, mouseX, mouseY, tickProgress) -> guard.run(() -> draw(current, graphics))));
    }

    /**
     * Outlines the guide's items in the open menu, if it holds a step.
     *
     * @param screen   the open screen
     * @param graphics the 26.2 GUI graphics extractor
     */
    private void draw(Screen screen, GuiGraphicsExtractor graphics) {
        if (!(screen instanceof AbstractContainerScreen<?> container)) return;
        Set<String> needed = missing.get();
        String title = screen.getTitle().getString();
        if (!GuideSteps.mayHoldStep(title, needed)) return;
        List<GuideSteps.Item> items = new ArrayList<>();
        List<Slot> all = container.getMenu().slots;
        for (int i = 0; i < all.size(); i++) {
            Slot slot = all.get(i);
            if (slot.container instanceof Inventory || !slot.hasItem()) continue;
            items.add(new GuideSteps.Item(i, slot.getItem().getHoverName().getString()));
        }
        List<Integer> slots = GuideSteps.slotsToOutline(title, items, needed);
        if (slots.isEmpty()) return;

        AbstractContainerMenu menu = container.getMenu();
        int containerSlots = 0;
        for (Slot slot : menu.slots) {
            if (!(slot.container instanceof Inventory)) containerSlots++;
        }
        //Hypixel menus use the chest layout, whose panel is centered on the screen
        int rows = containerSlots / SLOTS_PER_ROW;
        int left = (screen.width - PANEL_WIDTH) / 2;
        int top = (screen.height - (PANEL_BASE_HEIGHT + rows * SLOT_SIZE)) / 2;
        for (int index : slots) {
            Slot slot = menu.slots.get(index);
            BestiaryScreen.outline(graphics, left + slot.x, top + slot.y, COLOR_GUIDE);
        }
    }
}
