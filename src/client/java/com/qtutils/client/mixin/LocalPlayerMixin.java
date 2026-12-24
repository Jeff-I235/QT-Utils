package com.qtutils.client.mixin;

import com.qtutils.client.features.render.SmoothStepFeature;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//Tells Smooth Autostep how each move of the player went. It only looks and changes nothing
@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {

    @Unique
    private double qtutils$yBefore;
    @Unique
    private boolean qtutils$groundBefore;

    @Inject(method = "move", at = @At("HEAD"))
    private void qtutils$beforeMove(MoverType type, Vec3 movement, CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        qtutils$yBefore = player.getY();
        qtutils$groundBefore = player.onGround();
    }

    @Inject(method = "move", at = @At("RETURN"))
    private void qtutils$afterMove(MoverType type, Vec3 movement, CallbackInfo ci) {
        if (type != MoverType.SELF) return;
        LocalPlayer player = (LocalPlayer) (Object) this;
        SmoothStepFeature.moved(player, qtutils$groundBefore, player.getY() - qtutils$yBefore);
    }
}
