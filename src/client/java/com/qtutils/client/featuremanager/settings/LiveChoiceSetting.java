package com.qtutils.client.featuremanager.settings;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * A choice whose options are looked up each time its list is opened. What was chosen is not saved.
 */
public final class LiveChoiceSetting extends ChoiceSetting {

    private final Option none;
    private final Supplier<List<Option>> source;
    private List<Option> found;

    /**
     * Creates the setting.
     *
     * @param name        the name shown in the GUI
     * @param description what it does
     * @param none        the option for nothing, chosen at first and always listed
     * @param source      looks up the other options
     */
    public LiveChoiceSetting(String name, String description, Option none, Supplier<List<Option>> source) {
        super(name, description, List.of(none), none.id());
        this.none = none;
        this.source = source;
        this.found = List.of(none);
    }

    @Override
    public List<Option> options() {
        return found;
    }

    @Override
    public void refresh() {
        List<Option> options = new ArrayList<>();
        options.add(none);
        options.addAll(source.get());
        found = List.copyOf(options);
    }

    @Override
    public boolean isSaved() {
        return false;
    }
}
