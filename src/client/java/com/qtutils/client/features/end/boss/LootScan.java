package com.qtutils.client.features.end.boss;

import com.qtutils.client.features.end.boss.LootWindow.Reading;
import com.qtutils.client.features.end.boss.LootWindow.Verdict;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Reads the floating labels loot shows where it lies while its window is open, and tells everything
 * that subscribed about each drop, once.
 *
 * @param <D> a drop
 */
public final class LootScan<D> {

    //Something that wants every label near the loot, for debugging
    @FunctionalInterface
    public interface LabelListener<D> {

        /**
         * Called for a label, each tick it is there.
         *
         * @param entity   the entity showing it
         * @param distance how far it is from the loot, in blocks
         * @param reading  what was done with it
         */
        void onLabel(Entity entity, double distance, Reading<D> reading);
    }

    private final LootWindow<D> window;
    private final double radius;
    private final List<Consumer<D>> dropListeners = new ArrayList<>();
    private final List<LabelListener<D>> labelListeners = new ArrayList<>();
    //Where the loot lies, if that is known; else it is looked for around the player
    private boolean hasPlace;
    private double placeX;
    private double placeY;
    private double placeZ;

    /**
     * Creates the scan.
     *
     * @param window decides when labels are read and which count
     * @param radius how far from the loot's place a label can be, in blocks
     */
    public LootScan(LootWindow<D> window, double radius) {
        this.window = window;
        this.radius = radius;
    }

    //Subscribes to the drops
    public void onDrop(Consumer<D> listener) {
        dropListeners.add(listener);
    }

    //Subscribes to every label
    public void onLabel(LabelListener<D> listener) {
        labelListeners.add(listener);
    }

    //Starts looking for loot around the player
    public void open() {
        hasPlace = false;
        window.open();
    }

    //Starts looking for loot around a place
    public void openAt(double x, double y, double z) {
        open();
        hasPlace = true;
        placeX = x;
        placeY = y;
        placeZ = z;
    }

    public void close() {
        window.close();
    }

    /**
     * Reads the labels while the window is open. Call once a tick.
     *
     * @param client   the client
     * @param entities this tick's entities
     */
    public void tick(Minecraft client, Iterable<Entity> entities) {
        if (!window.isOpen()) return;
        if (client.level == null || client.player == null) {
            close();
            return;
        }
        int age = window.advance();
        double x = hasPlace ? placeX : client.player.getX();
        double y = hasPlace ? placeY : client.player.getY();
        double z = hasPlace ? placeZ : client.player.getZ();
        for (Entity entity : entities) {
            if (entity instanceof Player) continue;
            Component name = entity.getCustomName();
            if (name == null) continue;
            double distanceSqr = entity.distanceToSqr(x, y, z);
            if (distanceSqr > radius * radius) continue;
            Reading<D> reading = LabelRules.isNew(entity.tickCount, age)
                    ? window.read(entity.getId(), LootLabels.legacy(name)) : new Reading<>(Verdict.OLD, null);
            if (reading.verdict() == Verdict.COUNTED) {
                for (Consumer<D> listener : dropListeners) listener.accept(reading.drop());
            }
            for (LabelListener<D> listener : labelListeners) {
                listener.onLabel(entity, Math.sqrt(distanceSqr), reading);
            }
        }
    }
}
