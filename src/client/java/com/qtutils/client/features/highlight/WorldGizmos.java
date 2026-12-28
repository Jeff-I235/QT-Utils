package com.qtutils.client.features.highlight;

import com.qtutils.client.featuremanager.core.Guard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.gizmos.Gizmos;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lets features draw shapes in the world, such as boxes and beacon beams, with the game's own
 * debug shapes. A feature registers a drawer once; it is called every frame.
 */
public final class WorldGizmos {

    /**
     * Draws a feature's shapes for one frame with {@link Gizmos}.
     */
    @FunctionalInterface
    public interface Drawer {

        /**
         * Adds this frame's shapes.
         *
         * @param client      the client
         * @param level       the world being drawn
         * @param partialTick the fraction of a tick since the last one
         */
        void draw(Minecraft client, ClientLevel level, float partialTick);
    }

    private static final List<Drawer> DRAWERS = new CopyOnWriteArrayList<>();

    private WorldGizmos() {
    }

    /**
     * Adds a drawer.
     *
     * @param guard  the guard of whatever adds it
     * @param drawer the drawer
     */
    public static void register(Guard guard, Drawer drawer) {
        DRAWERS.add((client, level, partialTick) -> guard.run(() -> drawer.draw(client, level, partialTick)));
    }

    /**
     * Adds every feature's shapes for the frame. Called once per frame, just before the game
     * collects its shapes.
     *
     * @param extractor the level extractor that is about to collect the shapes
     */
    public static void emit(LevelExtractor extractor) {
        Minecraft client = Minecraft.getInstance();
        ClientLevel level = client.level;
        if (level == null) return;
        float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        try (Gizmos.TemporaryCollection ignored = extractor.collectPerFrameMainThreadGizmos()) {
            HighlightRenderer.emit(level, partialTick);
            for (Drawer drawer : DRAWERS) drawer.draw(client, level, partialTick);
        }
    }
}
