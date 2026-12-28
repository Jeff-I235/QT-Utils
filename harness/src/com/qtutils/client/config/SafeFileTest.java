package com.qtutils.client.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;

/**
 * Checks that saved files survive a crash and a damaged one is kept: a half-written file, empty and zeroed files, damaged
 * starts in a row, a file that cannot be read, and saved values going out and back.
 */
public final class SafeFileTest {

    private static int checks;
    private static int failed;

    public static void main(String[] args) throws IOException {
        Path folder = Files.createTempDirectory(Path.of(args[0]), "config");
        writing(folder);
        damaged(folder);
        unreadable(folder);
        properties(folder);
        speed(folder);
        System.out.println(checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void writing(Path folder) throws IOException {
        Path file = folder.resolve("deeper").resolve("a.json");
        check(read(file) == null && SafeFile.takeNotices().isEmpty(), "no file is no news");
        SafeFile.write(file, "one \u262C");
        check("one \u262C".equals(read(file)), "written and read, folder and all");
        SafeFile.write(file, "2");
        check("2".equals(read(file)), "written over");
        check(names(file.getParent()).equals(List.of("a.json")), "nothing left beside it");
        //A crash halfway leaves the half in the .tmp file
        Files.writeString(file.resolveSibling("a.json.tmp"), "{\"ha");
        check("2".equals(read(file)), "a half-written file does not touch the old one");
        SafeFile.write(file, "3");
        check("3".equals(read(file)) && names(file.getParent()).equals(List.of("a.json")), "and does not stop the next save");
    }

    private static void damaged(Path folder) throws IOException {
        Path own = Files.createDirectory(folder.resolve("damaged"));
        Path file = own.resolve("b.json");
        String[] bad = {"", "\0\0\0\0", "bad", "bad"};
        for (String text : bad) {
            Files.writeString(file, text);
            SafeFile.read(file, found -> {
                throw new IllegalStateException(found);
            });
            List<String> notices = SafeFile.takeNotices();
            check(!Files.exists(file) && notices.size() == 1 && notices.getFirst().startsWith("b.json was damaged"),
                    "set aside and said once: " + text.length());
        }
        Files.write(file, new byte[]{(byte) 0xC3, (byte) 0x28});
        check(read(file) == null && !Files.exists(file), "bytes that are no text");
        SafeFile.takeNotices();
        check(names(own).size() == 5 && names(own).stream().allMatch(name -> name.startsWith("b.json.damaged-")),
                "every damaged file is kept, also in the same second");
        SafeFile.write(file, "new");
        check("new".equals(read(file)), "and a new one can be saved");
    }

    //A folder in the file's place cannot be read as a file
    private static void unreadable(Path folder) throws IOException {
        Path file = Files.createDirectory(folder.resolve("c.json"));
        check(read(file) == null, "nothing read");
        check(SafeFile.takeNotices().getFirst().contains("could not be read"), "the player is told");
        boolean refused = false;
        try {
            SafeFile.write(file, "over it");
        } catch (IOException exception) {
            refused = true;
        }
        check(refused && Files.isDirectory(file), "and it is not written over");
    }

    private static void properties(Path folder) throws IOException {
        Path file = folder.resolve("d.properties");
        PropertiesFile saved = new PropertiesFile(file, "A title");
        Properties out = new Properties();
        out.setProperty("kills", "12");
        check(saved.save(out), "saved");
        check(Files.readString(file).startsWith("#A title"), "with its title");
        Properties in = new Properties();
        saved.load(in::putAll);
        check("12".equals(in.getProperty("kills")), "and loaded");
        Files.writeString(file, "kills=\\u12");
        saved.load(in::putAll);
        check(!Files.exists(file) && SafeFile.takeNotices().size() == 1, "a broken value sets the file aside");
    }

    private static void speed(Path folder) throws IOException {
        Path file = folder.resolve("e.json");
        String text = "x".repeat(40_000);
        long worst = 0;
        long start = System.nanoTime();
        for (int i = 0; i < 50; i++) {
            long before = System.nanoTime();
            SafeFile.write(file, text);
            worst = Math.max(worst, System.nanoTime() - before);
        }
        System.out.printf("a save of 40 KB: %.1f ms on average, %.1f ms at worst%n", (System.nanoTime() - start) / 50 / 1e6, worst / 1e6);
    }

    private static String read(Path file) {
        String[] found = new String[1];
        SafeFile.read(file, text -> found[0] = text);
        return found[0];
    }

    private static List<String> names(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(path -> path.getFileName().toString()).sorted().toList();
        }
    }

    private static void check(boolean condition, String what) {
        checks++;
        if (condition) return;
        failed++;
        System.out.println("FAILED: " + what);
    }
}
