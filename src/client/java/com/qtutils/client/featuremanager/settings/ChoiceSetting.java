package com.qtutils.client.featuremanager.settings;

import java.util.List;

/**
 * A setting that is one of a few named options, shown as a drop-down list. The value is the
 * chosen option's id, which is what the config file keeps, so labels can change without losing
 * a player's choice.
 */
public class ChoiceSetting extends Setting<String> {

    /**
     * One option of a choice.
     *
     * @param id    the stable name saved in the config
     * @param label the text shown in the list
     */
    public record Option(String id, String label) {}

    private final List<Option> options;

    /**
     * Creates the setting.
     *
     * @param name        the name shown in the GUI
     * @param description what it does
     * @param options     the options in the order they are listed, at least one
     * @param defaultId   the id of the option chosen at first, the first option if it is unknown
     */
    public ChoiceSetting(String name, String description, List<Option> options, String defaultId) {
        super(name, description, resolve(options, defaultId));
        this.options = List.copyOf(options);
    }

    private static String resolve(List<Option> options, String id) {
        if (options.isEmpty()) throw new IllegalArgumentException("a choice needs at least one option");
        for (Option option : options) {
            if (option.id().equals(id)) return id;
        }
        return options.get(0).id();
    }

    /**
     * Returns the options.
     *
     * @return the options in list order
     */
    public List<Option> options() {
        return options;
    }

    /**
     * Looks the options up again, for a choice whose options change. Called when its list is opened.
     */
    public void refresh() {}

    /**
     * Tells whether the config keeps what was chosen.
     *
     * @return {@code true} unless it only holds until the game closes
     */
    public boolean isSaved() {
        return true;
    }

    /**
     * Returns where the chosen option is in the list.
     *
     * @return the index
     */
    public int index() {
        String current = getValue();
        List<Option> options = options();
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).id().equals(current)) return i;
        }
        return 0;
    }

    /**
     * Returns the text of the chosen option.
     *
     * @return the label
     */
    public String label() {
        return options().get(index()).label();
    }

    /**
     * Chooses an option by its place in the list. A place outside the list changes nothing.
     *
     * @param index the index
     */
    public void select(int index) {
        if (index >= 0 && index < options().size()) super.setValue(options().get(index).id());
    }

    /**
     * Chooses an option by id. An id that is not an option changes nothing, so an old or
     * hand-edited config cannot leave the setting on nothing.
     *
     * @param id the id
     */
    @Override
    public void setValue(String id) {
        if (id == null) return;
        for (Option option : options()) {
            if (option.id().equals(id)) {
                super.setValue(id);
                return;
            }
        }
    }

    /**
     * Sets the config key instead of the one made from the name.
     *
     * @param key the key
     * @return this setting
     */
    public ChoiceSetting key(String key) {
        setKeyOverride(key);
        return this;
    }
}
