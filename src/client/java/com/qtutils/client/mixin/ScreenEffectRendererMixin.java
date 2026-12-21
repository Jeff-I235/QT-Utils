package com.qtutils.client.mixin;

import com.qtutils.client.hud.RareDropAlert;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Slows the totem of undying animation the rare drop notice plays by a quarter, so it lasts 50
 * ticks and not 40. Every fifth tick the game's countdown is held, and the frame's progress is
 * remapped so the motion stays smooth through the held ticks. A real totem pop is not touched.
 */
@Mixin(ScreenEffectRenderer.class)
public class ScreenEffectRendererMixin {

    //Every this many ticks, one is held
    @Unique
    private static final int HOLD_EVERY = 5;

    @Shadow
    private int itemActivationTicks;

    @Unique
    private boolean qtutils$slow;
    @Unique
    private int qtutils$age;

    /**
     * Starts the slowdown if the animation is the rare drop notice's.
     *
     * @param item   the item shown
     * @param random the game's random source
     * @param ci     the callback info
     */
    @Inject(method = "displayItemActivation", at = @At("RETURN"))
    private void qtutils$start(ItemStack item, RandomSource random, CallbackInfo ci) {
        qtutils$slow = RareDropAlert.isSlowingTotem();
        qtutils$age = 0;
    }

    /**
     * Holds the countdown on every fifth tick of a slowed animation.
     *
     * @param ci the callback info
     */
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void qtutils$hold(CallbackInfo ci) {
        if (!qtutils$slow || itemActivationTicks <= 0) return;
        qtutils$age++;
        if (qtutils$age % HOLD_EVERY == 0) ci.cancel();
    }

    /**
     * Rescales the part of a tick the frame is in, so held ticks do not make the motion stall or
     * jump back. With four of every five ticks counted, the animation moves at four fifths speed.
     *
     * @param partial how far into the current tick the frame is
     * @return the progress to draw with
     */
    @ModifyVariable(method = "renderItemActivationAnimation", at = @At("HEAD"), argsOnly = true)
    private float qtutils$progress(float partial) {
        if (!qtutils$slow) return partial;
        float step = (HOLD_EVERY - 1) / (float) HOLD_EVERY;
        return step * partial - (1f - step) * (qtutils$age % HOLD_EVERY);
    }
}
