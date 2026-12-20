package com.qtutils.client.mixin;

import com.qtutils.client.features.highlight.HighlightStyle;
import com.qtutils.client.features.highlight.Highlights;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets the highlight rules make an entity glow on this computer, without any glowing effect
 * from the server.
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
        HighlightStyle style = Highlights.entities().styleFor(entity);
        if (style != null && style.glows()) cir.setReturnValue(true);
    }
}
