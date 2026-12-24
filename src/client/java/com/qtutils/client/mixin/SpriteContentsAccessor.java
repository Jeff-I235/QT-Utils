package com.qtutils.client.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Lets Dark Mode recolor a texture it just loaded, before the game makes the smaller copies used at
 * a distance.
 */
@Mixin(SpriteContents.class)
public interface SpriteContentsAccessor {

    /**
     * Returns the whole picture, with every frame of an animated texture.
     *
     * @return the picture
     */
    @Accessor("originalImage")
    NativeImage qtutils$getOriginalImage();
}
