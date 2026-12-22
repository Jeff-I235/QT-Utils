package com.qtutils.client.featuremanager.core;

import com.qtutils.client.data.GameData;
import com.mojang.brigadier.CommandDispatcher;
import com.qtutils.client.hud.HudRenderer;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Holds every feature and passes each game event on to the ones that are switched on, in the order
 * they were registered.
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
            feature.onEnable();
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
     * Dispatches an incoming chat message through all enabled features sequentially, and through the
     * features that keep counting while switched off.
     *
     * @param message the incoming chat component
     * @return the resulting chat component after all active transformations
     */
    public Component dispatchModifyGameMessage(Component message) {
        Component current = message;
        for (Feature feature : features) {
            if (feature.isEnabled() || feature.tracksWhileDisabled()) {
                current = feature.onModifyGameMessage(current);
            }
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
                feature.onActionBarMessage(message);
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
            if (feature.isEnabled()) feature.onCommandSent(command);
        }
    }

    /**
     * Asks the enabled features whether an entity should not be drawn.
     *
     * @param entity the entity about to be drawn
     * @return {@code true} if one of them hides it
     */
    public boolean hidesEntity(Entity entity) {
        for (Feature feature : features) {
            if (feature.isEnabled() && feature.hidesEntity(entity)) return true;
        }
        return false;
    }

    //Whether an enabled feature wants an entity's floating name left out
    public boolean hidesNameTag(Entity entity) {
        for (Feature feature : features) {
            if (feature.isEnabled() && feature.hidesNameTag(entity)) return true;
        }
        return false;
    }

    /**
     * Asks the enabled features whether a sound the server sent should not be played.
     *
     * @param soundId the sound event identifier
     * @return {@code true} if one of them mutes it
     */
    public boolean blocksSound(Identifier soundId) {
        for (Feature feature : features) {
            if (feature.isEnabled() && feature.blocksSound(soundId)) return true;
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
                feature.onSoundEvent(soundId, x, y, z, volume, pitch);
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
        data.newTick();
        for (Feature feature : features) {
            if (feature.isEnabled() || feature.tracksWhileDisabled()) {
                feature.deliver(data);
                feature.onClientTick(client);
            }
        }
    }

    /**
     * Dispatches HUD rendering calls to all enabled features.
     *
     * @param graphics    the 26.2 GUI graphics extractor
     * @param partialTick the frame interpolation tick delta
     */
    public void dispatchRenderHud(GuiGraphicsExtractor graphics, float partialTick) {
        for (Feature feature : features) {
            if (feature.isEnabled()) {
                feature.onRenderHud(graphics, partialTick);
                HudRenderer.drawInGame(graphics, feature.getHudWidgets());
            }
        }
    }

    /**
     * Tells every feature, enabled or not, that the game is closing.
     */
    public void dispatchShutdown() {
        for (Feature feature : features) {
            feature.onShutdown();
        }
    }

    /**
     * Registers client-side commands for all registered features.
     *
     * @param dispatcher the client Brigadier command dispatcher
     */
    public void registerAllCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        for (Feature feature : features) {
            feature.registerCommands(dispatcher);
        }
    }
}