package com.qtutils.client.mixin;

import com.qtutils.client.QTUtilsClient;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {

    /**
     * Forwards incoming clientbound sound packets to active features after main-thread handoff.
     *
     * @param packet the incoming sound event packet
     * @param ci     the SpongePowered Mixin callback info
     */
    @Inject(method = "handleSoundEvent", at = @At("TAIL"))
    private void qtutils$onHandleSoundEvent(ClientboundSoundPacket packet, CallbackInfo ci) {
        Holder<SoundEvent> soundHolder = packet.getSound();
        SoundEvent soundEvent = soundHolder.value();
        Identifier soundId = soundEvent.location();

        double x = packet.getX();
        double y = packet.getY();
        double z = packet.getZ();
        float volume = packet.getVolume();
        float pitch = packet.getPitch();

        QTUtilsClient.FEATURES.dispatchSoundEvent(soundId, x, y, z, volume, pitch);
    }
}