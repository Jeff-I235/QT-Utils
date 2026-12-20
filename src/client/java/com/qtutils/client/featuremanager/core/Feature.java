package com.qtutils.client.featuremanager.core;

import com.mojang.brigadier.CommandDispatcher;
import com.qtutils.client.featuremanager.settings.Setting;
import com.qtutils.client.hud.HudWidget;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public abstract class Feature {

    private final String name;
    private final String description;
    private final Category category;
    private final List<Setting<?>> settings = new ArrayList<>();
    private final List<HudWidget> hudWidgets = new ArrayList<>();
    private boolean enabled;

    /**
     * Constructs a base feature strategy with metadata and an initial enabled state.
     *
     * @param name           the display name shown in the GUI
     * @param description    a brief description of what the feature does
     * @param category       the category tab this feature belongs to
     * @param defaultEnabled whether the feature starts enabled before config loading; ignored for a secret feature
     */
    protected Feature(String name, String description, Category category, boolean defaultEnabled) {
        this.name = name;
        this.description = description;
        this.category = category;
        //A secret feature always starts off, whatever it asks for
        this.enabled = defaultEnabled && !isSecret();
    }

    /**
     * Returns the display name of this feature.
     *
     * @return the feature name
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the description of this feature.
     *
     * @return the feature description
     */
    public String getDescription() {
        return description;
    }

    /**
     * Tells whether this feature is an easter egg. A secret feature is left out of the settings
     * window until the Konami Code is entered there, and it always starts switched off. Must
     * return a constant, because the constructor calls it.
     *
     * @return {@code true} if secret
     */
    public boolean isSecret() {
        return false;
    }

    /**
     * Returns the category of this feature.
     *
     * @return the feature category
     */
    public Category getCategory() {
        return category;
    }

    /**
     * Returns whether this feature is currently enabled.
     *
     * @return {@code true} if enabled, otherwise {@code false}
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets the enabled state of this feature and triggers lifecycle callbacks on state change.
     *
     * @param enabled the new enabled state
     */
    public void setEnabled(boolean enabled) {
        if (this.enabled == enabled) return;
        this.enabled = enabled;
        if (enabled) {
            onEnable();
        } else {
            onDisable();
        }
    }

    /**
     * Toggles the enabled state of this feature.
     */
    public void toggle() {
        setEnabled(!enabled);
    }

    /**
     * Registers a configurable sub-setting on this feature so it appears in the GUI and config file.
     *
     * @param setting the setting instance to register
     * @param <T>     the concrete setting type
     * @return the registered setting instance
     */
    protected <T extends Setting<?>> T registerSetting(T setting) {
        settings.add(setting);
        return setting;
    }

    /**
     * Registers something this feature draws on the game screen, so it is drawn while the feature
     * is on and can be placed in the GUI editor.
     *
     * @param widget the widget to register
     * @param <T>    the concrete widget type
     * @return the registered widget
     */
    protected <T extends HudWidget> T registerHudWidget(T widget) {
        hudWidgets.add(widget);
        return widget;
    }

    /**
     * Returns an unmodifiable view of the on-screen elements this feature draws.
     *
     * @return the widgets, in registration order
     */
    public List<HudWidget> getHudWidgets() {
        return Collections.unmodifiableList(hudWidgets);
    }

    /**
     * Returns an unmodifiable view of all sub-settings registered on this feature.
     *
     * @return the list of sub-settings
     */
    public List<Setting<?>> getSettings() {
        return Collections.unmodifiableList(settings);
    }

    /**
     * Checks whether this feature has any configurable sub-settings.
     *
     * @return {@code true} if at least one sub-setting is registered, otherwise {@code false}
     */
    public boolean hasSettings() {
        return !settings.isEmpty();
    }

    /**
     * Lifecycle hook invoked when this feature transitions from disabled to enabled.
     */
    protected void onEnable() {}

    /**
     * Lifecycle hook invoked when this feature transitions from enabled to disabled.
     */
    protected void onDisable() {}

    /**
     * Observer hook invoked for incoming non-overlay game chat messages when this feature is enabled.
     *
     * @param message the incoming chat component
     * @return the transformed component, or {@code message} unchanged
     */
    public Component onModifyGameMessage(Component message) {
        return message;
    }

    /**
     * Observer hook invoked for incoming Action Bar overlay messages when this feature is enabled.
     *
     * @param message the incoming Action Bar component
     */
    public void onActionBarMessage(Component message) {}

    /**
     * Observer hook invoked when the client receives a sound packet while this feature is enabled.
     *
     * @param soundId the sound event identifier
     * @param x       the world x-coordinate of the sound
     * @param y       the world y-coordinate of the sound
     * @param z       the world z-coordinate of the sound
     * @param volume  the sound volume
     * @param pitch   the sound pitch
     */
    public void onSoundEvent(Identifier soundId, double x, double y, double z, float volume, float pitch) {}

    /**
     * Observer hook invoked at the end of each client tick when this feature is enabled.
     *
     * @param client the active Minecraft client instance
     */
    public void onClientTick(Minecraft client) {}

    /**
     * Observer hook invoked during HUD rendering when this feature is enabled.
     *
     * @param graphics    the 26.2 GUI graphics extractor
     * @param partialTick the frame interpolation tick delta
     */
    public void onRenderHud(GuiGraphicsExtractor graphics, float partialTick) {}

    /**
     * Registers any client-side commands required by this feature.
     *
     * @param dispatcher the client Brigadier command dispatcher
     */
    public void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {}

    /**
     * Called once when the game is closing, enabled or not, to save anything that must survive.
     */
    public void onShutdown() {}

    /**
     * One line of figures on the feature's page.
     *
     * @param label the name of the figure, or a heading when there is no value
     * @param value reads the figure when the page is drawn, {@code null} for a heading
     */
    public record StatLine(String label, Supplier<String> value) {

        /**
         * Makes a heading line.
         *
         * @param label the heading
         * @return the line
         */
        public static StatLine heading(String label) {
            return new StatLine(label, null);
        }
    }

    /**
     * Returns the figures the feature shows on its page, under its settings. The list must keep the
     * same length, since the page is built once.
     *
     * @return the lines, in display order
     */
    public List<StatLine> getStatLines() {
        return List.of();
    }

    /**
     * Returns the buttons the feature has on its page, under its figures.
     *
     * @return each button's text mapped to what it does, in display order
     */
    public Map<String, Runnable> getPageActions() {
        return Map.of();
    }

    /**
     * Returns the key the feature's settings were saved under before it was renamed, so they carry
     * over once.
     *
     * @return the old key, or {@code null} if the feature was never renamed
     */
    public String getLegacyConfigKey() {
        return null;
    }

    /**
     * Returns the feature's chat commands and what each does, for {@code /qt help}.
     *
     * @return each command, with its slash, mapped to a short description, in display order
     */
    public Map<String, String> getCommandHelp() {
        return Map.of();
    }
}
