package com.qtutils.client.mixin;

import com.qtutils.client.features.cooldown.CooldownHooks;
import com.qtutils.client.features.highlight.HighlightStyle;
import com.qtutils.client.features.highlight.Highlights;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets the highlight rules make an entity glow on this computer, without any glowing effect
 * from the server, and tells Item Cooldowns about clicks.
 */
@Mixin(Minecraft.class)
public class MinecraftMixin {

    /**
     * Turns the glow on for an entity a highlight rule wants glowing.
     *
     * @param entity the entity being drawn
     * @param cir    the callback info, holding the game's answer
     */
    @Inject(method = "shouldEntityAppearGlowing", at = @At("RETURN"), cancellable = true)
    private void qtutils$glow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue()) return;
        HighlightStyle style = Highlights.styleFor(entity);
        if (style != null && style.glows()) cir.setReturnValue(true);
    }

    /**
     * Notes a left click that was sent. The game swings the hand for each one.
     *
     * @param cir the callback info
     */
    @Inject(method = "startAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;)V"))
    private void qtutils$leftClick(CallbackInfoReturnable<Boolean> cir) {
        CooldownHooks.leftClick();
    }

    /**
     * Notes a right click. The game sets its delay once it has decided to use the item.
     *
     * @param ci the callback info
     */
    @Inject(method = "startUseItem", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/Minecraft;rightClickDelay:I"))
    private void qtutils$rightClick(CallbackInfo ci) {
        CooldownHooks.rightClick();
    }
}
