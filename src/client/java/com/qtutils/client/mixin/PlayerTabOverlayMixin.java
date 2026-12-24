package com.qtutils.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.qtutils.client.features.players.TabNameHooks;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//Lets QTUtils Players color names in the tab list
@Mixin(PlayerTabOverlay.class)
public class PlayerTabOverlayMixin {

    /**
     * Colors the name for everything that asks for it, such as another mod's tab list.
     *
     * @param info the player
     * @param cir  the callback info, with the row
     */
    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void qtutils$colorName(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        Component row = cir.getReturnValue();
        Component drawn = TabNameHooks.decorateForMods(row);
        if (drawn != row) cir.setReturnValue(drawn);
    }

    /**
     * Gives the name its exact color in the game's own tab list.
     *
     * @param row the row
     * @return the row to draw
     */
    @ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;getNameForDisplay(Lnet/minecraft/client/multiplayer/PlayerInfo;)Lnet/minecraft/network/chat/Component;"))
    private Component qtutils$exactColor(Component row) {
        return TabNameHooks.decorate(row);
    }
}
