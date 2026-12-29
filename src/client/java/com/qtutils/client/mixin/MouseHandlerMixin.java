package com.qtutils.client.mixin;

import com.qtutils.client.features.lists.KeybindHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//Tells the keybinds about every mouse button. It only looks, so the button still does what the game uses it for
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

    @Inject(method = "onButton", at = @At("HEAD"))
    private void qtutils$onButton(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (window == Minecraft.getInstance().getWindow().handle()) KeybindHooks.onButton(button, action);
    }
}
