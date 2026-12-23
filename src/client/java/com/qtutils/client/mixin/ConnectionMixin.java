package com.qtutils.client.mixin;

import com.qtutils.client.record.PacketRecorder;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shows the recorder every packet of the client's own connection.
 */
@Mixin(Connection.class)
public class ConnectionMixin {

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V",
            at = @At("HEAD"))
    private void qtutils$received(ChannelHandlerContext context, Packet<?> packet, CallbackInfo ci) {
        //The built in server of a single player world has connections too, which are left alone
        if (((Connection) (Object) this).getReceiving() == PacketFlow.CLIENTBOUND) PacketRecorder.received(packet);
    }

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;Z)V",
            at = @At("HEAD"))
    private void qtutils$sent(Packet<?> packet, ChannelFutureListener listener, boolean flush, CallbackInfo ci) {
        if (((Connection) (Object) this).getReceiving() == PacketFlow.CLIENTBOUND) PacketRecorder.sent(packet);
    }
}
