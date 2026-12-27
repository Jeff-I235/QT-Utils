package com.qtutils.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.qtutils.client.features.render.HideCloseParticlesFeature;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.QuadParticleGroup;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//Leaves out the particles Hide Close Particles hides. All flat particles come through here
@Mixin(QuadParticleGroup.class)
public abstract class QuadParticleGroupMixin {

    @WrapWithCondition(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/particle/SingleQuadParticle;extract(Lnet/minecraft/client/renderer/state/level/QuadParticleRenderState;Lnet/minecraft/client/Camera;F)V"))
    private boolean qtutils$isShown(SingleQuadParticle particle, QuadParticleRenderState state, Camera camera, float partialTick) {
        return !HideCloseParticlesFeature.hides(particle, camera, partialTick);
    }
}
