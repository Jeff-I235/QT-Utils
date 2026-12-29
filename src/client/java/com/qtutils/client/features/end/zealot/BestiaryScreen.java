package com.qtutils.client.features.end.zealot;

import com.qtutils.client.featuremanager.core.Guard;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Reads Bestiary menus the player has opened and outlines the items still to visit. It only looks
 * and draws: it never clicks, opens or closes anything.
 */
final class BestiaryScreen {

    private static final int PANEL_WIDTH = 176;
    private static final int PANEL_BASE_HEIGHT = 114;
    private static final int SLOT_SIZE = 18;
    private static final int ITEM_SIZE = 16;
    private static final int SLOTS_PER_ROW = 9;
    private static final int COLOR_NEEDED = 0xFFFFD800;
    private static final int COLOR_RECORDED = 0xFF35E045;

    private final BestiaryCheckpoint checkpoint;
    private final BooleanSupplier active;

    /**
     * Creates the reader.
     *
     * @param checkpoint the checkpoint to fill and show
     * @param active     tells whether checkpoints are currently wanted
     */
    BestiaryScreen(BestiaryCheckpoint checkpoint, BooleanSupplier active) {
        this.checkpoint = checkpoint;
        this.active = active;
    }

    //Hooks the outline drawing into every screen. Call once.
    void register(Guard guard) {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
                ScreenEvents.afterExtract(screen).register(
                        (current, graphics, mouseX, mouseY, tickProgress) -> guard.run(() -> draw(current, graphics))));
    }

    /**
     * Returns the title of the open container menu.
     *
     * @param client the client
     * @return the title, or an empty string if no container menu is open
     */
    String openTitle(Minecraft client) {
        Screen screen = client.gui.screen();
        if (!(screen instanceof AbstractContainerScreen<?>)) return "";
        Component title = screen.getTitle();
        return title.getString();
    }

    /**
     * Returns the items of the open container menu, without the player's own inventory.
     *
     * @param client the client
     * @return the items, empty if no container menu is open
     */
    List<BestiaryCheckpoint.Entry> openEntries(Minecraft client) {
        Screen screen = client.gui.screen();
        if (!(screen instanceof AbstractContainerScreen<?> container)) return List.of();
        return entries(container);
    }

    /**
     * Converts a menu's items to plain text.
     *
     * @param screen the menu screen
     * @return the items
     */
    static List<BestiaryCheckpoint.Entry> entries(AbstractContainerScreen<?> screen) {
        List<BestiaryCheckpoint.Entry> entries = new ArrayList<>();
        AbstractContainerMenu menu = screen.getMenu();
        int index = 0;
        for (Slot slot : menu.slots) {
            int current = index++;
            if (slot.container instanceof Inventory) continue;
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) continue;
            Component hoverName = stack.getHoverName();
            String name = hoverName.getString();
            List<String> lines = new ArrayList<>();
            ItemLore lore = stack.get(DataComponents.LORE);
            if (lore != null) {
                for (Component line : lore.lines()) {
                    lines.add(line.getString());
                }
            }
            entries.add(new BestiaryCheckpoint.Entry(current, name, lines));
        }
        return entries;
    }

    /**
     * Outlines the items that lead to menus the checkpoint needs: yellow until read, then green.
     *
     * @param screen   the screen being drawn
     * @param graphics the graphics extractor
     */
    private void draw(Screen screen, GuiGraphicsExtractor graphics) {
        if (!active.getAsBoolean()) return;
        if (!(screen instanceof AbstractContainerScreen<?> container)) return;
        String title = screen.getTitle().getString();
        if (!BestiaryCheckpoint.mayLeadOn(title)) return;
        List<BestiaryCheckpoint.Entry> entries = entries(container);
        BestiaryCheckpoint.Page page = BestiaryCheckpoint.pageOf(title, entries);
        if (page != BestiaryCheckpoint.Page.ROOT && page != BestiaryCheckpoint.Page.THE_END) return;

        AbstractContainerMenu menu = container.getMenu();
        int containerSlots = 0;
        for (Slot slot : menu.slots) {
            if (!(slot.container instanceof Inventory)) containerSlots++;
        }
        //Bestiary menus use the chest layout, whose panel is centered on the screen
        int rows = containerSlots / SLOTS_PER_ROW;
        int left = (screen.width - PANEL_WIDTH) / 2;
        int top = (screen.height - (PANEL_BASE_HEIGHT + rows * SLOT_SIZE)) / 2;

        for (BestiaryCheckpoint.Entry entry : entries) {
            String name = BestiaryCheckpoint.familyName(entry.name());
            Boolean recorded = recordedState(page, name);
            if (recorded == null) continue;
            Slot slot = menu.slots.get(entry.slot());
            int color = recorded ? COLOR_RECORDED : COLOR_NEEDED;
            outline(graphics, left + slot.x, top + slot.y, color);
        }
    }

    /**
     * Tells whether an item needs an outline, and in which state.
     *
     * @param page the open menu
     * @param name the item's family name
     * @return {@code null} for no outline, otherwise whether its data has been recorded
     */
    private Boolean recordedState(BestiaryCheckpoint.Page page, String name) {
        if (page == BestiaryCheckpoint.Page.ROOT) {
            boolean leadsToEnd = name.equals(BestiaryCheckpoint.Page.THE_END.label());
            return leadsToEnd ? checkpoint.isFinished() : null;
        }
        if (name.equals(BestiaryCheckpoint.Page.ENDERMITE.label())) {
            return checkpoint.isRecorded(BestiaryCheckpoint.Page.ENDERMITE);
        }
        if (name.equals(BestiaryCheckpoint.Page.ZEALOT.label())) {
            return checkpoint.isRecorded(BestiaryCheckpoint.Page.ZEALOT);
        }
        return null;
    }

    /**
     * Draws a two pixel frame just inside a slot.
     *
     * @param graphics the graphics extractor
     * @param x        the item's left edge
     * @param y        the item's top edge
     * @param color    the frame color
     */
    static void outline(GuiGraphicsExtractor graphics, int x, int y, int color) {
        int left = x - 1;
        int top = y - 1;
        int right = x + ITEM_SIZE + 1;
        int bottom = y + ITEM_SIZE + 1;
        graphics.fill(left, top, right, top + 2, color);
        graphics.fill(left, bottom - 2, right, bottom, color);
        graphics.fill(left, top + 2, left + 2, bottom - 2, color);
        graphics.fill(right - 2, top + 2, right, bottom - 2, color);
    }
}
