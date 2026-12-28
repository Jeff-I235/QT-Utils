package com.qtutils.client.features.render;

import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.mixin.ParticleAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * Leaves particles right by the player out of the drawing in first person. They stay in the world, and show once they
 * are further away.
 */
public final class HideCloseParticlesFeature extends Feature {

    private static HideCloseParticlesFeature instance;

    public HideCloseParticlesFeature() {
        super("Hide Close Particles", "Hides particles within half a block of you in first person.",
                Category.VISUALS, false);
        instance = this;
    }

    /**
     * Tells whether a particle is left out of this frame.
     *
     * @param particle    the particle
     * @param camera      the camera it would be drawn for
     * @param partialTick how much of the tick has passed
     */
    public static boolean hides(Particle particle, Camera camera, float partialTick) {
        HideCloseParticlesFeature feature = instance;
        if (feature == null || !feature.isEnabled() || camera.isDetached()) return false;
        return feature.guard().test(() -> isClose(particle, camera, partialTick));
    }

    private static boolean isClose(Particle particle, Camera camera, float partialTick) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || camera.entity() != player) return false;
        //Both where they are drawn, which between two ticks is not where they are
        ParticleAccessor at = (ParticleAccessor) particle;
        return CloseParticles.isClose(
                Mth.lerp(partialTick, at.qtutils$getXo(), at.qtutils$getX()) - Mth.lerp(partialTick, player.xo, player.getX()),
                Mth.lerp(partialTick, at.qtutils$getYo(), at.qtutils$getY()) - Mth.lerp(partialTick, player.yo, player.getY()),
                Mth.lerp(partialTick, at.qtutils$getZo(), at.qtutils$getZ()) - Mth.lerp(partialTick, player.zo, player.getZ()),
                player.getBbWidth(), player.getBbHeight());
    }
}
