package com.qtutils.client.features.chat.history;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Checks the chat log without the game: java -cp harness/out
 * com.qtutils.client.features.chat.history.ChatLogTest. Prints one line per failed check and
 * exits with 1 if any failed.
 */
public final class ChatLogTest {

    private static int failures;
    private static int checks;

    private ChatLogTest() {
    }

    public static void main(String[] args) throws IOException {
        codec();
        serverKeys();
        sentFilter();
        storeRoundTrip();
        storeRollover();
        carryOver();
        System.out.println(checks + " checks, " + failures + " failed");
        if (failures > 0) System.exit(1);
    }

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL: " + what);
        }
    }

    private static void codec() {
        String nasty = "quote \" slash \\ tab \t newline \n cr \r bell \u0007 unicode \u00e9\u4e2d\ud83d\ude00 brace } comma ,";
        String json = "{\"text\":\"a \\\"b\\\"\",\"extra\":[{\"text\":\"c\"}]}";
        ChatLogRecord record = new ChatLogRecord(1796700000123L, ChatLogRecord.Kind.VISIBLE, nasty, json);
        String line = ChatLogCodec.encode(record);
        check(!line.contains("\n") && !line.contains("\r"), "an encoded line has no line break");
        check(record.equals(ChatLogCodec.decode(line)), "round trip with awkward characters");
        ChatLogRecord plain = new ChatLogRecord(5L, ChatLogRecord.Kind.SENT, "gg", "");
        check(plain.equals(ChatLogCodec.decode(ChatLogCodec.encode(plain))), "round trip without styled json");
        check(ChatLogCodec.decode("") == null, "empty line is rejected");
        check(ChatLogCodec.decode("not json") == null, "garbage is rejected");
        check(ChatLogCodec.decode(line.substring(0, line.length() / 2)) == null, "a cut line is rejected");
        check(ChatLogCodec.decode("{\"t\":1,\"k\":\"z\",\"x\":\"a\"}") == null, "unknown kind is rejected");
        check(ChatLogCodec.decode("{\"t\":1,\"k\":\"v\",\"x\":\"a\",\"future\":\"1\"}") != null, "unknown key is skipped");
    }

    private static void serverKeys() {
        check(ServerKey.of("mc.hypixel.net").equals("hypixel.net"), "hypixel subdomain");
        check(ServerKey.of("Hypixel.NET:25565").equals("hypixel.net"), "hypixel case and port");
        check(ServerKey.of("play.example.com.").equals("play.example.com"), "trailing dot");
        check(ServerKey.of("play.example.com:25570").equals("play.example.com_25570"), "other port kept apart");
        check(ServerKey.of("..").equals("unknown"), "dots only");
        check(ServerKey.of("a/b\\c").equals("a_b_c"), "path characters replaced");
        check(ServerKey.of(null).equals("unknown"), "null");
        check(ServerKey.of("   ").equals("unknown"), "blank");
    }

    private static void carryOver() {
        CarryOver carry = new CarryOver(60_000L);
        check(!carry.consume(1_000L), "a connection with no request before it is a fresh join");
        carry.note(10_000L);
        check(carry.consume(15_000L), "a connection soon after the request is carried over");
        check(!carry.consume(16_000L), "the request is used up by the first connection");
        carry.note(10_000L);
        check(!carry.consume(10_000L + 60_001L), "a connection long after the request is a fresh join");
        carry.note(10_000L);
        check(carry.consume(10_000L + 60_000L), "the edge of the window still counts");
        carry.note(50_000L);
        check(!carry.consume(40_000L), "a clock that went back is not trusted");
        carry.note(5_000L);
        carry.note(100_000L);
        check(carry.consume(101_000L), "the latest request counts");
    }

    private static void sentFilter() {
        check(SentFilter.shouldSave("hello there"), "plain message is kept");
        check(SentFilter.shouldSave("/ah"), "ordinary command is kept");
        check(SentFilter.shouldSave("/oc here is another command"), "command with text is kept");
        check(!SentFilter.shouldSave("/login hunter2"), "login is never kept");
        check(!SentFilter.shouldSave("/LOGIN hunter2"), "login in capitals is never kept");
        check(!SentFilter.shouldSave("/minecraft:login hunter2"), "namespaced login is never kept");
        check(!SentFilter.shouldSave("/register a a"), "register is never kept");
        check(!SentFilter.shouldSave("/changepassword a b"), "password change is never kept");
        check(!SentFilter.shouldSave("/2fa 123456"), "two-factor code is never kept");
        check(!SentFilter.shouldSave("   "), "blank is not kept");
        check(!SentFilter.shouldSave(null), "null is not kept");
        check(SentFilter.shouldSave("login to the server please"), "a message that starts with a word is kept");
    }

    private static Path temp() throws IOException {
        return Files.createTempDirectory("qtchat-test");
    }

    private static void storeRoundTrip() throws IOException {
        Path dir = temp().resolve("server");
        AtomicLong now = new AtomicLong(1796700000000L);
        ChatLogStore store = new ChatLogStore(dir, now::get, ZoneId.of("UTC"));
        check(store.readTail(10, EnumSet.allOf(ChatLogRecord.Kind.class)).isEmpty(), "missing folder reads as empty");
        for (int i = 0; i < 50; i++) {
            ChatLogRecord.Kind kind = i % 5 == 0 ? ChatLogRecord.Kind.HIDDEN
                    : i % 7 == 0 ? ChatLogRecord.Kind.SENT : ChatLogRecord.Kind.VISIBLE;
            store.append(new ChatLogRecord(now.addAndGet(1000), kind, "line " + i, ""));
        }
        Set<ChatLogRecord.Kind> shown = EnumSet.of(ChatLogRecord.Kind.VISIBLE);
        List<ChatLogRecord> tail = store.readTail(10, shown);
        check(tail.size() == 10, "tail size");
        check(tail.get(9).text().equals("line 48"), "tail ends with the newest");
        check(tail.get(0).time() < tail.get(9).time(), "tail is oldest first");
        check(tail.stream().allMatch(r -> r.kind() == ChatLogRecord.Kind.VISIBLE), "tail keeps only wanted kinds");
        check(store.readTail(1000, EnumSet.allOf(ChatLogRecord.Kind.class)).size() == 50, "all records come back");
        //A line damaged by a crash only loses itself
        store.close();
        Path file = Files.list(dir).findFirst().orElseThrow();
        Files.writeString(file, "{\"t\":1,\"k\":\"v\",\"x\":\"cut", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        check(store.readTail(1000, EnumSet.allOf(ChatLogRecord.Kind.class)).size() == 50, "damaged last line is skipped");
        check(store.clear(), "clear succeeds");
        check(!Files.exists(dir), "clear removes the folder");
    }

    private static void storeRollover() throws IOException {
        Path dir = temp().resolve("server");
        AtomicLong now = new AtomicLong(1796700000000L);
        ChatLogStore store = new ChatLogStore(dir, now::get, ZoneId.of("UTC"));
        long day = 86_400_000L;
        for (int d = 0; d < 3; d++) {
            for (int i = 0; i < 4; i++) {
                store.append(new ChatLogRecord(now.get() + i, ChatLogRecord.Kind.VISIBLE, "d" + d + " m" + i, "{\"text\":\"x\"}"));
            }
            now.addAndGet(day);
        }
        //Appending after a day change opens a new file; the first two days are finished
        store.append(new ChatLogRecord(now.get(), ChatLogRecord.Kind.VISIBLE, "d3 m0", ""));
        check(store.compressFinishedDays() == 3, "three finished days compressed");
        check(store.compressFinishedDays() == 0, "nothing left to compress");
        long packed;
        try (var files = Files.list(dir)) {
            packed = files.filter(p -> p.getFileName().toString().endsWith(".jsonl.gz")).count();
        }
        check(packed == 3, "three packed files");
        List<ChatLogRecord> all = store.readTail(100, EnumSet.allOf(ChatLogRecord.Kind.class));
        check(all.size() == 13, "records across packed and plain files");
        check(all.get(0).text().equals("d0 m0") && all.get(12).text().equals("d3 m0"), "order across files");
        check(store.readTail(5, EnumSet.allOf(ChatLogRecord.Kind.class)).get(0).text().equals("d2 m0"), "tail reaches into a packed file");
        //The file being written is never compressed, even after midnight passed with no new record
        now.addAndGet(day);
        check(store.compressFinishedDays() == 0, "the open file is left alone");
        //A day with both files (crash between packing and deleting) is read once
        Path plain = dir.resolve("2026-12-10.jsonl");
        Path any = Files.list(dir).filter(p -> p.getFileName().toString().endsWith(".gz")).findFirst().orElseThrow();
        String stem = any.getFileName().toString().replace(".jsonl.gz", "");
        Files.writeString(dir.resolve(stem + ".jsonl"), ChatLogCodec.encode(
                new ChatLogRecord(1, ChatLogRecord.Kind.VISIBLE, "dup", "")) + "\n");
        check(store.readTail(100, EnumSet.allOf(ChatLogRecord.Kind.class)).size() == 13, "a day with two files is not read twice");
        check(!Files.exists(plain), "test setup");
    }
}
