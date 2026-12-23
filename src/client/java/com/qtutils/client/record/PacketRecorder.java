package com.qtutils.client.record;

import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;

/**
 * Writes the packets the game sends and receives. Each is walked field by field, so nothing needs
 * adding for a new kind. Sign in, encryption and cookie packets are never written. Runs on the
 * network thread and only reads.
 */
public final class PacketRecorder {

    private PacketRecorder() {}

    //A packet from the server
    public static void received(Packet<?> packet) {
        Recorder recorder = Recorder.shared();
        if (!recorder.isRecording()) return;
        if (packet instanceof BundlePacket<?> bundle) {
            for (Packet<?> inner : bundle.subPackets()) received(inner);
            return;
        }
        String name = name(packet);
        RecordSource source = RecordSource.forPacket(name);
        if (recorder.isOn(source)) write(recorder, "PKT", packet, name);
    }

    //A packet the game is sending
    public static void sent(Packet<?> packet) {
        Recorder recorder = Recorder.shared();
        if (recorder.isOn(RecordSource.SENT)) write(recorder, "SENT", packet, name(packet));
    }

    private static void write(Recorder recorder, String tag, Packet<?> packet, String name) {
        if (isPrivate(packet)) return;
        String details;
        try {
            //A chunk is too big to write out, and where it is says enough
            details = packet instanceof ClientboundLevelChunkWithLightPacket chunk
                    ? "x=" + chunk.getX() + " z=" + chunk.getZ()
                    : GameText.of(packet);
        } catch (RuntimeException | LinkageError exception) {
            details = "could not be read: " + exception;
        }
        recorder.log(Recorder.now(), tag, name + " " + details);
    }

    //Packets that carry sign in details, keys or cookies
    private static boolean isPrivate(Packet<?> packet) {
        String full = packet.getClass().getName();
        return full.contains(".protocol.login.") || full.contains(".protocol.handshake.")
                || full.contains("Cookie") || full.contains("ChatSession");
    }

    //The class name without its package, keeping the outer class of a nested one
    private static String name(Packet<?> packet) {
        String full = packet.getClass().getName();
        return full.substring(full.lastIndexOf('.') + 1);
    }
}
