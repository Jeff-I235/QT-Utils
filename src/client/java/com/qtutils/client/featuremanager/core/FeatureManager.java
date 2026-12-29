package com.qtutils.client.featuremanager.core;

import com.qtutils.client.data.GameData;
import com.mojang.brigadier.CommandDispatcher;
import com.qtutils.client.hud.HudRenderer;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Holds every feature and passes each game event on to the ones that are switched on, in the order
 * they were registered. Each is called through its {@link Guard}, so an error in one stops only that one.
 */
public class FeatureManager {

    private final List<Feature> features = new ArrayList<>();

    /**
     * Registers a feature strategy and invokes its enable hook if active by default.
     *
     * @param feature the feature instance to register
     */
    public void register(Feature feature) {
        features.add(feature);
        if (feature.isEnabled()) {
            feature.guard().run(feature::onEnable);
        }
    }

    /**
     * Switches a feature because the player asked for it. Turning one on also turns on what it needs,
     * and turning one off also turns off everything that needs it.
     *
     * @param feature the feature
     * @param on      the new state
     */
    public void switchTo(Feature feature, boolean on) {
        if (!on) {
            for (Feature other : dependentsOf(feature)) switchTo(other, false);
        } else if (feature.getRequirement() != null) {
            switchTo(feature.getRequirement(), true);
        }
        feature.setEnabled(on);
    }

    //The features that need this one
    public List<Feature> dependentsOf(Feature feature) {
        return features.stream().filter(other -> other.getRequirement() == feature).toList();
    }

    /**
     * Turns off every feature that needs one that is off. For after loading, which must never turn on
     * something the player did not turn on.
     */
    public void settleRequirements() {
        for (Feature feature : features) {
            Feature needed = feature.getRequirement();
            if (needed != null && !needed.isSwitchedOn()) switchTo(feature, false);
        }
    }

    /**
     * Returns an unmodifiable view of all registered features.
     *
     * @return the list of registered features
     */
    public List<Feature> getFeatures() {
        return Collections.unmodifiableList(features);
    }

    /**
     * Returns all registered features belonging to the specified category.
     *
     * @param category the category filter
     * @return a list of matching features
     */
    public List<Feature> getByCategory(Category category) {
        return features.stream()
                .filter(f -> f.getCategory() == category)
                .toList();
    }

    /**
     * Passes incoming chat to the enabled features that subscribed to it, and to the ones that keep
     * counting while switched off.
     *
     * @param text   the message without formatting
     * @param now    the current time in milliseconds
     * @param hidden {@code true} if a feature or another mod cancelled the message
     */
    public void dispatchChat(String text, long now, boolean hidden) {
        for (Feature feature : features) {
            if (runs(feature)) feature.guard().run(() -> feature.deliverChat(text, now, hidden));
        }
    }

    /**
     * Lets each enabled feature change an incoming chat message, one after the other.
     *
     * @param message the incoming chat component
     * @return the resulting chat component after all active transformations
     */
    public Component dispatchModifyGameMessage(Component message) {
        Component current = message;
        for (Feature feature : features) {
            if (!feature.isEnabled()) continue;
            Component before = current;
            current = feature.guard().ask(before, () -> feature.onModifyGameMessage(before));
        }
        return current;
    }

    /**
     * Dispatches an incoming Action Bar overlay message to all enabled features.
     *
     * @param message the incoming Action Bar component
     */
    public void dispatchActionBarMessage(Component message) {
        for (Feature feature : features) {
            if (feature.isEnabled()) {
                feature.guard().run(() -> feature.onActionBarMessage(message));
            }
        }
    }

    /**
     * Tells the enabled features about a command the game is sending.
     *
     * @param command the command without its slash
     */
    public void dispatchCommandSent(String command) {
        for (Feature feature : features) {
            if (feature.isEnabled()) feature.guard().run(() -> feature.onCommandSent(command));
        }
    }

    /**
     * Asks the enabled features whether a chat message should not be shown.
     *
     * @param text the message without formatting
     * @return {@code true} if one of them hides it
     */
    public boolean hidesChat(String text) {
        for (Feature feature : features) {
            if (feature.isEnabled() && feature.guard().test(() -> feature.hidesChat(text))) return true;
        }
        return false;
    }

    /**
     * Asks the enabled features whether a sound should not be played.
     *
     * @param soundId the sound event identifier
     * @return {@code true} if one of them mutes it
     */
    public boolean blocksSound(Identifier soundId) {
        for (Feature feature : features) {
            if (feature.isEnabled() && feature.guard().test(() -> feature.blocksSound(soundId))) return true;
        }
        return false;
    }

    /**
     * Dispatches an incoming sound event to all enabled features.
     *
     * @param soundId the sound event identifier
     * @param x       the world x-coordinate of the sound
     * @param y       the world y-coordinate of the sound
     * @param z       the world z-coordinate of the sound
     * @param volume  the sound volume
     * @param pitch   the sound pitch
     */
    public void dispatchSoundEvent(Identifier soundId, double x, double y, double z, float volume, float pitch) {
        for (Feature feature : features) {
            if (feature.isEnabled()) {
                feature.guard().run(() -> feature.onSoundEvent(soundId, x, y, z, volume, pitch));
            }
        }
    }

    /**
     * Dispatches end-of-tick updates to all enabled features, and to the features that keep counting
     * while switched off.
     *
     * @param client the active Minecraft client instance
     */
    public void dispatchClientTick(Minecraft client) {
        GameData data = GameData.shared();
        for (Feature feature : features) {
            feature.cleanUpIfStopped();
            if (!runs(feature)) continue;
            feature.guard().run(() -> {
                feature.deliver(data);
                feature.onClientTick(client);
            });
        }
    }

    private static boolean runs(Feature feature) {
        return feature.isEnabled() || feature.tracksWhileDisabled() && !feature.isStopped();
    }

    /**
     * Dispatches HUD rendering calls to all enabled features.
     *
     * @param graphics    the 26.2 GUI graphics extractor
     * @param partialTick the frame interpolation tick delta
     */
    public void dispatchRenderHud(GuiGraphicsExtractor graphics, float partialTick) {
        Matrix3x2f start = new Matrix3x2f(graphics.pose());
        for (Feature feature : features) {
            if (!feature.isEnabled()) continue;
            feature.guard().run(() -> {
                feature.onRenderHud(graphics, partialTick);
                HudRenderer.drawInGame(graphics, feature.getHudWidgets());
            });
            //An error can leave the drawing moved or scaled for the next one
            if (feature.isStopped()) graphics.pose().set(start);
        }
    }

    /**
     * Tells every feature, enabled or not, that the game is closing.
     */
    public void dispatchShutdown() {
        for (Feature feature : features) {
            feature.guard().attempt(feature::onShutdown);
        }
    }

    /**
     * Registers client-side commands for all registered features.
     *
     * @param dispatcher the client Brigadier command dispatcher
     */
    public void registerAllCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        for (Feature feature : features) {
            feature.guard().attempt(() -> feature.registerCommands(dispatcher));
        }
    }
}