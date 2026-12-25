package com.qtutils.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.qtutils.client.features.render.SmoothSkinsFeature;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.world.item.component.ResolvableProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//Lets Smooth Animated Skins draw a skin it has seen loaded while the game loads it again
@Mixin(PlayerSkinRenderCache.class)
public class PlayerSkinRenderCacheMixin {

    @ModifyReturnValue(method = "getOrDefault", at = @At("RETURN"))
    private PlayerSkinRenderCache.RenderInfo qtutils$keepLoaded(PlayerSkinRenderCache.RenderInfo info, ResolvableProfile skin) {
        return SmoothSkinsFeature.drawn(skin, info);
    }
}
