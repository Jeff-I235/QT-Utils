package com.qtutils.client.featuremanager.core;

import com.qtutils.client.data.ChatObserver;
import com.qtutils.client.data.TabListObserver;
import com.qtutils.client.data.SidebarObserver;
import com.qtutils.client.data.GameData;
import com.qtutils.client.data.EntityObserver;
import com.mojang.brigadier.CommandDispatcher;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.Setting;
import com.qtutils.client.hud.HudWidget;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One feature of the mod. A subclass gives its name, description and category, and can name a
 * subgroup and split its settings into parts with pages of their own. It registers its
 * settings and on-screen elements in its constructor, and overrides the hooks it needs: chat in,
 * action bar, sounds, ticks, HUD drawing, commands and shutdown. The {@link FeatureManager} calls
 * the hooks only while the feature is on, except {@link #onShutdown()} and
 * {@link #registerCommands}, which every feature gets.
 */
public abstract class Feature {

    private final List<TabListObserver> tabListObservers = new ArrayList<>();
    private final List<SidebarObserver> sidebarObservers = new ArrayList<>();
    private final List<EntityObserver> entityObservers = new ArrayList<>();
    private final List<ChatObserver> chatObservers = new ArrayList<>();
    private final List<ChatObserver> hiddenChatObservers = new ArrayList<>();
    private final String name;
    private final String description;
    private final Category category;
    private final List<Setting<?>> settings = new ArrayList<>();
    private final List<HudWidget> hudWidgets = new ArrayList<>();
    private final Map<HudWidget, BooleanSetting> hudSwitches = new HashMap<>();
    private final List<Part> parts = new ArrayList<>();
    //The part settings are being registered into, or null before the first one
    private Part currentPart;
    private boolean enabled;
    private boolean ayor;
    private final Guard guard;
    private boolean cleanedUp;

    /**
     * A part of a feature with its own page in the settings window and its own on and off switch,
     * such as Golem Tools' Helper GUIs. The feature is on while any of its parts is.
     *
     * @param title       the page title
     * @param description the line under the title
     * @param on          the part's switch, saved with the other settings
     * @param settings    the settings shown on the part's page, filled in while the feature is built
     */
    public record Part(String title, String description, BooleanSetting on, List<Setting<?>> settings) {}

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
        this.guard = new Guard(name);
        this.description = description;
        this.category = category;
        //A secret feature always starts off, whatever it asks for
        this.enabled = defaultEnabled && !isSecret();
    }

    /**
     * Marks the whole feature as use at your own risk, for a feature that automates something. The
     * settings window adds a dark blue [AYOR] tag to its pages.
     */
    protected void markAyor() {
        this.ayor = true;
    }

    /**
     * Tells whether the feature is marked use at your own risk.
     *
     * @return {@code true} if the settings window tags its pages
     */
    public boolean isAyor() {
        return ayor;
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
     * Returns the heading this feature's pages sit under inside its category, such as Golem in
     * End, or {@code null} to list them straight under the category.
     *
     * @return the subgroup, or {@code null}
     */
    public String getSubgroup() {
        return null;
    }

    /**
     * Returns the name the settings window lists this feature's page under. The config keeps
     * using {@link #getName()}, so this can change without losing saved settings.
     *
     * @return the page title
     */
    public String getPageTitle() {
        return name;
    }

    /**
     * Returns the name of the switch at the top of this feature's page.
     *
     * @return the name
     */
    public String getSwitchName() {
        return "Enabled";
    }

    /**
     * Returns the feature this one cannot work without. When the player turns this one on, the other
     * comes on too, and when they turn the other off, this one goes off; see
     * {@link FeatureManager#switchTo}. It has no page of its own: its switch and settings are on the
     * other's page, under this one's page title. For features without parts.
     *
     * @return the other feature, or {@code null}
     */
    public Feature getRequirement() {
        return null;
    }

    /**
     * Returns the parts of this feature, each with its own page, in order.
     *
     * @return the parts; empty for a feature with a single page
     */
    public List<Part> getParts() {
        return Collections.unmodifiableList(parts);
    }

    /**
     * Turns one part on or off. Turning a part on while the whole feature is off turns only that
     * part on; the feature is on while any part is.
     *
     * @param part the part
     * @param on   the new state
     */
    public void setPartEnabled(Part part, boolean on) {
        if (on && !enabled) {
            for (Part other : parts) other.on().setValue(false);
        }
        part.on().setValue(on);
        boolean any = false;
        for (Part other : parts) any |= other.on().getValue();
        setEnabled(any);
    }

    /**
     * Tells whether a part is working: the feature is on and so is the part.
     *
     * @param part the part
     * @return {@code true} if on
     */
    public boolean isPartOn(Part part) {
        return isEnabled() && part.on().getValue();
    }

    //Whether the player has a part switched on, also while an error keeps the feature from working
    public boolean isPartSwitchedOn(Part part) {
        return enabled && part.on().getValue();
    }

    //Whether the player has this feature switched on, which is what is saved. An error does not change it
    public boolean isSwitchedOn() {
        return enabled;
    }

    /**
     * Returns what everything calls this feature through, so an error in it only stops this feature. Whatever the feature
     * registers outside of itself must go through it as well.
     *
     * @return the guard
     */
    public final Guard guard() {
        return guard;
    }

    //Whether an error stopped this feature, or the one it needs, until the game restarts
    public final boolean isStopped() {
        return guard.isStopped() || getRequirement() != null && getRequirement().isStopped();
    }

    //Lets go of what the feature holds once after it was stopped. Not at the error itself, which can be in the middle of anything
    final void cleanUpIfStopped() {
        if (cleanedUp || !isStopped()) return;
        cleanedUp = true;
        if (enabled) guard.attempt(this::onDisable);
    }

    /**
     * Returns whether this feature is working: switched on, and not stopped by an error.
     *
     * @return {@code true} if it is
     */
    public boolean isEnabled() {
        return enabled && !isStopped();
    }

    /**
     * Sets the enabled state of this feature and triggers lifecycle callbacks on state change.
     *
     * @param enabled the new enabled state
     */
    public void setEnabled(boolean enabled) {
        if (this.enabled == enabled) return;
        //Turning on a feature whose parts are all off turns them all on, or it would do nothing
        if (enabled && !parts.isEmpty() && parts.stream().noneMatch(part -> part.on().getValue())) {
            for (Part part : parts) part.on().setValue(true);
        }
        this.enabled = enabled;
        if (isStopped()) return;
        guard.run(enabled ? this::onEnable : this::onDisable);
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
        if (currentPart != null) currentPart.settings().add(setting);
        return setting;
    }

    /**
     * Starts a new part of this feature: settings registered after this go on the part's own
     * page. Settings registered before the first part are shared: they are at the end of every
     * part's page.
     *
     * @param title       the page title, also the switch's saved name unless it is given a key
     * @param description the line under the title, may be empty
     * @return the part
     */
    protected Part startPart(String title, String description) {
        BooleanSetting on = new BooleanSetting(title, "", false);
        settings.add(on);
        Part part = new Part(title, description, on, new ArrayList<>());
        parts.add(part);
        currentPart = part;
        return part;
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
     * Registers an on-screen element together with the setting that shows it, so the GUI editor can
     * open that setting.
     *
     * @param widget  the widget to register
     * @param shownBy the setting that switches it on and off, registered on this feature
     * @param <T>     the concrete widget type
     * @return the registered widget
     */
    protected <T extends HudWidget> T registerHudWidget(T widget, BooleanSetting shownBy) {
        hudSwitches.put(widget, shownBy);
        return registerHudWidget(widget);
    }

    /**
     * Returns the setting that shows an on-screen element.
     *
     * @param widget one of this feature's widgets
     * @return the setting, or {@code null} if the feature's own switch shows it
     */
    public BooleanSetting getHudSwitch(HudWidget widget) {
        return hudSwitches.get(widget);
    }

    /**
     * Returns the island this feature works on, which the GUI editor can filter by.
     *
     * @return the island's name as the tab list has it, or {@code null} if it works on all of them
     */
    public String getIsland() {
        return category.getIsland();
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

    //Subscribes to the tab list; it is handed over each tick this feature ticks, before onClientTick
    protected final void observeTabList(TabListObserver observer) {
        tabListObservers.add(observer);
    }

    //Subscribes to the sidebar, handed over like the tab list
    protected final void observeSidebar(SidebarObserver observer) {
        sidebarObservers.add(observer);
    }

    //Subscribes to the entities, handed over like the tab list
    protected final void observeEntities(EntityObserver observer) {
        entityObservers.add(observer);
    }

    //Subscribes to incoming chat; it is handed over as it arrives, before onModifyGameMessage
    protected final void observeChat(ChatObserver observer) {
        chatObservers.add(observer);
    }

    //Subscribes to the chat messages a feature or another mod cancelled, handed over like the rest of chat
    protected final void observeHiddenChat(ChatObserver observer) {
        hiddenChatObservers.add(observer);
    }

    //Hands a chat message to the subscribers
    void deliverChat(String text, long now, boolean hidden) {
        for (ChatObserver observer : hidden ? hiddenChatObservers : chatObservers) observer.onChat(text, now, hidden);
    }

    //Hands this tick's game data to the subscribers
    void deliver(GameData data) {
        for (SidebarObserver observer : sidebarObservers) observer.onSidebar(data.sidebar());
        for (TabListObserver observer : tabListObservers) observer.onTabList(data.tabList());
        for (EntityObserver observer : entityObservers) observer.onEntities(data.entities());
    }

    /**
     * Hook for changing incoming non-overlay game chat messages while this feature is enabled. A
     * feature that only reads chat subscribes with {@link #observeChat} instead.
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
     * Asks whether a chat message should not be shown. Features still read it through
     * {@link #observeHiddenChat}, not {@link #observeChat}.
     *
     * @param text the message without formatting
     * @return {@code true} to hide it
     */
    public boolean hidesChat(String text) {
        return false;
    }

    /**
     * Asks whether a sound should not be played, whether the server sent it or the game plays it on
     * its own. Features still hear the server's sounds through {@link #onSoundEvent}.
     *
     * @param soundId the sound event identifier
     * @return {@code true} to mute it
     */
    public boolean blocksSound(Identifier soundId) {
        return false;
    }

    /**
     * Observer hook invoked when the game sends a command to the server, after the other checks
     * let it through, while this feature is enabled.
     *
     * @param command the command without its slash
     */
    public void onCommandSent(String command) {}

    /**
     * Tells whether the feature keeps reading chat and the world while it is switched off, so that
     * what it counts stays complete. Its on-screen elements still follow the switch.
     *
     * @return {@code true} to keep counting
     */
    public boolean tracksWhileDisabled() {
        return false;
    }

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
     * Returns the buttons the feature has at the bottom of its page. They are for things that
     * cannot be undone, so each asks for a second click before it runs.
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
