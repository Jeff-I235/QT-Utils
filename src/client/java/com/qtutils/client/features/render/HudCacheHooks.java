package com.qtutils.client.features.render;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.logging.LogUtils;
import com.qtutils.client.mixin.GuiRendererAccessor;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.WindowRenderState;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix3x2f;
import org.slf4j.Logger;

/**
 * What the mixins call for the HUD FPS Limit feature. The HUD is gathered and drawn into a picture
 * only a few times a second, and the kept picture is drawn over the world on every other frame.
 * While the feature is off, or if anything goes wrong, every method leaves the game's own path
 * untouched.
 */
public final class HudCacheHooks {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int WHITE = 0xFFFFFFFF;

    private static GuiRenderState hudState;
    private static TextureTarget target;
    //The picture holds a drawn HUD of the current size
    private static boolean pictureValid;
    //A fresh HUD was gathered into hudState and still has to be drawn into the picture
    private static boolean refreshPending;
    //The HUD is being drawn into the picture right now
    private static boolean inHudPass;
    //The HUD is being gathered into our own state right now
    private static boolean nestedExtract;
    private static boolean failed;
    private static long lastRefresh;
    private static long lastFrame;

    private HudCacheHooks() {}

    /**
     * Gathers the HUD, or stands in for it. When the limiter is on and it is not time to redraw, the
     * HUD is not gathered at all and the kept picture is added to the screen instead.
     *
     * @param hud     the HUD
     * @param tracker the delta tracker
     * @return {@code true} if the game's own gathering must be skipped
     */
    public static boolean tryCachedExtract(Hud hud, DeltaTracker tracker) {
        if (nestedExtract || failed) return false;
        HudFpsLimiterFeature feature = HudFpsLimiterFeature.get();
        Minecraft client = Minecraft.getInstance();
        if (feature == null || !feature.isEnabled() || client.gui.screen() != null || client.gui.overlay() != null) {
            stopCaching();
            return false;
        }
        try {
            WindowRenderState window = client.gameRenderer.gameRenderState().windowRenderState;
            if (window.width <= 0 || window.height <= 0) {
                stopCaching();
                return false;
            }
            long now = System.nanoTime();
            HudCacheMath.Decision decision = HudCacheMath.decide(pictureValid, refreshPending, now, lastRefresh,
                    lastFrame, HudCacheMath.intervalNanos(feature.hudFps()));
            lastFrame = now;
            if (decision == HudCacheMath.Decision.BYPASS) {
                stopCaching();
                lastFrame = now;
                return false;
            }
            ensureTarget(window);
            if (decision == HudCacheMath.Decision.REFRESH) {
                gatherHud(client, hud, tracker);
                lastRefresh = now;
                refreshPending = true;
            }
            addPicture(client);
            return true;
        } catch (RuntimeException e) {
            fail(e);
            return false;
        }
    }

    /**
     * Draws a freshly gathered HUD into the kept picture. Called before the game draws the GUI.
     *
     * @param renderer the game's GUI renderer
     */
    public static void renderHudPass(GuiRenderer renderer) {
        if (inHudPass || !refreshPending || failed) return;
        GuiRendererAccessor accessor = (GuiRendererAccessor) renderer;
        GuiRenderState mainState = accessor.qtutils$getRenderState();
        try {
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
                    target.getColorTexture(), GuiRenderer.CLEAR_COLOR, target.getDepthTexture(), 0.0);
            inHudPass = true;
            accessor.qtutils$setRenderState(hudState);
            try {
                renderer.render();
            } finally {
                accessor.qtutils$setRenderState(mainState);
                inHudPass = false;
            }
            pictureValid = true;
        } catch (RuntimeException e) {
            fail(e);
        } finally {
            refreshPending = false;
        }
    }

    /**
     * Picks the render target the GUI draws into: the kept picture during the HUD pass, otherwise
     * the game's own.
     *
     * @param original the game's main render target
     * @return the target to use
     */
    public static RenderTarget targetFor(RenderTarget original) {
        return inHudPass && target != null ? target : original;
    }

    /**
     * Frees the kept picture. Called when the feature is turned off.
     */
    public static void release() {
        stopCaching();
        if (target != null) {
            target.destroyBuffers();
            target = null;
        }
        hudState = null;
        failed = false;
    }

    private static void stopCaching() {
        pictureValid = false;
        refreshPending = false;
        lastFrame = 0L;
        if (hudState != null) hudState.reset();
    }

    private static void ensureTarget(WindowRenderState window) {
        if (target == null) {
            target = new TextureTarget("QTUtils HUD cache", window.width, window.height, true, GpuFormat.RGBA8_UNORM);
            pictureValid = false;
        } else if (target.width != window.width || target.height != window.height) {
            target.resize(window.width, window.height);
            pictureValid = false;
        }
    }

    private static void gatherHud(Minecraft client, Hud hud, DeltaTracker tracker) {
        if (hudState == null) hudState = new GuiRenderState();
        hudState.reset();
        Window window = client.getWindow();
        int mouseX = (int) client.mouseHandler.getScaledXPos(window);
        int mouseY = (int) client.mouseHandler.getScaledYPos(window);
        GuiGraphicsExtractor graphics = new GuiGraphicsExtractor(client, hudState, mouseX, mouseY);
        nestedExtract = true;
        try {
            hud.extractRenderState(graphics, tracker);
        } finally {
            nestedExtract = false;
        }
    }

    private static void addPicture(Minecraft client) {
        Window window = client.getWindow();
        int guiWidth = window.getGuiScaledWidth();
        int guiHeight = window.getGuiScaledHeight();
        int scale = window.getGuiScale();
        float u1 = HudCacheMath.textureSpan(guiWidth, scale, target.width);
        float v1 = 1f - HudCacheMath.textureSpan(guiHeight, scale, target.height);
        TextureSetup setup = TextureSetup.singleTexture(target.getColorTextureView(),
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
        BlitRenderState picture = new BlitRenderState(RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, setup,
                new Matrix3x2f(), 0, 0, guiWidth, guiHeight, 0f, u1, 1f, v1, WHITE, null);
        client.gameRenderer.gameRenderState().guiRenderState.addBlitToCurrentLayer(picture);
    }

    private static void fail(RuntimeException e) {
        failed = true;
        LOGGER.error("HUD FPS Limit hit an error and turned itself off until the game restarts", e);
        pictureValid = false;
        refreshPending = false;
        inHudPass = false;
        nestedExtract = false;
    }
}
