package com.qtutils.client.mixin;

import com.qtutils.client.features.render.CustomHandHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets the Custom Hand feature change how long the local player's arm swing lasts. Other
 * entities, and the server's own copy of the player, are left alone.
 */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {

    /**
     * Scales the swing length for the player on this computer.
     *
     * @param cir the callback info, holding Minecraft's length
     */
    @Inject(method = "getCurrentSwingDuration", at = @At("RETURN"), cancellable = true)
    private void qtutils$swingDuration(CallbackInfoReturnable<Integer> cir) {
        if ((Object) this != Minecraft.getInstance().player) return;
        cir.setReturnValue(CustomHandHooks.swingDuration(cir.getReturnValue()));
    }
}
