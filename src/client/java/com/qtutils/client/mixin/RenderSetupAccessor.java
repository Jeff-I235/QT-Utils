package com.qtutils.client.mixin;

import net.minecraft.client.renderer.rendertype.RenderSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/**
 * Gives the textures something is drawn with.
 */
@Mixin(RenderSetup.class)
public interface RenderSetupAccessor {

    /**
     * Returns the textures by their name in the shader. Their class is private to the game; each is a
     * {@link TextureBindingAccessor}.
     *
     * @return the textures
     */
    @Accessor("textures")
    Map<String, ?> qtutils$getTextures();
}
