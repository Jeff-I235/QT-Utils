package com.qtutils.client.record;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

//Checks for the recorder, the sorting of packets and the writing of unknown objects
public final class RecordTest {

    private static int checks;
    private static int failed;

    private record Inner(int number, String text) {}

    private record Outer(Inner inner, List<Integer> list, Optional<String> maybe, byte[] data, int[] few) {}

    private static final class Loop {
        Loop self = this;
    }

    public static void main(String[] args) throws IOException {
        dump();
        packets();
        recording();
        skins();
        System.out.println(checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void dump() {
        String text = ObjectDump.describe(new Outer(new Inner(3, "hi"), List.of(1, 2), Optional.of("yes"),
                new byte[500], new int[]{7, 8}), value -> null);
        check(text.equals("Outer{inner=Inner{number=3, text=hi}, list=[1, 2], maybe=yes, data=byte[500], few=[7, 8]}"),
                "fields are walked: " + text);
        check(ObjectDump.describe(new Loop(), value -> null).equals("Loop{self=(loop)}"), "a loop ends");
        check(ObjectDump.describe(new Inner(1, "a"), value -> value instanceof Integer ? "#" + value : null)
                .equals("Inner{number=#1, text=a}"), "a type can have its own wording");
        check(ObjectDump.describe("x".repeat(50_000), value -> null).length() < 2_100, "long text is cut");
        List<Integer> many = new ArrayList<>();
        for (int i = 0; i < 500; i++) many.add(i);
        check(ObjectDump.describe(many, value -> null).endsWith("99, +400]"), "long lists are cut");
        check(ObjectDump.describe(null, value -> null).equals("null"), "nothing is null");
    }

    private static void skins() {
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/3cde84aa3f5a6c1b8bc0c6b5f0b3e1d2\"}}}";
        check(SkinText.of(encoded(json)).equals("3cde84aa3f5a"), "a skin is named by its texture");
        check(SkinText.of(encoded("{\"textures\":{}}")).equals("none") && SkinText.of("").equals("none"), "no texture");
        check(SkinText.of("%%%").equals("unreadable"), "a broken skin");
    }

    private static String encoded(String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private static void packets() {
        source("ClientboundAddEntityPacket", RecordSource.ENTITY_SPAWNS);
        source("ClientboundRemoveEntitiesPacket", RecordSource.ENTITY_SPAWNS);
        source("ClientboundMoveEntityPacket$PosRot", RecordSource.ENTITY_MOVES);
        source("ClientboundSetEntityMotionPacket", RecordSource.ENTITY_MOVES);
        source("ClientboundSetEntityDataPacket", RecordSource.ENTITY_DATA);
        source("ClientboundLevelParticlesPacket", RecordSource.PARTICLES);
        source("ClientboundSoundEntityPacket", RecordSource.SOUNDS);
        source("ClientboundSystemChatPacket", RecordSource.CHAT);
        source("ClientboundBossEventPacket", RecordSource.CHAT);
        source("ClientboundTabListPacket", RecordSource.TAB);
        source("ClientboundSetPlayerTeamPacket", RecordSource.SCOREBOARD);
        source("ClientboundSetScorePacket", RecordSource.SCOREBOARD);
        source("ClientboundContainerSetSlotPacket", RecordSource.CONTAINERS);
        source("ClientboundSectionBlocksUpdatePacket", RecordSource.BLOCKS);
        source("ClientboundLevelChunkWithLightPacket", RecordSource.CHUNKS);
        source("ClientboundSetHealthPacket", RecordSource.PLAYER);
        source("ClientboundCustomPayloadPacket", RecordSource.SERVER_DATA);
        source("ClientboundSetTimePacket", RecordSource.TIME);
        source("ClientboundSomethingNewPacket", RecordSource.OTHER);
    }

    private static void source(String name, RecordSource wanted) {
        check(RecordSource.forPacket(name) == wanted, name + " goes to " + RecordSource.forPacket(name));
    }

    private static void recording() throws IOException {
        Recorder recorder = new Recorder();
        List<String> told = new ArrayList<>();
        recorder.addListener(new Recorder.Listener() {
            @Override
            public void sourceStarted(RecordSource source, long now) {
                told.add("on " + source);
                recorder.log(now, "OPENING", "");
            }

            @Override
            public void sourceStopped(RecordSource source, long now) {
                told.add("off " + source);
                recorder.log(now, "CLOSING", "");
            }
        });
        Path file = Files.createTempFile("record", ".txt");
        recorder.setSelected(RecordSource.ZEALOT, true);
        check(!recorder.isOn(RecordSource.ZEALOT) && told.isEmpty(), "choosing does not start anything");
        check(recorder.start(file), "starts");
        check(recorder.isOn(RecordSource.ZEALOT) && !recorder.isOn(RecordSource.SOUNDS), "only chosen sources");
        recorder.setSelected(RecordSource.SOUNDS, true);
        check(recorder.isOn(RecordSource.SOUNDS), "a source can be added while recording");
        recorder.log(Recorder.now(), "NOTE", "two\nlines\tand a tab");
        recorder.setSelected(RecordSource.ZEALOT, false);
        check(!recorder.isOn(RecordSource.ZEALOT), "and taken out");
        recorder.stop();
        recorder.log(Recorder.now(), "LATE", "");
        check(!recorder.isRecording() && !recorder.isOn(RecordSource.SOUNDS), "stops");
        check(told.equals(List.of("on ZEALOT", "on SOUNDS", "off ZEALOT", "off SOUNDS")), "listeners: " + told);
        List<String> lines = Files.readAllLines(file);
        check(lines.stream().allMatch(line -> line.split("\t").length >= 2), "every line has a time and a tag");
        check(lines.stream().anyMatch(line -> line.endsWith("NOTE\ttwo lines and a tab")), "one event, one line");
        check(lines.stream().filter(line -> line.contains("CLOSING")).count() == 2, "closing lines are written");
        check(lines.stream().noneMatch(line -> line.contains("LATE")), "nothing after the end");
        Files.delete(file);
    }

    private static void check(boolean passed, String what) {
        checks++;
        if (!passed) {
            failed++;
            System.out.println("FAILED: " + what);
        }
    }
}
