package com.qtutils.client.mixin;

import com.qtutils.client.QTUtilsClient;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//Leaves out the sounds a feature mutes. Everything is played through here, from the server or the game itself
@Mixin(SoundEngine.class)
public class SoundEngineMixin {

    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void qtutils$mute(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        if (QTUtilsClient.FEATURES.blocksSound(sound.getIdentifier())) cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
    }
}
