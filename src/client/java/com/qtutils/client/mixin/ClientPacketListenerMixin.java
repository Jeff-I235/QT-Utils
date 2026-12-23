package com.qtutils.client.mixin;

import com.qtutils.client.QTUtilsClient;
import com.qtutils.client.features.chat.ChatHistoryHooks;
import com.qtutils.client.features.util.ServerClock;
import com.qtutils.client.features.util.TpsMeter;
import com.qtutils.client.features.warp.WarpCooldownFeature;
import com.qtutils.client.features.warp.WarpHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStartConfigurationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {

    /**
     * Keeps the game from playing a sound a feature mutes. The packet is first handled on the
     * network thread and then again on the game thread, so only the second run decides. The
     * features still hear the muted sound.
     *
     * @param packet the incoming sound event packet
     * @param ci     the SpongePowered Mixin callback info
     */
    @Inject(method = "handleSoundEvent", at = @At("HEAD"), cancellable = true)
    private void qtutils$muteSound(ClientboundSoundPacket packet, CallbackInfo ci) {
        if (!Minecraft.getInstance().isSameThread()) return;
        Identifier soundId = packet.getSound().value().location();
        if (!QTUtilsClient.FEATURES.blocksSound(soundId)) return;
        QTUtilsClient.FEATURES.dispatchSoundEvent(soundId, packet.getX(), packet.getY(), packet.getZ(),
                packet.getVolume(), packet.getPitch());
        ci.cancel();
    }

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

    /**
     * Tells the shared server clock about each time update from the server, which is how
     * countdowns follow the server's ticks.
     *
     * @param packet the incoming time packet
     * @param ci     the SpongePowered Mixin callback info
     */
    @Inject(method = "handleSetTime", at = @At("TAIL"))
    private void qtutils$onHandleSetTime(ClientboundSetTimePacket packet, CallbackInfo ci) {
        ServerClock.shared().onSync(packet.gameTime());
        TpsMeter.shared().onSync(packet.gameTime(), System.nanoTime());
    }

    /**
     * Tells the chat history that the server is moving the player to another server. The game keeps
     * the chat window through it, so the saved history must not be put back again.
     *
     * @param packet the packet that starts the new setup phase
     * @param ci     the SpongePowered Mixin callback info
     */
    @Inject(method = "handleConfigurationStart", at = @At("HEAD"))
    private void qtutils$onConfigurationStart(ClientboundStartConfigurationPacket packet, CallbackInfo ci) {
        ChatHistoryHooks.reconfigurationStarted();
    }

    /**
     * Tells the warp cooldown that a lobby was joined.
     *
     * @param packet the login packet
     * @param ci     the SpongePowered Mixin callback info
     */
    @Inject(method = "handleLogin", at = @At("TAIL"))
    private void qtutils$onLogin(ClientboundLoginPacket packet, CallbackInfo ci) {
        WarpCooldownFeature.noteJoin();
    }

    /**
     * Drops a warp command the game is about to send when it would be refused or needs confirming, and tells the
     * features about every other command. Typed commands and chat macros both come through here.
     *
     * @param command the command without its slash
     * @param ci      the SpongePowered Mixin callback info
     */
    @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
    private void qtutils$onSendCommand(String command, CallbackInfo ci) {
        if (WarpHooks.intercept(command)) {
            ci.cancel();
        } else {
            QTUtilsClient.FEATURES.dispatchCommandSent(command);
        }
    }

    /**
     * Does the same for commands that come with a screen to return to.
     *
     * @param command the command without its slash
     * @param screen  the screen the command came from
     * @param ci      the SpongePowered Mixin callback info
     */
    @Inject(method = "sendUnattendedCommand", at = @At("HEAD"), cancellable = true)
    private void qtutils$onSendUnattendedCommand(String command, Screen screen, CallbackInfo ci) {
        if (WarpHooks.intercept(command)) {
            ci.cancel();
        } else {
            QTUtilsClient.FEATURES.dispatchCommandSent(command);
        }
    }

    /**
     * Does the same for a slash command that a mod sends as a chat message.
     *
     * @param message the chat message
     * @param ci      the SpongePowered Mixin callback info
     */
    @Inject(method = "sendChat", at = @At("HEAD"), cancellable = true)
    private void qtutils$onSendChat(String message, CallbackInfo ci) {
        if (message == null || !message.startsWith("/")) return;
        if (WarpHooks.intercept(message)) {
            ci.cancel();
        } else {
            QTUtilsClient.FEATURES.dispatchCommandSent(message.substring(1));
        }
    }
}
