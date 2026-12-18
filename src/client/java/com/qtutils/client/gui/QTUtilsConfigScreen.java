package com.qtutils.client.gui;

import com.qtutils.client.QTUtilsClient;
import com.qtutils.client.config.ConfigManager;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;
import com.qtutils.client.featuremanager.settings.Setting;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class QTUtilsConfigScreen extends Screen {

    private static final int FEATURE_ROW_HEIGHT = 36;
    private static final int SETTING_ROW_HEIGHT = 28;
    private static final int ROW_GAP = 4;
    private static final int LIST_TOP = 64;
    private static final int LIST_BOTTOM_MARGIN = 36;
    private static final int SETTING_CONTROL_WIDTH = 140;

    private final Screen parent;
    private final List<AbstractWidget> dynamicWidgets = new ArrayList<>();
    private final List<VisualRow> visibleRows = new ArrayList<>();
    private final Set<Feature> expandedFeatures = new HashSet<>();

    private Category selectedCategory = null;
    private String searchQuery = "";
    private EditBox searchBox;
    private int scrollOffset = 0;
    private int maxScroll = 0;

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
     * Initializes the persistent search box, Done button, category tabs, and visible feature rows.
     */
    @Override
    protected void init() {
        int panelWidth = Math.min(440, this.width - 32);
        int left = (this.width - panelWidth) / 2;

        Component searchLabel = Component.literal("Search");
        this.searchBox = new EditBox(this.font, left, 40, panelWidth, 18, searchLabel);

        MutableComponent hintText = Component.literal("Search features...");
        hintText.withStyle(ChatFormatting.DARK_GRAY);
        this.searchBox.setHint(hintText);
        this.searchBox.setValue(this.searchQuery);
        this.searchBox.setResponder(query -> {
            this.searchQuery = query;
            this.scrollOffset = 0;
            rebuildDynamicWidgets();
        });
        this.addRenderableWidget(this.searchBox);

        Component doneLabel = Component.literal("Done");
        Button doneButton = Button.builder(doneLabel, btn -> this.onClose())
                .bounds(this.width / 2 - 60, this.height - 28, 120, 20)
                .build();
        this.addRenderableWidget(doneButton);

        rebuildDynamicWidgets();
    }

    /**
     * Rebuilds category tabs, feature cards, and expanded sub-setting widgets for the current scroll and filter state.
     */
    private void rebuildDynamicWidgets() {
        for (AbstractWidget widget : dynamicWidgets) {
            this.removeWidget(widget);
        }
        dynamicWidgets.clear();
        visibleRows.clear();

        int panelWidth = Math.min(440, this.width - 32);
        int left = (this.width - panelWidth) / 2;

        //1. Category tabs, leaving out categories with no features yet
        List<Category> categories = usedCategories();
        int tabCount = categories.size() + 1;
        int tabGap = 4;
        int tabWidth = (panelWidth - (tabGap * (tabCount - 1))) / tabCount;

        for (int i = 0; i < tabCount; i++) {
            final Category tabCat = (i == 0) ? null : categories.get(i - 1);
            String label = (tabCat == null) ? "All" : tabCat.getDisplayName();
            boolean active = (this.selectedCategory == tabCat);

            MutableComponent tabText = Component.literal(label);
            if (active) {
                tabText.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
            } else {
                tabText.withStyle(ChatFormatting.GRAY);
            }

            int tabX = left + i * (tabWidth + tabGap);
            Button tabBtn = Button.builder(tabText, btn -> {
                        this.selectedCategory = tabCat;
                        this.scrollOffset = 0;
                        rebuildDynamicWidgets();
                    })
                    .bounds(tabX, 18, tabWidth, 18)
                    .build();

            addDynamic(tabBtn);
        }

        //2. Calculate total scrollable content height (features + expanded sub-settings)
        List<Feature> filtered = getFilteredFeatures();
        int totalContentHeight = 0;
        for (Feature feature : filtered) {
            totalContentHeight += FEATURE_ROW_HEIGHT + ROW_GAP;
            if (feature.hasSettings() && expandedFeatures.contains(feature)) {
                totalContentHeight += feature.getSettings().size() * (SETTING_ROW_HEIGHT + ROW_GAP);
            }
        }

        int listBottom = this.height - LIST_BOTTOM_MARGIN;
        int viewHeight = Math.max(0, listBottom - LIST_TOP);
        this.maxScroll = Math.max(0, totalContentHeight - viewHeight);
        this.scrollOffset = Math.max(0, Math.min(this.scrollOffset, this.maxScroll));

        //3. Lay out visible feature rows and expanded sub-setting rows
        int cursorY = LIST_TOP - this.scrollOffset;

        for (Feature feature : filtered) {
            boolean hasSettings = feature.hasSettings();
            boolean isExpanded = hasSettings && expandedFeatures.contains(feature);

            if (cursorY + FEATURE_ROW_HEIGHT >= LIST_TOP && cursorY <= listBottom) {
                VisualRow featureRow = new VisualRow(feature, null, left, cursorY, panelWidth, FEATURE_ROW_HEIGHT);
                visibleRows.add(featureRow);

                int toggleX = left + panelWidth - 58;
                Button toggleBtn = Button.builder(formatToggleLabel(feature), btn -> {
                            feature.toggle();
                            btn.setMessage(formatToggleLabel(feature));
                            ConfigManager.save(QTUtilsClient.FEATURES);
                        })
                        .bounds(toggleX, cursorY + 8, 50, 20)
                        .build();
                toggleBtn.setTooltip(Tooltip.create(Component.literal(feature.getDescription())));
                addDynamic(toggleBtn);

                if (hasSettings) {
                    String gearIcon = isExpanded ? "▲" : "⚙";
                    MutableComponent expandLabel = Component.literal(gearIcon);
                    expandLabel.withStyle(isExpanded ? ChatFormatting.AQUA : ChatFormatting.GRAY);

                    int expandX = toggleX - 24;
                    Button expandBtn = Button.builder(expandLabel, btn -> {
                                if (expandedFeatures.contains(feature)) {
                                    expandedFeatures.remove(feature);
                                } else {
                                    expandedFeatures.add(feature);
                                }
                                rebuildDynamicWidgets();
                            })
                            .bounds(expandX, cursorY + 8, 20, 20)
                            .build();
                    String expandHint = isExpanded ? "Hide settings" : "Show settings";
                    expandBtn.setTooltip(Tooltip.create(Component.literal(expandHint)));
                    addDynamic(expandBtn);
                }
            }

            cursorY += FEATURE_ROW_HEIGHT + ROW_GAP;

            if (isExpanded) {
                int subLeft = left + 12;
                int subWidth = panelWidth - 12;

                for (Setting<?> setting : feature.getSettings()) {
                    if (cursorY + SETTING_ROW_HEIGHT >= LIST_TOP && cursorY <= listBottom) {
                        VisualRow settingRow = new VisualRow(feature, setting, subLeft, cursorY, subWidth, SETTING_ROW_HEIGHT);
                        visibleRows.add(settingRow);

                        AbstractWidget control = createSettingWidget(setting, subLeft, cursorY, subWidth);
                        if (control != null) {
                            addDynamic(control);
                        }
                    }
                    cursorY += SETTING_ROW_HEIGHT + ROW_GAP;
                }
            }
        }
    }

    /**
     * Instantiates the appropriate interactive control widget for a given sub-setting type.
     *
     * @param setting the sub-setting descriptor
     * @param rowX    the left x-coordinate of the sub-setting row
     * @param rowY    the top y-coordinate of the sub-setting row
     * @param rowW    the total width of the sub-setting row
     * @return the constructed widget, or {@code null} if the setting type has no widget mapping
     */
    private AbstractWidget createSettingWidget(Setting<?> setting, int rowX, int rowY, int rowW) {
        Tooltip tooltip = Tooltip.create(Component.literal(setting.getDescription()));
        if (setting instanceof IntSetting intSetting) {
            int sliderX = rowX + rowW - SETTING_CONTROL_WIDTH - 8;
            int sliderY = rowY + 4;
            IntSliderWidget slider = new IntSliderWidget(sliderX, sliderY, SETTING_CONTROL_WIDTH, 20, intSetting);
            slider.setTooltip(tooltip);
            return slider;
        }

        if (setting instanceof BooleanSetting boolSetting) {
            int btnWidth = 50;
            int btnX = rowX + rowW - btnWidth - 8;
            int btnY = rowY + 4;
            Component label = formatSettingToggleLabel(boolSetting);

            Button toggle = Button.builder(label, btn -> {
                        boolSetting.toggle();
                        btn.setMessage(formatSettingToggleLabel(boolSetting));
                        ConfigManager.save(QTUtilsClient.FEATURES);
                    })
                    .bounds(btnX, btnY, btnWidth, 20)
                    .build();
            toggle.setTooltip(tooltip);
            return toggle;
        }

        return null;
    }

    /**
     * Registers a transient widget so it can be cleanly removed on scroll or filter rebuilds.
     *
     * @param widget the widget to track and add to the screen
     */
    private void addDynamic(AbstractWidget widget) {
        dynamicWidgets.add(widget);
        this.addRenderableWidget(widget);
    }

    /**
     * Returns the categories that have at least one feature, in their declared order.
     *
     * @return the categories to show as tabs
     */
    private static List<Category> usedCategories() {
        List<Category> used = new ArrayList<>();
        for (Category category : Category.values()) {
            if (!QTUtilsClient.FEATURES.getByCategory(category).isEmpty()) used.add(category);
        }
        return used;
    }

    /**
     * Filters all registered features by the active category tab and search query.
     *
     * @return the matching list of features
     */
    private List<Feature> getFilteredFeatures() {
        String q = this.searchQuery.trim().toLowerCase(Locale.ROOT);
        return QTUtilsClient.FEATURES.getFeatures().stream()
                .filter(f -> selectedCategory == null || f.getCategory() == selectedCategory)
                .filter(f -> q.isEmpty()
                        || f.getName().toLowerCase(Locale.ROOT).contains(q)
                        || f.getDescription().toLowerCase(Locale.ROOT).contains(q))
                .toList();
    }

    /**
     * Formats the green {@code ON} or red {@code OFF} button label for a feature.
     *
     * @param feature the feature to format
     * @return the styled label component
     */
    private static Component formatToggleLabel(Feature feature) {
        if (feature.isEnabled()) {
            MutableComponent on = Component.literal("ON");
            return on.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
        }
        MutableComponent off = Component.literal("OFF");
        return off.withStyle(ChatFormatting.RED);
    }

    /**
     * Formats the green {@code ON} or red {@code OFF} button label for a boolean sub-setting.
     *
     * @param setting the boolean sub-setting to format
     * @return the styled label component
     */
    private static Component formatSettingToggleLabel(BooleanSetting setting) {
        if (setting.getValue()) {
            MutableComponent on = Component.literal("ON");
            return on.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
        }
        MutableComponent off = Component.literal("OFF");
        return off.withStyle(ChatFormatting.RED);
    }

    /**
     * Renders the screen backdrop, widgets, feature cards, and expanded sub-setting cards.
     *
     * @param graphics    the 26.2 GUI graphics extractor
     * @param mouseX      the current cursor x-coordinate
     * @param mouseY      the current cursor y-coordinate
     * @param partialTick the frame interpolation tick delta
     */
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        graphics.centeredText(this.font, this.title, this.width / 2, 6, 0xFFFFFFFF);

        if (visibleRows.isEmpty()) {
            MutableComponent emptyMsg = Component.literal("No features match your filter.");
            emptyMsg.withStyle(ChatFormatting.GRAY);
            graphics.centeredText(this.font, emptyMsg, this.width / 2, LIST_TOP + 24, 0xFFAAAAAA);
            return;
        }

        for (VisualRow row : visibleRows) {
            Feature f = row.feature();
            Setting<?> s = row.setting();
            int x = row.x();
            int y = row.y();
            int w = row.width();
            int h = row.height();

            if (s == null) {
                //Main feature card
                graphics.fill(x, y, x + w, y + h, 0x88181825);
                int accentColor = f.isEnabled() ? 0xFF55FF55 : 0xFF555566;
                graphics.fill(x, y, x + 2, y + h, accentColor);

                MutableComponent titleLine = Component.literal(f.getName());
                titleLine.withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD);

                MutableComponent catTag = Component.literal("  [" + f.getCategory().getDisplayName() + "]");
                catTag.withStyle(ChatFormatting.DARK_GRAY);
                titleLine.append(catTag);

                graphics.text(this.font, titleLine, x + 8, y + 6, 0xFFFFFFFF);

                int rightReserved = f.hasSettings() ? 96 : 74;
                String desc = this.font.plainSubstrByWidth(f.getDescription(), w - rightReserved);
                graphics.text(this.font, desc, x + 8, y + 20, 0xFFAAAAAA);
            } else {
                //Sub-setting card
                graphics.fill(x, y, x + w, y + h, 0x7712121C);
                graphics.fill(x, y, x + 2, y + h, 0xFF55FFFF);

                MutableComponent settingName = Component.literal(s.getName());
                settingName.withStyle(ChatFormatting.WHITE);
                graphics.text(this.font, settingName, x + 8, y + 4, 0xFFFFFFFF);

                //The control sits on the right, so the description is cut to the space left of it
                int textWidth = w - SETTING_CONTROL_WIDTH - 24;
                String desc = this.font.plainSubstrByWidth(s.getDescription(), textWidth);
                graphics.text(this.font, desc, x + 8, y + 16, 0xFF999999);
            }
        }
    }

    /**
     * Scrolls the feature and sub-setting list vertically when the mouse wheel moves.
     *
     * @param mouseX  the cursor x-coordinate
     * @param mouseY  the cursor y-coordinate
     * @param scrollX the horizontal scroll delta
     * @param scrollY the vertical scroll delta
     * @return {@code true} if the scroll event was consumed
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (maxScroll > 0) {
            int delta = (int) (scrollY * 18);
            this.scrollOffset = Math.max(0, Math.min(maxScroll, this.scrollOffset - delta));
            rebuildDynamicWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /**
     * Persists all feature and sub-setting values before closing the screen.
     */
    @Override
    public void onClose() {
        ConfigManager.save(QTUtilsClient.FEATURES);
        if (this.minecraft != null) {
            this.minecraft.setScreenAndShow(this.parent);
        }
    }

    private record VisualRow(Feature feature, Setting<?> setting, int x, int y, int width, int height) {}

    private static class IntSliderWidget extends AbstractSliderButton {

        private final IntSetting setting;

        /**
         * Constructs a slider widget bound to an {@link IntSetting}.
         *
         * @param x       the left x-coordinate
         * @param y       the top y-coordinate
         * @param width   the slider width
         * @param height  the slider height
         * @param setting the integer sub-setting controlled by this slider
         */
        public IntSliderWidget(int x, int y, int width, int height, IntSetting setting) {
            super(x, y, width, height, Component.empty(), toRatio(setting));
            this.setting = setting;
            updateMessage();
        }

        /**
         * Converts the setting's current integer value into a normalized {@code [0.0, 1.0]} slider ratio.
         *
         * @param setting the integer setting
         * @return the normalized slider position
         */
        private static double toRatio(IntSetting setting) {
            int range = setting.getMax() - setting.getMin();
            if (range <= 0) return 0.0;
            return (double) (setting.getValue() - setting.getMin()) / (double) range;
        }

        /**
         * Refreshes the displayed text on the slider thumb.
         */
        @Override
        protected void updateMessage() {
            this.setMessage(Component.literal(setting.formatValue()));
        }

        /**
         * Snaps the normalized slider position to the setting's step increment, updates the setting, and saves config.
         */
        @Override
        protected void applyValue() {
            int min = setting.getMin();
            int max = setting.getMax();
            int step = setting.getStep();

            double raw = min + (this.value * (max - min));
            int stepped = (int) (Math.round((raw - min) / step) * step) + min;
            setting.setValue(stepped);
            this.value = toRatio(setting);

            ConfigManager.save(QTUtilsClient.FEATURES);
        }
    }
}