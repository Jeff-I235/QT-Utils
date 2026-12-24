package com.qtutils.client.mixin;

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

    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void qtutils$colorName(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        Component row = cir.getReturnValue();
        Component drawn = TabNameHooks.decorate(row);
        if (drawn != row) cir.setReturnValue(drawn);
    }
}
