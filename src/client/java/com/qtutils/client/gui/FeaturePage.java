package com.qtutils.client.gui;

import com.qtutils.client.QTUtilsClient;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ChoiceSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.featuremanager.settings.HeadingSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;
import com.qtutils.client.featuremanager.settings.Setting;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The page of one feature, or of one part of it: its on and off switch, one row for each of its
 * settings (a heading setting starts a group), then the feature's buttons, if it has any.
 */
final class FeaturePage extends Page {

    private final Feature feature;
    private final Feature.Part part;
    private final List<Row> rows = new ArrayList<>();

    /**
     * Builds the page of a feature with a single page.
     *
     * @param ui      the shared window state
     * @param feature the feature
     */
    FeaturePage(UiContext ui, Feature feature) {
        this(ui, feature, null);
    }

    /**
     * Builds the page of one part of a feature. It ends with the settings the parts share, and the
     * last part's page with the feature's buttons.
     *
     * @param ui      the shared window state
     * @param feature the feature
     * @param part    the part, or {@code null} for the whole feature
     */
    FeaturePage(UiContext ui, Feature feature, Feature.Part part) {
        this.feature = feature;
        this.part = part;
        List<Setting<?>> settings;
        if (part == null) {
            rows.add(new ToggleRow(ui, feature.getSwitchName(), linksOf(feature),
                    feature::isEnabled, value -> {
                        QTUtilsClient.FEATURES.switchTo(feature, value);
                        ui.save();
                    }));
            settings = feature.getSettings();
        } else {
            rows.add(new ToggleRow(ui, feature.getSwitchName(), "",
                    () -> feature.isPartOn(part), value -> {
                        feature.setPartEnabled(part, value);
                        ui.save();
                    }));
            settings = settingsOf(feature, part);
        }
        for (Setting<?> setting : settings) {
            Row row = rowFor(ui, setting);
            if (row == null) continue;
            if (setting.isAyor()) row.markRisky();
            rows.add(row);
        }
        List<Feature.Part> parts = feature.getParts();
        if (part == null || part == parts.get(parts.size() - 1)) {
            for (Map.Entry<String, Runnable> action : feature.getPageActions().entrySet()) {
                rows.add(new ConfirmButtonRow(ui, action.getKey(), action.getValue()));
            }
        }
    }

    //What else the switch changes, or nothing
    private static String linksOf(Feature feature) {
        Feature needed = feature.getRequirement();
        if (needed != null) return "Also turns on " + needed.getSwitchName() + ".";
        List<String> dependents = QTUtilsClient.FEATURES.dependentsOf(feature).stream().map(Feature::getSwitchName).toList();
        return dependents.isEmpty() ? "" : "Turning this off also turns off " + String.join(", ", dependents) + ".";
    }

    //A part's settings, then those registered before any part, which all parts share
    private static List<Setting<?>> settingsOf(Feature feature, Feature.Part part) {
        Set<Setting<?>> inParts = new HashSet<>();
        for (Feature.Part other : feature.getParts()) {
            inParts.add(other.on());
            inParts.addAll(other.settings());
        }
        List<Setting<?>> settings = new ArrayList<>(part.settings());
        for (Setting<?> setting : feature.getSettings()) {
            if (!inParts.contains(setting)) settings.add(setting);
        }
        return settings;
    }

    //The row that shows one setting
    private static Row rowFor(UiContext ui, Setting<?> setting) {
        if (setting instanceof BooleanSetting flag) {
            return new ToggleRow(ui, flag.getName(), flag.getDescription(), flag::getValue, value -> {
                flag.setValue(value);
                ui.save();
            });
        } else if (setting instanceof IntSetting number) {
            return new SliderRow(ui, number);
        } else if (setting instanceof ChoiceSetting choice) {
            return new ChoiceRow(ui, choice);
        } else if (setting instanceof HeadingSetting heading) {
            return new HeadingRow(ui, heading.getName());
        } else if (setting instanceof ColorSetting color) {
            return new ColorRow(ui, color.getName(), color.getDescription(),
                    color::getValue, color::setValue, color::isCustom, color::reset);
        }
        return null;
    }

    @Override
    String key() {
        return part == null ? "feature:" + feature.getName() : "feature:" + feature.getName() + "/" + part.title();
    }

    @Override
    String title() {
        return part == null ? feature.getPageTitle() : part.title();
    }

    @Override
    String description() {
        return part == null ? feature.getDescription() : part.description();
    }

    @Override
    String group() {
        return feature.isSecret() ? "Secret" : feature.getCategory().getDisplayName();
    }

    @Override
    String subgroup() {
        if (feature.getSubgroup() != null) return feature.getSubgroup();
        //The parts of a feature with no subgroup sit under the feature's own name
        return part == null ? null : feature.getPageTitle();
    }

    @Override
    boolean risky() {
        return feature.isAyor();
    }

    @Override
    List<Row> rows() {
        return rows;
    }

    @Override
    boolean isDimmed() {
        return part == null ? !feature.isEnabled() : !feature.isPartOn(part);
    }
}
