package com.qtutils.client.gui;

import com.qtutils.client.QTUtilsClient;
import com.qtutils.client.config.ConfigManager;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.gui.model.FoldState;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.KonamiTracker;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.RiskTag;
import com.qtutils.client.gui.model.ScreenLayout;
import com.qtutils.client.gui.model.ScrollState;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * The QTUtils settings window: a top bar with a search box, a sidebar listing every page under its
 * group (and under a subgroup inside it, such as End, then Golem, then Helper GUIs), and the
 * selected page. Every color comes from {@link GuiTheme}, and what
 * is behind the sidebar and page from a {@link PanelBackground}, so the look can be changed
 * without touching this class.
 */
public class QTUtilsConfigScreen extends Screen {

    private static final int HEADING_HEIGHT = 16;
    private static final int HEADING_GAP = 6;
    private static final int ITEM_HEIGHT = 16;
    private static final int ITEM_INDENT = 22;
    //How much further in a page under a subgroup sits
    private static final int NEST_INDENT = 10;
    private static final int SCROLL_STEP = 20;
    private static final int BAR_WIDTH = 3;
    private static final int ROW_SCROLLBAR_SPACE = 10;
    private static final float TITLE_SCALE = 1.5f;
    //How long the row the GUI editor asked for stays lit
    private static final long LIT_MILLIS = 2_000;
    private static final int KEY_F = 70;
    private static final int KEY_ESCAPE = 256;
    //Where a foldable heading's name starts, after its arrow
    private static final int HEADING_FOLD_INDENT = 14;
    //The + and - buttons on the About line
    private static final int FOLD_BUTTON = 12;

    private static PanelBackground background = PanelBackground.SOLID;
    //What is folded in the sidebar
    private static final FoldState FOLDS = FoldState.current();

    private final Screen parent;
    private final List<Page> pages = new ArrayList<>();
    private final List<Page> shownPages = new ArrayList<>();
    private final List<SideLine> sideLines = new ArrayList<>();
    private final ScrollState pageScroll = new ScrollState();
    private final ScrollState sideScroll = new ScrollState();
    private final KonamiTracker konami = new KonamiTracker();

    private UiContext ui;
    private ColorPopup colorPopup;
    private ScreenLayout layout;
    private float scale = 1f;
    private TextField searchField;
    private Page selected;
    //The page that was open last, kept while the game runs so the window opens on it again; a restart opens About
    private static String selectedKey;
    private String searchQuery = "";
    private List<Row> shownRows = List.of();
    private List<FormattedCharSequence> descriptionLines = List.of();
    private int headerHeight;
    private Rect content = Rect.EMPTY;
    private boolean secretUnlocked;
    private boolean jumpToSecret;
    //Whether this window has the recorder page, which only /qt record asks for
    private boolean showRecorder;
    //The setting or feature to go to when the window opens, or null
    private Object target;
    private Row litRow;
    private long litUntil;
    private Drag drag = Drag.NONE;
    private int dragGrab;
    //What to show beside the cursor this frame, set while the window is drawn
    private String pendingTip;

    private enum Drag { NONE, PAGE_BAR, SIDE_BAR }

    private enum LineKind { HEADING, SUBHEADING, PAGE }

    //foldKey is null for a line that cannot be folded; controls is true on the line that carries the + and - buttons
    private record SideLine(Page page, String label, LineKind kind, boolean nested, int y, int h, String foldKey,
                            boolean folded, boolean controls) {}

    /**
     * Constructs the main QTUtils settings screen.
     *
     * @param parent the previous screen to return to on close, or {@code null} when opened via command
     */
    public QTUtilsConfigScreen(Screen parent) {
        super(Component.literal("QTUtils Settings"));
        this.parent = parent;
    }

    /**
     * Makes the window with the recorder page added, open on it.
     *
     * @return the screen
     */
    public static QTUtilsConfigScreen forRecorder() {
        QTUtilsConfigScreen screen = new QTUtilsConfigScreen(null);
        screen.showRecorder = true;
        selectedKey = RecorderPage.KEY;
        return screen;
    }

    /**
     * Makes the window open on the switch of one thing, with its row lit for a moment.
     *
     * @param parent the screen to return to on close
     * @param target the setting, or the feature for its own switch
     * @return the screen
     */
    static QTUtilsConfigScreen forTarget(Screen parent, Object target) {
        QTUtilsConfigScreen screen = new QTUtilsConfigScreen(parent);
        screen.target = target;
        return screen;
    }

    /**
     * Replaces what is drawn behind the sidebar and the page, for example with an image.
     *
     * @param newBackground the background to use from the next time the window opens
     */
    public static void setBackground(PanelBackground newBackground) {
        background = newBackground == null ? PanelBackground.SOLID : newBackground;
    }

    /**
     * Builds the pages and places everything. Runs again when the window is resized, and keeps
     * the selected page, the search text and the scroll position.
     */
    @Override
    protected void init() {
        ui = new UiContext(this.font, this::themeCommitted, this::layoutPage);
        colorPopup = new ColorPopup(ui);
        ui.setColorHost(this::openColorPopup);
        //The text size scales the whole window, so it is laid out for a screen smaller or larger
        //by that factor and drawn and clicked through the same factor
        scale = GuiTheme.current().textScale();

        pages.clear();
        pages.add(new AboutPage(ui, this::openEditor, this::openList));
        for (Category category : Category.values()) {
            List<Page> inCategory = new ArrayList<>();
            for (Feature feature : QTUtilsClient.FEATURES.getByCategory(category)) {
                //One that needs another feature is on that one's page
                if (!feature.isSecret() && feature.getRequirement() == null) inCategory.addAll(pagesOf(feature));
            }
            pages.addAll(bySubgroup(inCategory));
        }
        pages.add(new ThemePage(ui));
        if (showRecorder) pages.add(new RecorderPage(ui, this::rebuildWidgets));
        //The secret pages are only there once the Konami Code was entered in this window
        List<Page> secretPages = new ArrayList<>();
        if (secretUnlocked) {
            for (Feature feature : QTUtilsClient.FEATURES.getFeatures()) {
                if (feature.isSecret()) secretPages.addAll(pagesOf(feature));
            }
            pages.addAll(secretPages);
        }
        layout = ScreenLayout.of(Math.round(this.width / scale), Math.round(this.height / scale), sidebarWidthFor());

        searchField = new TextField(ui, 40, text -> { }).hint("search").clearOnEscape();
        searchField.setText(searchQuery);
        searchField.onChange(query -> {
            searchQuery = query;
            refilter();
        });
        searchField.setBounds(layout.search());

        int keptScroll = pageScroll.offset();
        if (jumpToSecret && !secretPages.isEmpty()) {
            selectedKey = secretPages.get(0).key();
            keptScroll = 0;
        }
        jumpToSecret = false;
        litRow = null;
        for (Page page : pages) {
            if (target == null || !(page instanceof FeaturePage features) || features.rowOf(target) == null) continue;
            litRow = features.rowOf(target);
            selectedKey = page.key();
            FOLDS.expand(FoldState.groupKey(page.group()));
            if (page.subgroup() != null) FOLDS.expand(FoldState.subgroupKey(page.group(), page.subgroup()));
            break;
        }
        target = null;
        selected = null;
        for (Page page : pages) {
            if (page.key().equals(selectedKey)) selected = page;
        }
        if (selected == null && !pages.isEmpty()) selected = pages.get(0);
        refilter();
        pageScroll.scrollTo(keptScroll);
        if (litRow != null) showLitRow();
    }

    //Scrolls the page and the sidebar so the lit row and its page are in view
    private void showLitRow() {
        litUntil = System.currentTimeMillis() + LIT_MILLIS;
        Rect row = litRow.bounds();
        pageScroll.scrollTo(row.y() - content.y() - (content.h() - row.h()) / 2);
        for (SideLine line : sideLines) {
            if (line.page() == selected) sideScroll.scrollTo(line.y() - (layout.sidebarList().h() - line.h()) / 2);
        }
    }

    //One page for a feature, or one for each of its parts
    private List<Page> pagesOf(Feature feature) {
        if (feature.getParts().isEmpty()) return List.of(new FeaturePage(ui, feature));
        List<Page> parts = new ArrayList<>();
        for (Feature.Part part : feature.getParts()) parts.add(new FeaturePage(ui, feature, part));
        return parts;
    }

    //Keeps the order, but brings the pages of one subgroup together, where its first page was
    private static List<Page> bySubgroup(List<Page> pages) {
        Map<String, List<Page>> clusters = new LinkedHashMap<>();
        for (Page page : pages) {
            String key = page.subgroup() == null ? "page:" + page.key() : "subgroup:" + page.subgroup();
            clusters.computeIfAbsent(key, k -> new ArrayList<>()).add(page);
        }
        List<Page> ordered = new ArrayList<>();
        for (List<Page> cluster : clusters.values()) ordered.addAll(cluster);
        return ordered;
    }

    /**
     * Returns how wide the sidebar must be for its longest heading or entry.
     *
     * @return the width in window pixels
     */
    private int sidebarWidthFor() {
        int widest = 0;
        for (Page page : pages) {
            int indent = page.subgroup() == null ? ITEM_INDENT : ITEM_INDENT + NEST_INDENT;
            int tagReserve = page.risky() ? tagWidth() + this.font.width(" ") : 0;
            widest = Math.max(widest, indent + this.font.width(page.title()) + tagReserve + 14);
            if (page.subgroup() != null) widest = Math.max(widest, ITEM_INDENT + this.font.width(page.subgroup()) + 14);
            Component heading = Component.literal(page.group()).withStyle(ChatFormatting.BOLD);
            widest = Math.max(widest, HEADING_FOLD_INDENT + this.font.width(heading) + 14);
        }
        //Room for the + and - buttons beside About
        return Math.max(widest, 100);
    }

    private static Component riskTag() {
        return Component.literal(RiskTag.TEXT).withStyle(ChatFormatting.BOLD);
    }

    private int tagWidth() {
        return this.font.width(riskTag());
    }

    /**
     * Cuts a text to a width, ending with two dots when it was cut.
     *
     * @param text  the text
     * @param width the width available
     * @return the text, or its start with two dots
     */
    private String fit(String text, int width) {
        if (this.font.width(text) <= width) return text;
        return this.font.plainSubstrByWidth(text, Math.max(0, width - this.font.width(".."))) + "..";
    }

    /**
     * Shows the secret pages, plays a sound, and goes to the first one. Does nothing once unlocked.
     */
    private void unlockSecret() {
        if (secretUnlocked) return;
        secretUnlocked = true;
        jumpToSecret = true;
        //A search could hide the new page
        searchQuery = "";
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.0f));
        }
        this.rebuildWidgets();
    }

    /**
     * Opens the GUI editor. Closing it comes back to this window, on the same page.
     */
    private void openEditor() {
        ui.clearFocus();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(new HudEditScreen(this));
        }
    }

    //Closing the lists comes back to this window too
    private void openList(ListsScreen.Tab tab) {
        ui.clearFocus();
        if (this.minecraft != null) this.minecraft.gui.setScreen(new ListsScreen(this, tab));
    }

    //Opens the color popup beside a swatch; the anchor comes in page coordinates, so the page's scroll is taken off
    private void openColorPopup(String title, IntSupplier getter, IntConsumer setter, BooleanSupplier changed,
                                Runnable resetAction, Rect anchor) {
        Rect inWindow = new Rect(anchor.x(), anchor.y() - pageScroll.offset(), anchor.w(), anchor.h());
        colorPopup.open(title, getter, setter, changed, resetAction, inWindow,
                Math.round(this.width / scale), Math.round(this.height / scale));
    }

    //Every group and subgroup, which is what the - button folds
    private List<String> allFoldKeys() {
        List<String> keys = new ArrayList<>();
        for (Page page : pages) {
            if (page.group().isEmpty()) continue;
            String group = FoldState.groupKey(page.group());
            if (!keys.contains(group)) keys.add(group);
            if (page.subgroup() != null) {
                String sub = FoldState.subgroupKey(page.group(), page.subgroup());
                if (!keys.contains(sub)) keys.add(sub);
            }
        }
        return keys;
    }

    private Rect minusButton(SideLine line) {
        Rect list = layout.sidebarList();
        int top = list.y() + line.y() - sideScroll.offset();
        return new Rect(layout.sidebar().right() - BAR_WIDTH - 8 - FOLD_BUTTON, top + (line.h() - FOLD_BUTTON) / 2,
                FOLD_BUTTON, FOLD_BUTTON);
    }

    private Rect plusButton(SideLine line) {
        Rect minus = minusButton(line);
        return new Rect(minus.x() - FOLD_BUTTON - 2, minus.y(), FOLD_BUTTON, FOLD_BUTTON);
    }

    //A small arrow: down when the group is open, right when it is folded
    private static void drawArrow(GuiGraphicsExtractor graphics, int x, int y, boolean open, int color) {
        if (open) {
            graphics.fill(x, y + 2, x + 5, y + 3, color);
            graphics.fill(x + 1, y + 3, x + 4, y + 4, color);
            graphics.fill(x + 2, y + 4, x + 3, y + 5, color);
        } else {
            graphics.fill(x + 1, y, x + 2, y + 5, color);
            graphics.fill(x + 2, y + 1, x + 3, y + 4, color);
            graphics.fill(x + 3, y + 2, x + 4, y + 3, color);
        }
    }

    /**
     * Called when a theme value is final. A new text size needs the whole window laid out again.
     */
    private void themeCommitted() {
        if (Math.abs(GuiTheme.current().textScale() - scale) > 0.001f) this.rebuildWidgets();
    }

    /**
     * Turns a mouse event in screen pixels into one in window pixels.
     *
     * @param event the event from the game
     * @return the same event at the position it has inside the scaled window
     */
    private MouseButtonEvent inWindow(MouseButtonEvent event) {
        return new MouseButtonEvent(event.x() / scale, event.y() / scale, event.buttonInfo());
    }

    /**
     * Works out which pages match the search, keeps a visible page selected, and lays out the
     * sidebar and the page.
     */
    private void refilter() {
        colorPopup.close();
        shownPages.clear();
        for (Page page : pages) {
            if (page.matches(searchQuery)) shownPages.add(page);
        }
        if (!shownPages.isEmpty() && !shownPages.contains(selected)) {
            selected = shownPages.get(0);
            pageScroll.scrollTo(0);
        }
        layoutSidebar();
        layoutPage();
    }

    private void layoutSidebar() {
        sideLines.clear();
        //A search shows every match, so nothing is folded while one is typed
        boolean searching = !searchQuery.isBlank();
        String group = null;
        String subgroup = null;
        boolean groupFolded = false;
        boolean subgroupFolded = false;
        int y = 0;
        for (Page page : shownPages) {
            if (page.group().isEmpty()) {
                sideLines.add(new SideLine(page, page.title(), LineKind.PAGE, false, y, ITEM_HEIGHT, null, false,
                        sideLines.isEmpty() && !searching));
                y += ITEM_HEIGHT;
                continue;
            }
            if (!page.group().equals(group)) {
                group = page.group();
                subgroup = null;
                subgroupFolded = false;
                String key = FoldState.groupKey(group);
                groupFolded = !searching && FOLDS.isFolded(key);
                if (!sideLines.isEmpty()) y += HEADING_GAP;
                sideLines.add(new SideLine(null, group, LineKind.HEADING, false, y, HEADING_HEIGHT,
                        searching ? null : key, groupFolded, false));
                y += HEADING_HEIGHT;
            }
            if (groupFolded) continue;
            String pageSubgroup = page.subgroup();
            if (pageSubgroup != null && !pageSubgroup.equals(subgroup)) {
                String key = FoldState.subgroupKey(group, pageSubgroup);
                subgroupFolded = !searching && FOLDS.isFolded(key);
                sideLines.add(new SideLine(null, pageSubgroup, LineKind.SUBHEADING, false, y, ITEM_HEIGHT,
                        searching ? null : key, subgroupFolded, false));
                y += ITEM_HEIGHT;
            }
            if (pageSubgroup == null) subgroupFolded = false;
            subgroup = pageSubgroup;
            if (subgroupFolded) continue;
            sideLines.add(new SideLine(page, page.title(), LineKind.PAGE, pageSubgroup != null, y, ITEM_HEIGHT, null,
                    false, false));
            y += ITEM_HEIGHT;
        }
        sideScroll.setSizes(y, layout.sidebarList().h());
    }

    private void layoutPage() {
        if (selected == null || !shownPages.contains(selected)) {
            shownRows = List.of();
            descriptionLines = List.of();
            headerHeight = 0;
            content = layout.content(0);
            pageScroll.setSizes(0, content.h());
            return;
        }
        selectedKey = selected.key();
        Rect header = layout.pageHeader();
        if (selected.showHeader()) {
            descriptionLines = selected.description().isEmpty() ? List.of()
                    : this.font.split(Component.literal(selected.description()), header.w());
            headerHeight = Math.round(this.font.lineHeight * TITLE_SCALE) + 6;
            if (!descriptionLines.isEmpty()) headerHeight += descriptionLines.size() * (this.font.lineHeight + 1) + 4;
            headerHeight += 8;
        } else {
            descriptionLines = List.of();
            headerHeight = 0;
        }

        content = layout.content(headerHeight);
        int rowWidth = Math.max(40, content.w() - ROW_SCROLLBAR_SPACE);
        shownRows = selected.visibleRows(searchQuery);
        int cursor = 0;
        for (Row row : shownRows) {
            int height = row.measure(rowWidth);
            row.layout(new Rect(content.x(), content.y() + cursor, rowWidth, height));
            cursor += height;
        }
        pageScroll.setSizes(cursor, content.h());
    }

    private void select(Page page) {
        if (page == selected) return;
        ui.clearFocus();
        colorPopup.close();
        selected = page;
        pageScroll.scrollTo(0);
        layoutPage();
    }

    /**
     * Draws the whole window.
     *
     * @param graphics    the 26.2 GUI graphics extractor
     * @param mouseX      the current cursor x-coordinate
     * @param mouseY      the current cursor y-coordinate
     * @param partialTick the frame interpolation tick delta
     */
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        GuiTheme theme = GuiTheme.current();
        graphics.fill(0, 0, this.width, this.height, theme.get(ThemeColor.SCRIM));

        pendingTip = null;
        graphics.pose().pushMatrix();
        graphics.pose().scale(scale, scale);
        int windowMouseX = (int) Math.floor(mouseX / scale);
        int windowMouseY = (int) Math.floor(mouseY / scale);
        drawWindow(graphics, theme, windowMouseX, windowMouseY);
        graphics.pose().popMatrix();
        //The tip is drawn at the real cursor, outside the window's scale, so it keeps its normal size
        if (pendingTip != null) graphics.setTooltipForNextFrame(this.font, Component.literal(pendingTip), mouseX, mouseY);
    }

    private void drawWindow(GuiGraphicsExtractor graphics, GuiTheme theme, int mouseX, int mouseY) {
        background.draw(graphics, layout, theme);
        drawBar(graphics, mouseX, mouseY);
        Rect sidebar = layout.sidebar();
        graphics.fill(sidebar.right() - 1, sidebar.y(), sidebar.right(), sidebar.bottom(), theme.get(ThemeColor.BORDER));
        drawSidebar(graphics, mouseX, mouseY);
        drawPage(graphics, mouseX, mouseY);
        Rect panel = layout.panel();
        graphics.outline(panel.x(), panel.y(), panel.w(), panel.h(), theme.get(ThemeColor.BORDER));
        colorPopup.render(graphics, mouseX, mouseY);
    }

    private void drawBar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Rect bar = layout.bar();
        graphics.fill(bar.x(), bar.y(), bar.right(), bar.bottom(), ui.color(ThemeColor.BAR));

        //The title tab leans to the right: each row is a little shorter than the one above it
        Rect tab = layout.tab();
        int tabColor = ui.color(ThemeColor.BAR_TAB);
        for (int row = 0; row < tab.h(); row++) {
            int right = tab.right() - row * ScreenLayout.TAB_SLANT / tab.h();
            graphics.fill(tab.x(), tab.y() + row, right, tab.y() + row + 1, tabColor);
        }
        Component title = Component.literal("QTUtils").withStyle(ChatFormatting.BOLD);
        int titleY = tab.y() + (tab.h() - this.font.lineHeight) / 2 + 1;
        graphics.text(this.font, title, tab.x() + 10, titleY, ui.color(ThemeColor.TEXT));

        searchField.render(graphics, mouseX, mouseY);
    }

    private void drawSidebar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Rect list = layout.sidebarList();
        Rect sidebar = layout.sidebar();
        int offset = sideScroll.offset();
        graphics.enableScissor(sidebar.x(), list.y(), sidebar.right(), list.bottom());
        for (SideLine line : sideLines) {
            int top = list.y() + line.y() - offset;
            if (top + line.h() < list.y() || top > list.bottom()) continue;
            int textY = top + (line.h() - this.font.lineHeight) / 2 + 1;
            boolean foldable = line.foldKey() != null;
            boolean overLine = list.contains(mouseX, mouseY) && mouseY >= top && mouseY < top + line.h()
                    && mouseX < sidebar.right() - BAR_WIDTH - 2;
            if (foldable && overLine) {
                graphics.fill(sidebar.x(), top, sidebar.right() - 1, top + line.h(),
                        GuiTheme.withAlpha(GuiTheme.lighten(ui.color(ThemeColor.SIDEBAR), 0.5f), 0x30));
            }
            if (line.kind() == LineKind.HEADING) {
                if (foldable) drawArrow(graphics, sidebar.x() + 5, textY, !line.folded(), ui.color(ThemeColor.TEXT_DIM));
                Component heading = Component.literal(line.label()).withStyle(ChatFormatting.BOLD);
                graphics.text(this.font, heading, sidebar.x() + (foldable ? HEADING_FOLD_INDENT : 10), textY,
                        ui.color(ThemeColor.TEXT));
                continue;
            }
            if (line.kind() == LineKind.SUBHEADING) {
                if (foldable) drawArrow(graphics, sidebar.x() + 12, textY, !line.folded(), ui.color(ThemeColor.TEXT_DIM));
                String label = fit(line.label(), sidebar.w() - ITEM_INDENT - BAR_WIDTH - 8);
                graphics.text(this.font, label, sidebar.x() + ITEM_INDENT, textY, ui.color(ThemeColor.TEXT_DIM));
                continue;
            }
            boolean isSelected = line.page() == selected;
            boolean hovered = list.contains(mouseX, mouseY) && mouseY >= top && mouseY < top + line.h()
                    && mouseX < sidebar.right() - BAR_WIDTH - 2;
            int accent = ui.color(ThemeColor.ACCENT);
            if (isSelected) {
                graphics.fill(sidebar.x(), top, sidebar.right() - 1, top + line.h(), GuiTheme.withAlpha(accent, 0x44));
                graphics.fill(sidebar.x(), top, sidebar.x() + 2, top + line.h(), accent);
            } else if (hovered) {
                graphics.fill(sidebar.x(), top, sidebar.right() - 1, top + line.h(),
                        GuiTheme.withAlpha(GuiTheme.lighten(ui.color(ThemeColor.SIDEBAR), 0.5f), 0x30));
            }
            int textColor = line.page().isDimmed() ? ui.color(ThemeColor.TEXT_DIM) : ui.color(ThemeColor.TEXT);
            //A page without a group lines up with the names of the headings
            int indent = line.page().group().isEmpty() ? HEADING_FOLD_INDENT : ITEM_INDENT;
            if (line.nested()) {
                //A thin line ties a page to the subgroup above it
                int guideX = sidebar.x() + ITEM_INDENT + 2;
                graphics.fill(guideX, top, guideX + 1, top + line.h(), ui.color(ThemeColor.BORDER));
                indent += NEST_INDENT;
            }
            boolean risky = line.page().risky();
            int tagReserve = risky ? tagWidth() + this.font.width(" ") : 0;
            String label = fit(line.label(), sidebar.w() - indent - BAR_WIDTH - 8 - tagReserve);
            graphics.text(this.font, label, sidebar.x() + indent, textY, textColor);
            if (line.controls()) {
                drawFoldButton(graphics, plusButton(line), "+", mouseX, mouseY);
                drawFoldButton(graphics, minusButton(line), "-", mouseX, mouseY);
            }
            if (risky) {
                Rect tag = RiskTag.area(sidebar.x() + indent, this.font.width(label), this.font.width(" "), textY,
                        tagWidth(), this.font.lineHeight);
                graphics.text(this.font, riskTag(), tag.x(), tag.y(), RiskTag.COLOR);
                if (list.contains(mouseX, mouseY) && tag.contains(mouseX, mouseY)) pendingTip = RiskTag.TIP;
            }
        }
        graphics.disableScissor();
        drawScrollbar(graphics, sideBarTrack(), sideScroll);
    }

    //A bold + or - that lights up in the primary color under the cursor
    private void drawFoldButton(GuiGraphicsExtractor graphics, Rect button, String symbol, int mouseX, int mouseY) {
        boolean hovered = button.contains(mouseX, mouseY);
        int color = hovered ? ui.color(ThemeColor.ACCENT) : ui.color(ThemeColor.TEXT);
        Component text = Component.literal(symbol).withStyle(ChatFormatting.BOLD);
        graphics.centeredText(this.font, text, button.x() + button.w() / 2, button.y() + (button.h() - this.font.lineHeight) / 2 + 1,
                color);
    }

    private void drawPage(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Rect page = layout.page();
        if (selected == null || !shownPages.contains(selected)) {
            String message = "Nothing matches your search.";
            int x = page.x() + (page.w() - this.font.width(message)) / 2;
            graphics.text(this.font, message, x, page.y() + page.h() / 2 - 4, ui.color(ThemeColor.TEXT_DIM));
            return;
        }

        if (selected.showHeader()) {
            Rect header = layout.pageHeader();
            Component title = Component.literal(selected.title()).withStyle(ChatFormatting.BOLD);
            graphics.pose().pushMatrix();
            graphics.pose().translate((float) header.x(), (float) header.y());
            graphics.pose().scale(TITLE_SCALE, TITLE_SCALE);
            graphics.text(this.font, title, 0, 0, ui.color(ThemeColor.TEXT));
            if (selected.risky()) {
                graphics.text(this.font, riskTag(), this.font.width(title) + this.font.width(" "), 0, RiskTag.COLOR);
            }
            graphics.pose().popMatrix();
            if (selected.risky()) {
                Rect tag = RiskTag.area(header.x(), Math.round(this.font.width(title) * TITLE_SCALE),
                        Math.round(this.font.width(" ") * TITLE_SCALE), header.y(), Math.round(tagWidth() * TITLE_SCALE),
                        Math.round(this.font.lineHeight * TITLE_SCALE));
                if (tag.contains(mouseX, mouseY)) pendingTip = RiskTag.TIP;
            }
            int y = header.y() + Math.round(this.font.lineHeight * TITLE_SCALE) + 6;
            for (FormattedCharSequence line : descriptionLines) {
                graphics.text(this.font, line, header.x(), y, ui.color(ThemeColor.TEXT_DIM), false);
                y += this.font.lineHeight + 1;
            }
        }

        int offset = pageScroll.offset();
        graphics.enableScissor(content.x() - 8, content.y(), content.right(), content.bottom());
        graphics.pose().pushMatrix();
        graphics.pose().translate(0f, (float) -offset);
        int worldMouseY = mouseY + offset;
        for (Row row : shownRows) {
            Rect bounds = row.bounds();
            if (bounds.bottom() - offset < content.y() || bounds.y() - offset > content.bottom()) continue;
            if (row == litRow) drawLit(graphics, bounds);
            row.render(graphics, mouseX, worldMouseY);
            if (content.contains(mouseX, mouseY)) {
                String tip = row.tooltipAt(mouseX, worldMouseY);
                if (tip != null) pendingTip = tip;
            }
        }
        graphics.pose().popMatrix();
        graphics.disableScissor();
        drawScrollbar(graphics, pageBarTrack(), pageScroll);
    }

    //A fill in the primary color that fades out
    private void drawLit(GuiGraphicsExtractor graphics, Rect row) {
        long left = litUntil - System.currentTimeMillis();
        if (left <= 0) return;
        int color = GuiTheme.withAlpha(ui.color(ThemeColor.ACCENT), (int) (0x70 * left / LIT_MILLIS));
        graphics.fill(row.x() - 6, row.y(), row.right() + 4, row.bottom() - 1, color);
    }

    private Rect pageBarTrack() {
        return new Rect(content.right() - BAR_WIDTH, content.y(), BAR_WIDTH, content.h());
    }

    private Rect sideBarTrack() {
        Rect list = layout.sidebarList();
        return new Rect(layout.sidebar().right() - BAR_WIDTH - 3, list.y(), BAR_WIDTH, list.h());
    }

    private void drawScrollbar(GuiGraphicsExtractor graphics, Rect track, ScrollState scroll) {
        if (!scroll.isScrollable()) return;
        graphics.fill(track.x(), track.y(), track.right(), track.bottom(), ui.color(ThemeColor.TRACK));
        int thumbTop = track.y() + scroll.thumbTop(track.h());
        int thumbHeight = scroll.thumbHeight(track.h());
        graphics.fill(track.x(), thumbTop, track.right(), thumbTop + thumbHeight, GuiTheme.lighten(ui.color(ThemeColor.ACCENT), 0.2f));
    }

    /**
     * Handles a mouse press: the search box, the sidebar, the scroll bars and the page rows.
     *
     * @param event       the press
     * @param doubleClick whether it is a double click
     * @return {@code true}, because the window takes every press
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        TextField before = ui.focused();
        if (before != null) before.clearHit();
        dispatchPress(inWindow(event), doubleClick);
        //A press that did not land on the field being edited finishes the edit
        if (before != null && ui.focused() == before && !before.wasHit()) ui.clearFocus();
        return true;
    }

    private void dispatchPress(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x();
        double y = event.y();
        if (colorPopup.isOpen()) {
            //A press inside the popup is its own; a press anywhere else only closes it
            if (!colorPopup.mouseClicked(event, doubleClick)) colorPopup.close();
            return;
        }
        if (event.button() != 0 || !layout.panel().contains(x, y)) return;
        if (searchField.mouseClicked(event, doubleClick)) return;

        if (startBarDrag(sideBarTrack(), sideScroll, Drag.SIDE_BAR, x, y)) return;
        if (startBarDrag(pageBarTrack(), pageScroll, Drag.PAGE_BAR, x, y)) return;

        Rect list = layout.sidebarList();
        if (list.contains(x, y) && x < layout.sidebar().right()) {
            double listY = y - list.y() + sideScroll.offset();
            for (SideLine line : sideLines) {
                if (listY < line.y() || listY >= line.y() + line.h()) continue;
                if (line.controls() && plusButton(line).contains(x, y)) {
                    FOLDS.expandAll();
                    ui.save();
                    layoutSidebar();
                    return;
                }
                if (line.controls() && minusButton(line).contains(x, y)) {
                    FOLDS.collapseAll(allFoldKeys());
                    ui.save();
                    layoutSidebar();
                    return;
                }
                if (line.kind() == LineKind.PAGE) {
                    select(line.page());
                    return;
                }
                if (line.foldKey() != null) {
                    FOLDS.toggle(line.foldKey());
                    ui.save();
                    layoutSidebar();
                }
                return;
            }
            return;
        }

        if (content.contains(x, y) && selected != null) {
            MouseButtonEvent world = new MouseButtonEvent(x, y + pageScroll.offset(), event.buttonInfo());
            for (Row row : shownRows) {
                if (row.mouseClicked(world, doubleClick)) return;
            }
            ui.clearFocus();
        }
    }

    private boolean startBarDrag(Rect track, ScrollState scroll, Drag kind, double x, double y) {
        if (!scroll.isScrollable()) return false;
        if (x < track.x() - 5 || x >= track.right() + 3 || y < track.y() || y >= track.bottom()) return false;
        int thumbTop = track.y() + scroll.thumbTop(track.h());
        int thumbHeight = scroll.thumbHeight(track.h());
        if (y >= thumbTop && y < thumbTop + thumbHeight) {
            dragGrab = (int) y - thumbTop;
        } else {
            dragGrab = thumbHeight / 2;
            scroll.scrollToThumb((int) y - track.y() - dragGrab, track.h());
        }
        drag = kind;
        return true;
    }

    /**
     * Handles the mouse moving with a button held: scroll bar dragging and sliders.
     *
     * @param screenEvent the new position
     * @param dx    how far it moved sideways
     * @param dy    how far it moved down
     * @return {@code true}, because the window takes every drag
     */
    @Override
    public boolean mouseDragged(MouseButtonEvent screenEvent, double dx, double dy) {
        MouseButtonEvent event = inWindow(screenEvent);
        if (colorPopup.isDragging()) {
            colorPopup.mouseDragged(event);
            return true;
        }
        if (drag == Drag.SIDE_BAR) {
            Rect track = sideBarTrack();
            sideScroll.scrollToThumb((int) event.y() - track.y() - dragGrab, track.h());
        } else if (drag == Drag.PAGE_BAR) {
            Rect track = pageBarTrack();
            pageScroll.scrollToThumb((int) event.y() - track.y() - dragGrab, track.h());
        } else {
            MouseButtonEvent world = new MouseButtonEvent(event.x(), event.y() + pageScroll.offset(), event.buttonInfo());
            for (Row row : shownRows) row.mouseDragged(world);
        }
        return true;
    }

    /**
     * Handles the mouse button coming up.
     *
     * @param screenEvent the release
     * @return {@code true}, because the window takes every release
     */
    @Override
    public boolean mouseReleased(MouseButtonEvent screenEvent) {
        MouseButtonEvent event = inWindow(screenEvent);
        drag = Drag.NONE;
        colorPopup.mouseReleased();
        MouseButtonEvent world = new MouseButtonEvent(event.x(), event.y() + pageScroll.offset(), event.buttonInfo());
        for (Row row : shownRows) row.mouseReleased(world);
        return true;
    }

    /**
     * Scrolls the sidebar or the page, whichever the cursor is over.
     *
     * @param mouseX  the cursor x-coordinate
     * @param mouseY  the cursor y-coordinate
     * @param scrollX the horizontal scroll delta
     * @param scrollY the vertical scroll delta
     * @return {@code true}, because the window takes every scroll
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        //The popup is tied to a row, which moves when the page scrolls
        colorPopup.close();
        int delta = (int) Math.round(-scrollY * SCROLL_STEP);
        if (layout.sidebar().contains(mouseX / scale, mouseY / scale)) sideScroll.scrollBy(delta);
        else pageScroll.scrollBy(delta);
        return true;
    }

    /**
     * Passes key presses to the text field being edited. Control+F goes to the search box. Escape
     * closes the window when no field is being edited.
     *
     * @param event the key
     * @return {@code true} if the key was used
     */
    @Override
    public boolean keyPressed(KeyEvent event) {
        TextField editing = ui.focused();
        if (editing != null && editing.keyPressed(event)) return true;
        if (event.key() == KEY_ESCAPE && colorPopup.isOpen()) {
            colorPopup.close();
            return true;
        }
        if (event.hasControlDown() && event.key() == KEY_F) {
            searchField.focus();
            return true;
        }
        //Keys typed into a box never count; only keys pressed on the window itself do
        if (editing == null && konami.accept(event.key())) {
            unlockSecret();
            return true;
        }
        return super.keyPressed(event);
    }

    /**
     * Passes typed characters to the text field being edited.
     *
     * @param event the character
     * @return {@code true} if it was used
     */
    @Override
    public boolean charTyped(CharacterEvent event) {
        TextField editing = ui.focused();
        if (editing != null && editing.charTyped(event)) return true;
        return super.charTyped(event);
    }

    /**
     * Finishes any edit, saves every feature and setting, and returns to the previous screen.
     */
    @Override
    public void onClose() {
        if (ui != null) ui.clearFocus();
        ConfigManager.save(QTUtilsClient.FEATURES);
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}
