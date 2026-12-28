package com.qtutils.client.features.highlight;

import net.minecraft.client.Camera;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Shapes more than one feature draws in the world. Call them from a {@link WorldGizmos.Drawer}.
 */
public final class WorldShapes {

    //How many pixels of text are one block at scale 1
    public static final double TEXT_PIXELS = 16.0;

    private static final double BEAM_CORE = 0.2;
    private static final double BEAM_GLOW = 0.45;
    private static final int BEAM_CORE_ALPHA = 0xC0;
    private static final int BEAM_GLOW_ALPHA = 0x50;
    //How far the outline is behind the text, at scale 1
    private static final double OUTLINE_BEHIND = 0.02;

    private WorldShapes() {
    }

    /**
     * Draws a beacon beam. Blocks in front of it hide it.
     *
     * @param base the middle of its bottom
     * @param top  the height it goes up to
     * @param rgb  the color
     */
    public static void beam(Vec3 base, double top, int rgb) {
        column(base, top, BEAM_GLOW, (BEAM_GLOW_ALPHA << 24) | (rgb & 0xFFFFFF));
        column(base, top, BEAM_CORE, (BEAM_CORE_ALPHA << 24) | (rgb & 0xFFFFFF));
    }

    private static void column(Vec3 base, double top, double half, int argb) {
        AABB column = new AABB(base.x - half, base.y, base.z - half, base.x + half, top, base.z + half);
        Gizmos.cuboid(column, GizmoStyle.fill(argb));
    }

    /**
     * Draws text with a black outline that faces the player and shows through everything. The outline is black copies one
     * text pixel to every side, since the game's own outlined text cannot be drawn through blocks.
     *
     * @param camera the camera
     * @param text   the text
     * @param at     where its middle is
     * @param argb   the color
     * @param scale  the size
     */
    public static void outlinedText(Camera camera, String text, Vec3 at, int argb, float scale) {
        TextGizmo.Style black = TextGizmo.Style.forColorAndCentered(0xFF000000).withScale(scale);
        double pixel = scale / TEXT_PIXELS;
        Vec3 left = new Vec3(camera.leftVector()).scale(pixel);
        Vec3 up = new Vec3(camera.upVector()).scale(pixel);
        //A little further away, so the text stays in front
        Vec3 behind = at.add(new Vec3(camera.forwardVector()).scale(OUTLINE_BEHIND * scale));
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                if (x == 0 && y == 0) continue;
                Gizmos.billboardText(text, behind.add(left.scale(x)).add(up.scale(y)), black).setAlwaysOnTop();
            }
        }
        Gizmos.billboardText(text, at, TextGizmo.Style.forColorAndCentered(argb).withScale(scale)).setAlwaysOnTop();
    }
}
