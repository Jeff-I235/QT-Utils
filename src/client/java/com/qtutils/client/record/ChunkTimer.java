package com.qtutils.client.record;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Times how a world fills in after joining it: when each chunk is there, and when it is ready to be
 * drawn. The gap between the two is this computer's share of the wait. Written in one go, a few
 * seconds after the join.
 */
public final class ChunkTimer implements Recorder.Listener {

    private static final long NOT_YET = -1;
    //How long after a join it watches, in milliseconds
    private static final long WATCH_MILLIS = 8_000;
    private static final int SECTION_SIZE = 16;

    //One chunk, with the parts of it that are not only air
    private static final class Timed {
        private final long arrived;
        private final List<BlockPos> waiting;
        private final int parts;
        private long first = NOT_YET;
        private long last = NOT_YET;

        private Timed(long arrived, List<BlockPos> waiting) {
            this.arrived = arrived;
            this.waiting = waiting;
            this.parts = waiting.size();
        }
    }

    private final Map<ChunkPos, Timed> chunks = new LinkedHashMap<>();
    private ClientLevel level;
    private long joined;
    private boolean watching;
    private int frames;
    private long lastFrame;
    private long longestFrame;

    //Listens for chunks and frames
    public void register() {
        Recorder.shared().addListener(this);
        ClientChunkEvents.CHUNK_LOAD.register(this::onChunk);
        LevelRenderEvents.END_MAIN.register(context -> onFrame());
    }

    @Override
    public void sourceStopped(RecordSource source, long now) {
        if (source == RecordSource.CHUNK_TIMES) finish();
    }

    private void onChunk(ClientLevel world, LevelChunk chunk) {
        if (!Recorder.shared().isOn(RecordSource.CHUNK_TIMES)) return;
        long now = Recorder.now();
        if (world != level) join(world, now);
        if (!watching) return;
        chunks.putIfAbsent(chunk.getPos(), new Timed(now, parts(chunk)));
    }

    //Notes which parts became ready since the last frame
    private void onFrame() {
        if (!Recorder.shared().isOn(RecordSource.CHUNK_TIMES)) {
            level = null;
            watching = false;
            chunks.clear();
            return;
        }
        Minecraft client = Minecraft.getInstance();
        long now = Recorder.now();
        if (client.level != null && client.level != level) join(client.level, now);
        if (!watching) return;
        frames++;
        longestFrame = Math.max(longestFrame, now - lastFrame);
        lastFrame = now;
        for (Timed chunk : chunks.values()) {
            if (!chunk.waiting.removeIf(client.levelRenderer::isSectionCompiledAndVisible)) continue;
            if (chunk.first == NOT_YET) chunk.first = now;
            chunk.last = now;
        }
        if (now - joined > WATCH_MILLIS) finish();
    }

    private void join(ClientLevel world, long now) {
        finish();
        level = world;
        joined = now;
        lastFrame = now;
        frames = 0;
        longestFrame = 0;
        watching = true;
    }

    //Writes what was seen since the join; the times count from it
    private void finish() {
        if (!watching) return;
        watching = false;
        Recorder recorder = Recorder.shared();
        long now = Recorder.now();
        Minecraft client = Minecraft.getInstance();
        String you = client.player == null ? "?" : client.player.chunkPosition().toString();
        recorder.log(joined, "CHUNKJOIN", "chunks=" + chunks.size() + " you=" + you + " frames=" + frames
                + " millis=" + (now - joined) + " longestframe=" + longestFrame);
        chunks.forEach((pos, chunk) -> recorder.log(now, "CHUNKTIME", "at=" + pos + " arrived=" + since(chunk.arrived)
                + " first=" + since(chunk.first) + " last=" + since(chunk.last)
                + " parts=" + (chunk.parts - chunk.waiting.size()) + "/" + chunk.parts));
        chunks.clear();
    }

    private long since(long time) {
        return time == NOT_YET ? NOT_YET : time - joined;
    }

    private static List<BlockPos> parts(LevelChunk chunk) {
        List<BlockPos> found = new ArrayList<>();
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            if (sections[i].hasOnlyAir()) continue;
            found.add(new BlockPos(chunk.getPos().getMinBlockX(), chunk.getSectionYFromSectionIndex(i) * SECTION_SIZE,
                    chunk.getPos().getMinBlockZ()));
        }
        return found;
    }
}
