package com.qtutils.client.gui;

import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;
import com.qtutils.client.featuremanager.settings.Setting;

import java.util.ArrayList;
import java.util.List;

/**
 * The page of one feature: its own on and off switch, then one row for each of its settings.
 */
final class FeaturePage extends Page {

    private final Feature feature;
    private final List<Row> rows = new ArrayList<>();

    /**
     * Builds the page.
     *
     * @param ui      the shared window state
     * @param feature the feature
     */
    FeaturePage(UiContext ui, Feature feature) {
        this.feature = feature;
        rows.add(new ToggleRow(ui, "Enabled", "Turns " + feature.getName() + " on or off.",
                feature::isEnabled, value -> {
                    feature.setEnabled(value);
                    ui.save();
                }));
        for (Setting<?> setting : feature.getSettings()) {
            if (setting instanceof BooleanSetting flag) {
                rows.add(new ToggleRow(ui, flag.getName(), flag.getDescription(), flag::getValue, value -> {
                    flag.setValue(value);
                    ui.save();
                }));
            } else if (setting instanceof IntSetting number) {
                rows.add(new SliderRow(ui, number));
            }
        }
    }

    @Override
    String key() {
        return "feature:" + feature.getName();
    }

    @Override
    String title() {
        return feature.getName();
    }

    @Override
    String description() {
        return feature.getDescription();
    }

    @Override
    String group() {
        return feature.isSecret() ? "Secret" : feature.getCategory().getDisplayName();
    }

    @Override
    List<Row> rows() {
        return rows;
    }

    @Override
    boolean isDimmed() {
        return !feature.isEnabled();
    }
}
