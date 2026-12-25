package com.qtutils.client.mixin;

import com.qtutils.client.features.cooldown.CooldownHooks;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets Item Cooldowns draw over the items in the hotbar.
 */
@Mixin(Hud.class)
public class HudSlotMixin {

    /**
     * Draws the cooldown on top of the item.
     *
     * @param graphics the graphics
     * @param x        the item's left edge
     * @param y        the item's top edge
     * @param tracker  the delta tracker
     * @param player   the player
     * @param stack    the item
     * @param seed     the item's random seed
     * @param ci       the callback info
     */
    @Inject(method = "extractSlot", at = @At("TAIL"))
    private void qtutils$cooldown(GuiGraphicsExtractor graphics, int x, int y, DeltaTracker tracker, Player player,
                                  ItemStack stack, int seed, CallbackInfo ci) {
        CooldownHooks.drawSlot(graphics, x, y, stack);
    }
}
