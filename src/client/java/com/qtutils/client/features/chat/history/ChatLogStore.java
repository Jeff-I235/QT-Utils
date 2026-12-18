package com.qtutils.client.features.chat.history;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The chat history of one server, kept in a folder of daily files. Today's file is plain text that
 * is appended to, so a crash loses almost nothing. A file from an earlier day is compressed with
 * gzip by {@link #compressFinishedDays()}. Nothing is ever deleted except by {@link #clear}. No
 * game code.
 *
 * <p>Methods are synchronized, so the game thread can append while a background thread compresses
 * or reads.
 */
public final class ChatLogStore {

    private static final String PLAIN = ".jsonl";
    private static final String PACKED = ".jsonl.gz";

    private final Path folder;
    private final LongSupplier clock;
    private final ZoneId zone;

    private BufferedWriter writer;
    private LocalDate writerDay;

    /**
     * Creates a store. The folder is made when the first record is written.
     *
     * @param folder the folder for this server
     * @param clock  the current time in epoch milliseconds
     * @param zone   the time zone that decides where a day ends
     */
    public ChatLogStore(Path folder, LongSupplier clock, ZoneId zone) {
        this.folder = folder;
        this.clock = clock;
        this.zone = zone;
    }

    /**
     * Adds a record to today's file.
     *
     * @param record the record
     * @return {@code true} if it was written, {@code false} if the disk refused
     */
    public synchronized boolean append(ChatLogRecord record) {
        try {
            LocalDate today = Instant.ofEpochMilli(clock.getAsLong()).atZone(zone).toLocalDate();
            if (writer == null || !today.equals(writerDay)) {
                closeWriter();
                Files.createDirectories(folder);
                writer = Files.newBufferedWriter(folder.resolve(today + PLAIN), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                writerDay = today;
            }
            writer.write(ChatLogCodec.encode(record));
            writer.newLine();
            return true;
        } catch (IOException e) {
            closeWriter();
            return false;
        }
    }

    /**
     * Pushes what was appended to the disk.
     */
    public synchronized void flush() {
        if (writer == null) return;
        try {
            writer.flush();
        } catch (IOException e) {
            closeWriter();
        }
    }

    /**
     * Flushes and closes today's file. Appending again opens it again.
     */
    public synchronized void close() {
        closeWriter();
    }

    /**
     * Compresses every plain file from before today. The file being written is never touched.
     * Meant for a background thread.
     *
     * @return how many files were compressed
     */
    public int compressFinishedDays() {
        LocalDate today;
        LocalDate open;
        synchronized (this) {
            today = Instant.ofEpochMilli(clock.getAsLong()).atZone(zone).toLocalDate();
            open = writer == null ? null : writerDay;
        }
        List<Path> plain = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*" + PLAIN)) {
            for (Path file : files) plain.add(file);
        } catch (IOException e) {
            return 0;
        }
        int done = 0;
        for (Path file : plain) {
            LocalDate day = dayOf(file.getFileName().toString(), PLAIN);
            if (day == null || !day.isBefore(today) || day.equals(open)) continue;
            if (pack(file)) done++;
        }
        return done;
    }

    /**
     * Reads the newest records of the wanted kinds, across files.
     *
     * @param max   the most records to return
     * @param kinds the kinds to keep
     * @return up to {@code max} records, oldest first
     */
    public List<ChatLogRecord> readTail(int max, Set<ChatLogRecord.Kind> kinds) {
        flush();
        List<Path> files = filesNewestFirst();
        Deque<ChatLogRecord> found = new ArrayDeque<>();
        for (Path file : files) {
            List<ChatLogRecord> chunk = readFile(file, kinds);
            for (int i = chunk.size() - 1; i >= 0 && found.size() < max; i--) {
                found.addFirst(chunk.get(i));
            }
            if (found.size() >= max) break;
        }
        return new ArrayList<>(found);
    }

    /**
     * Deletes everything saved for this server.
     *
     * @return {@code true} if the folder is gone
     */
    public synchronized boolean clear() {
        closeWriter();
        return deleteTree(folder);
    }

    /**
     * Deletes a folder and everything in it.
     *
     * @param root the folder
     * @return {@code true} if it no longer exists
     */
    public static boolean deleteTree(Path root) {
        if (!Files.exists(root)) return true;
        try (Stream<Path> walk = Files.walk(root)) {
            List<Path> all = walk.sorted(Comparator.reverseOrder()).toList();
            for (Path path : all) Files.deleteIfExists(path);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Lists the data files, newest day first. When a day has both a plain and a packed file, which
     * means a crash between compressing and deleting, only the packed one is used.
     *
     * @return the files
     */
    private List<Path> filesNewestFirst() {
        List<Path> files = new ArrayList<>();
        Set<String> packedDays = new java.util.HashSet<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder)) {
            for (Path file : stream) {
                String name = file.getFileName().toString();
                if (name.endsWith(PACKED) && dayOf(name, PACKED) != null) {
                    files.add(file);
                    packedDays.add(name.substring(0, name.length() - PACKED.length()));
                }
            }
            try (DirectoryStream<Path> again = Files.newDirectoryStream(folder, "*" + PLAIN)) {
                for (Path file : again) {
                    String name = file.getFileName().toString();
                    String day = name.substring(0, name.length() - PLAIN.length());
                    if (dayOf(name, PLAIN) != null && !packedDays.contains(day)) files.add(file);
                }
            }
        } catch (IOException e) {
            return List.of();
        }
        files.sort(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed());
        return files;
    }

    /**
     * Reads every readable record of the wanted kinds from one file.
     *
     * @param file  the plain or packed file
     * @param kinds the kinds to keep
     * @return the records in file order
     */
    private List<ChatLogRecord> readFile(Path file, Set<ChatLogRecord.Kind> kinds) {
        List<ChatLogRecord> records = new ArrayList<>();
        boolean packed = file.getFileName().toString().endsWith(PACKED);
        try (InputStream raw = Files.newInputStream(file);
             InputStream in = packed ? new GZIPInputStream(raw) : raw;
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                ChatLogRecord record = ChatLogCodec.decode(line);
                if (record != null && kinds.contains(record.kind())) records.add(record);
            }
        } catch (IOException e) {
            //A damaged or half-written file gives what could be read
        }
        return records;
    }

    /**
     * Compresses one plain file next to itself and removes the original.
     *
     * @param file the plain file
     * @return {@code true} if it was compressed
     */
    private boolean pack(Path file) {
        String name = file.getFileName().toString();
        Path target = file.resolveSibling(name.substring(0, name.length() - PLAIN.length()) + PACKED);
        Path temp = file.resolveSibling(name + ".tmp");
        try {
            try (InputStream in = Files.newInputStream(file);
                 OutputStream out = new GZIPOutputStream(Files.newOutputStream(temp))) {
                in.transferTo(out);
            }
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            Files.deleteIfExists(file);
            return true;
        } catch (IOException e) {
            try {
                Files.deleteIfExists(temp);
            } catch (IOException ignored) {
                //Nothing more can be done
            }
            return false;
        }
    }

    /**
     * Reads the day from a file name such as {@code 2026-12-18.jsonl}.
     *
     * @param name   the file name
     * @param suffix the expected ending
     * @return the day, or {@code null} if the name is not one of ours
     */
    private static LocalDate dayOf(String name, String suffix) {
        if (!name.endsWith(suffix)) return null;
        try {
            return LocalDate.parse(name.substring(0, name.length() - suffix.length()));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void closeWriter() {
        if (writer == null) return;
        try {
            writer.close();
        } catch (IOException ignored) {
            //Closing a broken file has nothing to recover
        }
        writer = null;
        writerDay = null;
    }
}
