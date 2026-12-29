package com.qtutils.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.qtutils.client.features.lists.Keybind;
import com.qtutils.client.features.lists.KeybindHooks;
import com.qtutils.client.features.lists.ListStore;
import com.qtutils.client.features.lists.Waypoint;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ScreenLayout;
import com.qtutils.client.gui.model.ScrollState;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * The lists window: the player's keybinds, waypoints and players, each a table on a tab of its own. It looks like the
 * settings window. Everything is saved as it is changed, in {@link ListStore}.
 */
public final class ListsScreen extends Screen implements ListHost {

    //The tabs, in order
    public enum Tab {
        KEYBINDS("Keybinds"), WAYPOINTS("Waypoints"), PLAYERS("Players");

        private final String title;

        Tab(String title) {
            this.title = title;
        }
    }

    //What is drawn at one height of the table
    private record Placed(ListTab.Line line, Rect area) {}

    private static final int NARROWEST_SIDEBAR = 100;
    private static final int LINE_HEIGHT = 20;
    private static final int HEAD_HEIGHT = 18;
    private static final int FILTER_HEIGHT = 24;
    private static final int FILTER_WIDTH = 130;
    private static final int HEADING_HEIGHT = 18;
    private static final int PAD = 4;
    private static final int BAR_WIDTH = 3;
    private static final int ADD_WIDTH = 86;
    private static final int ADD_HEIGHT = 16;
    private static final int SCROLL_STEP = 20;
    private static final int MENU_ITEM = 14;
    private static final int MENU_MOST = 10;
    private static final long LIT_MILLIS = 2_000;
    private static final int KEY_F = 70;
    private static final int LEFT_BUTTON = 0;

    private final Screen parent;
    private final Map<Tab, ListTab> tabs = new EnumMap<>(Tab.class);
    private final ScrollState scroll = new ScrollState();
    private final List<Placed> placed = new ArrayList<>();
    private Tab tab;
    private UiContext ui;
    private ColorPopup colorPopup;
    private TextField search;
    private String query = "";
    private ScreenLayout layout;
    private float scale = 1f;
    private int titleWidth;
    private Rect[] tabPlaces;
    private Rect[] columns;
    private ListCell filter;
    private Rect table = Rect.EMPTY;
    private int addTop;
    //A line to go to when the window opens, and whether its name or its next cell gets the keyboard
    private Object target;
    private Object lit;
    private long litUntil;
    //The keybind that is waiting for a key, and a modifier that was pressed and may turn out to be that key
    private Keybind capturing;
    private String heldModifier;
    private Menu menu;
    private boolean draggingBar;
    private int dragGrab;

    /**
     * Makes the window.
     *
     * @param parent the screen to go back to on close, or {@code null} for the game
     * @param tab    the tab it opens on
     */
    public ListsScreen(Screen parent, Tab tab) {
        super(Component.literal("QTUtils Lists"));
        this.parent = parent;
        this.tab = tab;
    }

    /**
     * Makes the window open on one line, with the cell after its name ready to be typed in.
     *
     * @param tab   the tab the line is on
     * @param entry what the line is about
     * @return the screen
     */
    public static ListsScreen forEntry(Tab tab, Object entry) {
        ListsScreen screen = new ListsScreen(null, tab);
        screen.target = entry;
        return screen;
    }

    @Override
    protected void init() {
        int island = tabs.get(Tab.WAYPOINTS) instanceof WaypointTab before ? before.chosen() : -1;
        if (ui != null) ui.clearFocus();
        capturing = null;
        menu = null;
        ui = new UiContext(this.font, () -> { }, this::rebuild, ListStore.shared()::save);
        colorPopup = new ColorPopup(ui);
        ui.setColorHost(this::openColorPopup);
        scale = GuiTheme.current().textScale();
        layout = ScreenLayout.of(windowWidth(), windowHeight(), NARROWEST_SIDEBAR);
        tabs.clear();
        tabs.put(Tab.KEYBINDS, new KeybindTab(ui, this));
        WaypointTab waypoints = new WaypointTab(ui, this, this::rebuild);
        if (island >= 0) waypoints.choose(island);
        if (target instanceof Waypoint waypoint) waypoints.show(waypoint);
        tabs.put(Tab.WAYPOINTS, waypoints);
        tabs.put(Tab.PLAYERS, new PlayerTab(ui, this));

        titleWidth = this.font.width(title()) + 26;
        tabPlaces = new Rect[Tab.values().length];
        int x = layout.bar().x() + titleWidth + 2;
        for (Tab each : Tab.values()) {
            int width = this.font.width(each.title) + 14;
            tabPlaces[each.ordinal()] = new Rect(x, layout.bar().y() + 2, width, layout.bar().h() - 2);
            x += width;
        }
        search = new TextField(ui, 40, text -> { }).hint("search").clearOnEscape();
        search.setText(query);
        search.onChange(text -> {
            query = text;
            rebuild();
        });
        search.setBounds(layout.search());
        rebuild();
        if (target != null) {
            goTo(target, 1);
            target = null;
        }
    }

    private static Component title() {
        return Component.literal("QTUtils Lists").withStyle(ChatFormatting.BOLD);
    }

    private int windowWidth() {
        return Math.round(this.width / scale);
    }

    private int windowHeight() {
        return Math.round(this.height / scale);
    }

    private ListTab shown() {
        return tabs.get(tab);
    }

    //Under the bar
    private Rect body() {
        Rect panel = layout.panel();
        return new Rect(panel.x(), layout.bar().bottom(), panel.w(), panel.bottom() - layout.bar().bottom());
    }

    //Makes the lines again and places them. An edit going on in the table is finished first
    private void rebuild() {
        if (ui.focused() != search) ui.clearFocus();
        colorPopup.close();
        menu = null;
        ListTab current = shown();
        Rect body = body();
        filter = current.filter();
        int top = body.y();
        if (filter != null) {
            int label = this.font.width(current.filterLabel()) + 8;
            filter.layout(new Rect(body.x() + 10 + label, top, FILTER_WIDTH, FILTER_HEIGHT));
            top += FILTER_HEIGHT;
        }
        columns = current.places(new Rect(body.x() + PAD, top, body.w() - PAD - BAR_WIDTH - 3, 0));
        top += HEAD_HEIGHT;
        table = new Rect(body.x(), top, body.w(), body.bottom() - top - 1);

        placed.clear();
        int y = table.y();
        for (ListTab.Line line : current.lines(query)) {
            if (line.heading() != null) y += HEADING_HEIGHT;
            Rect area = new Rect(table.x(), y, table.w(), LINE_HEIGHT);
            for (int i = 0; i < columns.length; i++) {
                line.cells().get(i).layout(new Rect(columns[i].x() + 1, y, columns[i].w() - 3, LINE_HEIGHT));
            }
            placed.add(new Placed(line, area));
            y += LINE_HEIGHT;
        }
        if (placed.isEmpty()) y += LINE_HEIGHT;
        addTop = y + 6;
        scroll.setSizes(addTop + ADD_HEIGHT + 8 - table.y(), table.h());
    }

    private Rect addButton() {
        return shown().addLabel() == null ? Rect.EMPTY : new Rect(table.x() + 8, addTop, ADD_WIDTH, ADD_HEIGHT);
    }

    //Scrolls to a line, lights it up for a moment and starts typing in one of its cells
    private void goTo(Object entry, int cellsAfterFirst) {
        for (Placed each : placed) {
            if (each.line().entry() != entry) continue;
            scroll.scrollTo(each.area().y() - table.y() - (table.h() - LINE_HEIGHT) / 2);
            lit = entry;
            litUntil = System.currentTimeMillis() + LIT_MILLIS;
            if (each.line().cells().get(shown().firstCell() + cellsAfterFirst) instanceof ListCell.Text text) text.field().focus();
        }
    }

    private void addLine() {
        ui.clearFocus();
        //A search could hide the new line
        if (!query.isEmpty()) search.setText("");
        Object entry = shown().add();
        ListStore.shared().save();
        rebuild();
        goTo(entry, 0);
    }

    @Override
    public void remove(Object entry) {
        shown().remove(entry);
        ListStore.shared().save();
        rebuild();
    }

    private void show(Tab chosen) {
        if (chosen == tab) return;
        ui.clearFocus();
        tab = chosen;
        scroll.scrollTo(0);
        rebuild();
    }

    //Turns a place in the scrolled table into one in the window
    private Rect inWindow(Rect area) {
        return new Rect(area.x(), area.y() - scroll.offset(), area.w(), area.h());
    }

    private void openColorPopup(String title, IntSupplier getter, IntConsumer setter, BooleanSupplier changed, Runnable reset, Rect anchor) {
        colorPopup.open(title, getter, setter, changed, reset, inWindow(anchor), windowWidth(), windowHeight());
    }

    //--- The drop-down list ---

    //An open list: where it is, what is in it, and how far it is scrolled in items
    private static final class Menu {
        private Rect area;
        private List<String> options;
        private int selected;
        private int first;
        private IntConsumer pick;

        private int count() {
            return Math.min(MENU_MOST, options.size());
        }

        private int itemAt(double x, double y) {
            if (!area.contains(x, y)) return -1;
            int index = first + ((int) y - area.y() - 1) / MENU_ITEM;
            return index < options.size() ? index : -1;
        }

        private void scrollTo(int item) {
            first = Math.max(0, Math.min(options.size() - count(), item));
        }
    }

    @Override
    public void openMenu(Rect anchor, List<String> options, int selected, IntConsumer pick) {
        ui.clearFocus();
        Menu opened = new Menu();
        opened.options = options;
        opened.selected = selected;
        opened.pick = pick;
        //The filter above the table does not scroll with it
        Rect at = anchor.y() < table.y() ? anchor : inWindow(anchor);
        int height = opened.count() * MENU_ITEM + 2;
        int y = at.bottom() - 1;
        if (y + height > windowHeight()) y = at.y() + 1 - height;
        opened.area = new Rect(at.x(), y, at.w(), height);
        opened.scrollTo(selected - MENU_MOST / 2);
        menu = opened;
    }

    private void drawMenu(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (menu == null) return;
        Rect area = menu.area;
        ui.box(graphics, area, ui.color(ThemeColor.FIELD), ui.color(ThemeColor.ACCENT));
        int hovered = menu.itemAt(mouseX, mouseY);
        for (int i = 0; i < menu.count(); i++) {
            int index = menu.first + i;
            int y = area.y() + 1 + i * MENU_ITEM;
            if (index == hovered || index == menu.selected) {
                int alpha = index == hovered ? 0xFF : 0x55;
                graphics.fill(area.x() + 1, y, area.right() - 1, y + MENU_ITEM, GuiTheme.withAlpha(ui.color(ThemeColor.ACCENT), alpha));
            }
            graphics.text(this.font, this.font.plainSubstrByWidth(menu.options.get(index), area.w() - 10), area.x() + 4, y + 3,
                    ui.color(ThemeColor.TEXT), false);
        }
        if (menu.options.size() > menu.count()) {
            int track = area.h() - 2;
            int thumb = track * menu.count() / menu.options.size();
            int top = area.y() + 1 + (track - thumb) * menu.first / (menu.options.size() - menu.count());
            graphics.fill(area.right() - 3, top, area.right() - 1, top + thumb, GuiTheme.lighten(ui.color(ThemeColor.ACCENT), 0.4f));
        }
    }

    //--- Waiting for a key ---

    @Override
    public void capture(Keybind bind) {
        ui.clearFocus();
        capturing = bind;
        heldModifier = null;
    }

    @Override
    public boolean isCapturing(Keybind bind) {
        return capturing == bind;
    }

    private void take(String key, int modifiers) {
        capturing.setKey(key, modifiers);
        capturing = null;
        ListStore.shared().save();
    }

    //--- Drawing ---

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, ui.color(ThemeColor.SCRIM));
        graphics.pose().pushMatrix();
        graphics.pose().scale(scale, scale);
        int x = (int) Math.floor(mouseX / scale);
        int y = (int) Math.floor(mouseY / scale);
        //Nothing lights up under an open list or color picker
        boolean covered = menu != null || colorPopup.isOpen();
        String tip = drawWindow(graphics, covered ? -1 : x, covered ? -1 : y);
        drawMenu(graphics, x, y);
        colorPopup.render(graphics, x, y);
        graphics.pose().popMatrix();
        if (tip != null) graphics.setTooltipForNextFrame(this.font, Component.literal(tip), mouseX, mouseY);
    }

    private String drawWindow(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Rect panel = layout.panel();
        graphics.fill(panel.x(), panel.y(), panel.right(), panel.bottom(), ui.color(ThemeColor.PAGE));
        drawBar(graphics, mouseX, mouseY);
        ListTab current = shown();
        if (filter != null) {
            graphics.text(this.font, current.filterLabel(), table.x() + 10, layout.bar().bottom() + 8, ui.color(ThemeColor.TEXT_DIM), false);
            filter.render(graphics, mouseX, mouseY);
        }
        drawHead(graphics, current);
        String tip = drawTable(graphics, current, mouseX, mouseY);
        drawScrollbar(graphics);
        graphics.outline(panel.x(), panel.y(), panel.w(), panel.h(), ui.color(ThemeColor.BORDER));
        return tip;
    }

    private void drawBar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Rect bar = layout.bar();
        graphics.fill(bar.x(), bar.y(), bar.right(), bar.bottom(), ui.color(ThemeColor.BAR));
        for (int row = 0; row < bar.h(); row++) {
            int right = bar.x() + titleWidth - row * ScreenLayout.TAB_SLANT / bar.h();
            graphics.fill(bar.x(), bar.y() + row, right, bar.y() + row + 1, ui.color(ThemeColor.BAR_TAB));
        }
        int textY = bar.y() + (bar.h() - this.font.lineHeight) / 2 + 1;
        graphics.text(this.font, title(), bar.x() + 10, textY, ui.color(ThemeColor.TEXT));
        for (Tab each : Tab.values()) {
            Rect place = tabPlaces[each.ordinal()];
            boolean open = each == tab;
            if (open) {
                graphics.fill(place.x(), place.y(), place.right(), bar.bottom(), ui.color(ThemeColor.PAGE));
                graphics.fill(place.x(), place.y(), place.right(), place.y() + 2, GuiTheme.lighten(ui.color(ThemeColor.ACCENT), 0.4f));
            } else if (place.contains(mouseX, mouseY)) {
                graphics.fill(place.x(), place.y(), place.right(), bar.bottom(), ui.color(ThemeColor.BAR_TAB));
            }
            graphics.text(this.font, each.title, place.x() + 7, textY, ui.color(ThemeColor.TEXT));
        }
        search.render(graphics, mouseX, mouseY);
    }

    private void drawHead(GuiGraphicsExtractor graphics, ListTab current) {
        int top = columns[0].y();
        graphics.fill(table.x(), top, table.right(), top + HEAD_HEIGHT - 1, ui.color(ThemeColor.SIDEBAR));
        graphics.fill(table.x(), top + HEAD_HEIGHT - 1, table.right(), top + HEAD_HEIGHT, ui.color(ThemeColor.BORDER));
        List<ListTab.Column> heads = current.columns();
        for (int i = 0; i < heads.size(); i++) {
            ListTab.Column head = heads.get(i);
            int x = columns[i].x() + (head.centered() ? (columns[i].w() - this.font.width(head.title())) / 2 : 5);
            graphics.text(this.font, head.title(), x, top + 5, ui.color(ThemeColor.TEXT_DIM), false);
        }
    }

    //Draws the lines and the button under them, and returns the tip of the cell under the cursor
    private String drawTable(GuiGraphicsExtractor graphics, ListTab current, int mouseX, int mouseY) {
        String tip = null;
        int offset = scroll.offset();
        int worldY = table.contains(mouseX, mouseY) ? mouseY + offset : -1;
        graphics.enableScissor(table.x(), table.y(), table.right(), table.bottom());
        graphics.pose().pushMatrix();
        graphics.pose().translate(0f, (float) -offset);
        for (int i = 0; i < placed.size(); i++) {
            Placed each = placed.get(i);
            Rect area = each.area();
            if (area.bottom() - offset < table.y() || area.y() - HEADING_HEIGHT - offset > table.bottom()) continue;
            if (each.line().heading() != null) {
                Component heading = Component.literal(each.line().heading()).withStyle(ChatFormatting.BOLD);
                graphics.text(this.font, heading, area.x() + 10, area.y() - HEADING_HEIGHT + 6, ui.color(ThemeColor.TEXT));
            }
            drawLineBack(graphics, each, i, area.contains(mouseX, worldY));
            for (ListCell cell : each.line().cells()) {
                cell.render(graphics, mouseX, worldY);
                if (cell.bounds.contains(mouseX, worldY)) tip = cell.tooltip();
            }
        }
        if (placed.isEmpty()) {
            String text = query.isBlank() ? current.emptyText() : "Nothing matches your search.";
            graphics.text(this.font, text, table.x() + 10, table.y() + 7, ui.color(ThemeColor.TEXT_DIM), false);
        }
        Rect add = addButton();
        if (add != Rect.EMPTY) ui.button(graphics, add, current.addLabel(), add.contains(mouseX, worldY), true);
        graphics.pose().popMatrix();
        graphics.disableScissor();
        return tip;
    }

    private void drawLineBack(GuiGraphicsExtractor graphics, Placed each, int index, boolean hovered) {
        Rect area = each.area();
        int accent = ui.color(ThemeColor.ACCENT);
        int fill = index % 2 == 1 ? GuiTheme.withAlpha(ui.color(ThemeColor.TEXT), 0x08) : 0;
        if (hovered) fill = GuiTheme.withAlpha(accent, 0x30);
        long left = litUntil - System.currentTimeMillis();
        if (each.line().entry() == lit && left > 0) fill = GuiTheme.withAlpha(accent, (int) Math.max(0x30, 0x90 * left / LIT_MILLIS));
        if (fill != 0) graphics.fill(area.x() + 1, area.y(), area.right() - 1, area.bottom(), fill);
    }

    private Rect barTrack() {
        return new Rect(table.right() - BAR_WIDTH - 2, table.y() + 2, BAR_WIDTH, table.h() - 4);
    }

    private void drawScrollbar(GuiGraphicsExtractor graphics) {
        if (!scroll.isScrollable()) return;
        Rect track = barTrack();
        graphics.fill(track.x(), track.y(), track.right(), track.bottom(), ui.color(ThemeColor.TRACK));
        int top = track.y() + scroll.thumbTop(track.h());
        graphics.fill(track.x(), top, track.right(), top + scroll.thumbHeight(track.h()), GuiTheme.lighten(ui.color(ThemeColor.ACCENT), 0.2f));
    }

    //--- Mouse and keyboard ---

    private MouseButtonEvent inWindow(MouseButtonEvent event) {
        return new MouseButtonEvent(event.x() / scale, event.y() / scale, event.buttonInfo());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent screenEvent, boolean doubleClick) {
        if (capturing != null) {
            //A left click is for the menu, so it only stops the waiting
            if (screenEvent.button() != LEFT_BUTTON) {
                take(KeybindHooks.nameOf(screenEvent.button()), screenEvent.modifiers());
                return true;
            }
            capturing = null;
        }
        TextField before = ui.focused();
        if (before != null) before.clearHit();
        press(inWindow(screenEvent), doubleClick);
        //A press that did not land on the field being edited finishes the edit
        if (before != null && ui.focused() == before && !before.wasHit()) ui.clearFocus();
        return true;
    }

    private void press(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x();
        double y = event.y();
        if (menu != null) {
            Menu open = menu;
            menu = null;
            int item = open.itemAt(x, y);
            if (item >= 0 && event.button() == LEFT_BUTTON) open.pick.accept(item);
            return;
        }
        if (colorPopup.isOpen()) {
            if (!colorPopup.mouseClicked(event, doubleClick)) colorPopup.close();
            return;
        }
        if (event.button() != LEFT_BUTTON || !layout.panel().contains(x, y)) return;
        if (search.mouseClicked(event, doubleClick)) return;
        for (Tab each : Tab.values()) {
            if (tabPlaces[each.ordinal()].contains(x, y)) {
                show(each);
                return;
            }
        }
        if (filter != null && filter.bounds.contains(x, y) && filter.mouseClicked(event, doubleClick)) return;
        if (scroll.isScrollable() && barTrack().inset(-3, 0, -3, 0).contains(x, y)) {
            Rect track = barTrack();
            int thumb = scroll.thumbTop(track.h());
            int grab = (int) y - track.y() - thumb;
            draggingBar = true;
            dragGrab = grab >= 0 && grab < scroll.thumbHeight(track.h()) ? grab : scroll.thumbHeight(track.h()) / 2;
            scroll.scrollToThumb((int) y - track.y() - dragGrab, track.h());
            return;
        }
        if (!table.contains(x, y)) return;
        MouseButtonEvent world = new MouseButtonEvent(x, y + scroll.offset(), event.buttonInfo());
        if (addButton().contains(world.x(), world.y())) {
            addLine();
            return;
        }
        for (Placed each : placed) {
            if (!each.area().contains(world.x(), world.y())) continue;
            for (ListCell cell : each.line().cells()) {
                if (cell.bounds.contains(world.x(), world.y()) && cell.mouseClicked(world, doubleClick)) return;
            }
            return;
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent screenEvent, double dx, double dy) {
        MouseButtonEvent event = inWindow(screenEvent);
        if (colorPopup.isDragging()) colorPopup.mouseDragged(event);
        else if (draggingBar) scroll.scrollToThumb((int) event.y() - barTrack().y() - dragGrab, barTrack().h());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingBar = false;
        colorPopup.mouseReleased();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (menu != null) {
            menu.scrollTo(menu.first - (int) Math.signum(scrollY));
            return true;
        }
        //The color picker is tied to a line, which moves
        colorPopup.close();
        scroll.scrollBy((int) Math.round(-scrollY * SCROLL_STEP));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (capturing != null) {
            String key = InputConstants.getKey(event).getName();
            if (event.isEscape()) take("", 0);
            //Ctrl can be the start of Ctrl+E, so it only counts by itself once it comes up again
            else if (Keybind.isModifier(key)) heldModifier = key;
            else take(key, event.modifiers());
            return true;
        }
        TextField editing = ui.focused();
        if (editing != null && editing.keyPressed(event)) return true;
        if (event.isEscape() && (menu != null || colorPopup.isOpen())) {
            menu = null;
            colorPopup.close();
            return true;
        }
        if (event.hasControlDown() && event.key() == KEY_F) {
            search.focus();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (capturing != null && heldModifier != null && heldModifier.equals(InputConstants.getKey(event).getName())) {
            take(heldModifier, event.modifiers());
            return true;
        }
        return super.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        TextField editing = ui.focused();
        if (editing != null && editing.charTyped(event)) return true;
        return super.charTyped(event);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) this.minecraft.gui.setScreen(parent);
    }

    //Also when something else closes it, such as a warp to another lobby
    @Override
    public void removed() {
        if (ui != null) ui.clearFocus();
        ListStore.shared().dropBlank();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
