package com.qtutils.client.mixin;

import com.qtutils.client.features.render.SmoothStepFeature;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//Lowers the first person camera for Smooth Autostep, right after the game has placed it
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V", shift = At.Shift.AFTER))
    private void qtutils$smoothStep(DeltaTracker delta, CallbackInfo ci) {
        Camera camera = (Camera) (Object) this;
        //Third person, or watching something else
        if (camera.isDetached() || camera.entity() != Minecraft.getInstance().player) return;
        double below = SmoothStepFeature.cameraBelow(camera.getCameraEntityPartialTicks(delta));
        if (below <= 0) return;
        Vec3 position = camera.position();
        setPosition(position.x, position.y - below, position.z);
    }
}
