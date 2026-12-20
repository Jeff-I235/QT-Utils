package com.qtutils.client.features.highlight;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the hitbox boxes of highlighted entities with the game's own debug shapes, the ones the
 * F3+B hitboxes use, but only for the entities the rules pick.
 */
public final class HighlightRenderer {

    private static final float LINE_WIDTH = 3f;

    private HighlightRenderer() {
    }

    /**
     * Adds a box for every highlighted entity that wants one. Must run while the frame's shapes
     * are being collected.
     *
     * @param level       the world being drawn
     * @param partialTick the fraction of a tick since the last one
     */
    public static void emit(ClientLevel level, float partialTick) {
        if (Highlights.entities().isEmpty()) return;
        for (Entity entity : level.entitiesForRendering()) {
            HighlightStyle style = Highlights.entities().styleFor(entity);
            if (style == null || !style.boxes()) continue;
            //The box follows the smooth position, not the position of the last tick
            Vec3 shift = entity.getPosition(partialTick).subtract(entity.position());
            AABB box = entity.getBoundingBox().move(shift.x, shift.y, shift.z);
            GizmoProperties shape = Gizmos.cuboid(box, GizmoStyle.stroke(style.argb(), LINE_WIDTH));
            if (style.throughWalls()) shape.setAlwaysOnTop();
        }
    }
}
