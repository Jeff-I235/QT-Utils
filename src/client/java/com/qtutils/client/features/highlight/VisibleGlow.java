package com.qtutils.client.features.highlight;

import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.CompareOp;
import com.qtutils.client.mixin.RenderSetupAccessor;
import com.qtutils.client.mixin.RenderTypeAccessor;
import com.qtutils.client.mixin.TextureBindingAccessor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Draws a glow only where the glowing thing can be seen. The game draws every glow over everything,
 * into a picture of its own. This gives that picture the depth of the world, and draws a marked glow
 * so that whatever is behind a block is left out. Other glows are drawn as before.
 */
public final class VisibleGlow {

    private static final String TEXTURE = "Sampler0";
    //The outline lies exactly on the body that was drawn before it, so it is pulled a little closer. More depth is closer
    private static final DepthStencilState IN_SIGHT =
            new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false, 1.0f, 10.0f);
    private static final RenderPipeline ONE_SIDED = pipeline("pipeline/visible_outline_cull", true);
    private static final RenderPipeline TWO_SIDED = pipeline("pipeline/visible_outline_no_cull", false);

    //Our version of each of the game's outline types
    private static final Map<RenderType, RenderType> TYPES = new HashMap<>();
    //Whether a marked glow is waiting to be drawn, so the depth is only copied for one
    private static boolean waiting;

    private VisibleGlow() {
    }

    private static RenderPipeline pipeline(String name, boolean cull) {
        return RenderPipelines.register(RenderPipeline.builder(RenderPipelines.OUTLINE_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("qtutils", name))
                .withCull(cull)
                .withDepthStencilState(IN_SIGHT)
                .build());
    }

    /**
     * Chooses how to draw an outline: ours for a marked color, the game's for any other.
     *
     * @param outline the game's outline type, or {@code null} for something without an outline
     * @param color   the outline color
     * @return the type to use
     */
    public static RenderType typeFor(RenderType outline, int color) {
        if (outline == null || !HighlightStyle.isOnlyInSight(color)) return outline;
        waiting = true;
        return TYPES.computeIfAbsent(outline, VisibleGlow::inSight);
    }

    private static RenderType inSight(RenderType outline) {
        RenderSetup setup = ((RenderTypeAccessor) (Object) outline).qtutils$getState();
        Iterator<?> textures = ((RenderSetupAccessor) (Object) setup).qtutils$getTextures().values().iterator();
        if (!textures.hasNext()) return outline;
        Identifier texture = ((TextureBindingAccessor) textures.next()).qtutils$getLocation();
        return RenderType.create("qtutils_visible_outline",
                RenderSetup.builder(outline.pipeline().isCull() ? ONE_SIDED : TWO_SIDED)
                        .withTexture(TEXTURE, texture)
                        .setOutputTarget(OutputTarget.OUTLINE_TARGET)
                        .setOutline(RenderSetup.OutlineProperty.IS_OUTLINE)
                        .createRenderSetup());
    }

    /**
     * Gives the picture the glows are drawn into the depth of the world, once a frame that has a marked
     * glow. Called after the blocks and entities are drawn and before the glows are.
     */
    public static void copyWorldDepth() {
        if (!waiting) return;
        waiting = false;
        RenderTarget glows = OutputTarget.OUTLINE_TARGET.getRenderTarget();
        RenderTarget world = OutputTarget.MAIN_TARGET.getRenderTarget();
        if (glows == null || world == null || glows == world) return;
        glows.copyDepthFrom(world);
    }
}
