package com.qtutils.client.featuremanager.settings;

/**
 * Not a value but a heading on a feature's settings page, so the settings under it read as a
 * group. It is never saved.
 */
public class HeadingSetting extends Setting<Boolean> {

    /**
     * Creates the heading.
     *
     * @param title the heading's text
     */
    public HeadingSetting(String title) {
        super(title, "", Boolean.FALSE);
    }
}
