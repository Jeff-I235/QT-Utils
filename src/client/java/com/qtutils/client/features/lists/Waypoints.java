package com.qtutils.client.features.lists;

import com.qtutils.client.featuremanager.core.Guard;
import com.qtutils.client.data.GameData;
import com.qtutils.client.features.highlight.WorldGizmos;
import com.qtutils.client.features.highlight.WorldShapes;
import com.qtutils.client.features.warp.WarpIslands;
import com.qtutils.client.gui.model.GuiTheme;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the waypoints of the island the player is on: the block, a beam, and the name.
 */
public final class Waypoints {

    private static final int FILL_ALPHA = 0x59;
    private static final float LINE_WIDTH = 2f;
    //A little bigger than the block, so its faces do not flicker through the overlay
    private static final double GROW = 0.003;
    private static final double NAME_HEIGHT = 1.6;
    //The name's size at one block away. It grows with the distance, so it looks the same size from everywhere
    private static final double NAME_SCALE = 0.045;
    private static final double NAME_NEAREST = 8;
    //Names farther away are drawn here, in the same direction, since the game draws nothing past its view distance
    private static final double NAME_FARTHEST = 48;
    //Closer than this the player stands in the beam
    private static final double INSIDE_BEAM = 0.7;

    private static final Guard GUARD = new Guard("Waypoints");

    private static String area;

    private Waypoints() {
    }

    public static void register() {
        WorldGizmos.register(GUARD, Waypoints::draw);
    }

    public static void tick(Minecraft client) {
        GUARD.run(() -> area = client.level == null || ListStore.shared().waypoints().isEmpty() ? null : currentIsland());
    }

    //The island the tab list names, or null
    public static String currentIsland() {
        String named = GameData.shared().tabList().area();
        return named == null || named.isEmpty() ? null : named;
    }

    //Whether two names mean the same island
    public static boolean isSameIsland(String one, String other) {
        return one != null && other != null && WarpIslands.areaKey(one).equals(WarpIslands.areaKey(other));
    }

    /**
     * Makes a waypoint with the default name and color, and adds it to the list. Does not save.
     *
     * @param island the island
     * @param at     the block
     * @return the waypoint
     */
    public static Waypoint add(String island, BlockPos at) {
        Waypoint waypoint = new Waypoint();
        waypoint.name = Waypoint.nextName(ListStore.shared().waypoints());
        waypoint.island = island;
        waypoint.x = at.getX();
        waypoint.y = at.getY();
        waypoint.z = at.getZ();
        waypoint.color = GuiTheme.current().accent() & 0xFFFFFF;
        ListStore.shared().waypoints().add(waypoint);
        return waypoint;
    }

    private static void draw(Minecraft client, ClientLevel level, float partialTick) {
        if (area == null) return;
        Camera camera = client.gameRenderer.mainCamera();
        for (Waypoint waypoint : ListStore.shared().waypoints()) {
            if (waypoint.on && isSameIsland(waypoint.island, area)) draw(waypoint, camera, level);
        }
    }

    private static void draw(Waypoint waypoint, Camera camera, ClientLevel level) {
        Vec3 eye = camera.position();
        Vec3 middle = new Vec3(waypoint.x + 0.5, waypoint.y, waypoint.z + 0.5);
        AABB block = new AABB(waypoint.x, waypoint.y, waypoint.z, waypoint.x + 1, waypoint.y + 1, waypoint.z + 1).inflate(GROW);
        int line = 0xFF000000 | waypoint.color;
        //From inside it a filled block or beam would color the whole screen
        GizmoStyle look = block.contains(eye) ? GizmoStyle.stroke(line, LINE_WIDTH)
                : GizmoStyle.strokeAndFill(line, LINE_WIDTH, (FILL_ALPHA << 24) | waypoint.color);
        Gizmos.cuboid(block, look).setAlwaysOnTop();
        if (waypoint.beam && Math.hypot(eye.x - middle.x, eye.z - middle.z) > INSIDE_BEAM) {
            WorldShapes.beam(middle.add(0, 1, 0), level.getMaxY(), waypoint.color);
        }
        if (waypoint.showName && !waypoint.name.isEmpty()) {
            Vec3 way = middle.add(0, NAME_HEIGHT, 0).subtract(eye);
            double distance = way.length();
            if (distance > NAME_FARTHEST) way = way.scale(NAME_FARTHEST / distance);
            double size = Math.max(NAME_NEAREST, Math.min(NAME_FARTHEST, distance)) * NAME_SCALE;
            WorldShapes.outlinedText(camera, waypoint.name, eye.add(way), line, (float) size);
        }
    }
}
