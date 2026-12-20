package com.qtutils.client.mixin;

import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Lets the HUD FPS Limit feature point the GUI renderer at its own list of things to draw for a
 * moment, so the HUD can be drawn on its own.
 */
@Mixin(GuiRenderer.class)
public interface GuiRendererAccessor {

    /**
     * Returns the list the renderer draws from.
     *
     * @return the render state
     */
    @Accessor("renderState")
    GuiRenderState qtutils$getRenderState();

    /**
     * Replaces the list the renderer draws from.
     *
     * @param state the new render state
     */
    @Mutable
    @Accessor("renderState")
    void qtutils$setRenderState(GuiRenderState state);
}
