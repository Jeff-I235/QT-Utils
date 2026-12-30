package com.qtutils.client.features.end.dragon;

import com.qtutils.client.features.end.dragon.DragonAim.Point;
import com.qtutils.client.features.end.dragon.DragonAim.Shot;
import com.qtutils.client.features.util.ServerPing;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.phys.Vec3;

/**
 * A ring on the screen where the crosshair has to be for an arrow to meet the dragon. It only draws; it never moves the
 * player's aim or shoots.
 */
final class AimMarker {

    //The middle of the dragon's body, 3 blocks high, above its position
    private static final double BODY_MIDDLE = 1.5;
    //An arrow starts a little below the eyes
    private static final double BELOW_EYES = 0.1;
    //How far from the camera the ring is drawn, its size there and its lines
    private static final double DRAW_DISTANCE = 8.0;
    private static final double RADIUS = 0.14;
    private static final int SIDES = 24;
    private static final float LINE_WIDTH = 3.0f;
    private static final float DOT_SIZE = 8.0f;

    private final DragonAim aim = new DragonAim();
    private final AimCheck check = new AimCheck();
    private EnderDragon dragon;
    //From the dragon on the screen to the point to aim at, for this tick and the last one, or null while there is nothing to show
    private Vec3 lead;
    private Vec3 lastLead;

    /**
     * Follows the dragon. Call once a tick.
     *
     * @param client the client
     * @param nearby the entities around the player
     */
    void tick(Minecraft client, Iterable<Entity> nearby) {
        EnderDragon seen = null;
        for (Entity entity : nearby) {
            if (entity instanceof EnderDragon found && DragonFeature.isUp(found)
                    && (seen == null || found.distanceToSqr(client.player) < seen.distanceToSqr(client.player))) {
                seen = found;
            }
        }
        if (seen != dragon) {
            restart();
            dragon = seen;
        }
        lastLead = lead;
        lead = null;
        if (dragon == null) return;
        Vec3 middle = dragon.position().add(0, BODY_MIDDLE, 0);
        aim.track(point(middle));
        check.tick(point(middle));
        LocalPlayer player = client.player;
        if (!aim.isReady() || !(player.getMainHandItem().getItem() instanceof BowItem)) return;
        double delay = DragonAim.delay(ServerPing.shared().millis(Util.getMillis()));
        Shot shot = aim.shot(point(player.getEyePosition().subtract(0, BELOW_EYES, 0)), delay);
        if (shot == null) return;
        lead = new Vec3(shot.aim().x(), shot.aim().y(), shot.aim().z()).subtract(middle);
        check.expect(shot.meet(), delay + shot.flight());
    }

    //A dragon that just spawned starts at no age, even if it was seen before
    void restart() {
        aim.reset();
        check.stopWaiting();
        lead = null;
        lastLead = null;
        dragon = null;
    }

    //How far off the marker was since the last call, or null if it showed nothing
    String takeReport() {
        return check.takeReport();
    }

    /**
     * Draws the ring for one frame.
     *
     * @param client      the client
     * @param partialTick the fraction of a tick since the last one
     * @param rgb         its color
     */
    void draw(Minecraft client, float partialTick, int rgb) {
        if (lead == null || dragon == null || client.player == null) return;
        Vec3 ahead = lastLead == null ? lead : lastLead.lerp(lead, partialTick);
        Vec3 target = dragon.getPosition(partialTick).add(0, BODY_MIDDLE, 0).add(ahead);
        Vec3 way = target.subtract(client.player.getEyePosition(partialTick).subtract(0, BELOW_EYES, 0)).normalize();
        Camera camera = client.gameRenderer.mainCamera();
        Vec3 middle = camera.position().add(way.scale(DRAW_DISTANCE));
        Vec3 left = new Vec3(camera.leftVector()).scale(RADIUS);
        Vec3 up = new Vec3(camera.upVector()).scale(RADIUS);
        int argb = 0xFF000000 | rgb;
        Vec3 from = middle.add(left);
        for (int side = 1; side <= SIDES; side++) {
            double angle = 2 * Math.PI * side / SIDES;
            Vec3 to = middle.add(left.scale(Math.cos(angle))).add(up.scale(Math.sin(angle)));
            Gizmos.line(from, to, argb, LINE_WIDTH).setAlwaysOnTop();
            from = to;
        }
        Gizmos.point(middle, argb, DOT_SIZE).setAlwaysOnTop();
    }

    private static Point point(Vec3 at) {
        return new Point(at.x, at.y, at.z);
    }
}
