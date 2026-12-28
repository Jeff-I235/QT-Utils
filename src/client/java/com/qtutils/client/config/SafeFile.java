package com.qtutils.client.config;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Reads and writes the mod's small text files so that nothing is lost: a new version only takes the old one's place once it is
 * whole, and a damaged file is set aside under a dated name instead of being written over. No game code.
 */
public final class SafeFile {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss");
    //A virus scanner can hold the old file for a moment
    private static final int MOVE_TRIES = 3;
    private static final long MOVE_WAIT_MS = 10;

    //Files that could not be read or set aside, which are not written over until the game restarts
    private static final Set<Path> LOCKED = new HashSet<>();
    private static final List<String> NOTICES = new ArrayList<>();

    private SafeFile() {
    }

    /**
     * Hands a file's text to a reader. One that is empty, is not text, or makes the reader fail is damaged, and is set aside.
     *
     * @param file   the file; nothing happens if there is none
     * @param reader what reads it
     */
    public static synchronized void read(Path file, Consumer<String> reader) {
        if (!Files.exists(file)) return;
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (CharacterCodingException exception) {
            setAside(file);
            return;
        } catch (IOException exception) {
            lock(file);
            return;
        }
        //A power cut can leave a file with nothing in it, or only zeros
        if (text.isBlank() || text.indexOf('\0') >= 0) {
            setAside(file);
            return;
        }
        try {
            reader.accept(text);
        } catch (RuntimeException exception) {
            setAside(file);
        }
    }

    /**
     * Writes a file. The old version stays until the new one is on the disk.
     *
     * @param file the file
     * @param text what it holds from now on
     * @throws IOException if it could not be written; the old version is still there
     */
    public static synchronized void write(Path file, String text) throws IOException {
        if (LOCKED.contains(file)) throw new IOException(file.getFileName() + " could not be read, so it is not written over");
        Files.createDirectories(file.getParent());
        Path fresh = file.resolveSibling(file.getFileName() + ".tmp");
        try (FileChannel channel = FileChannel.open(fresh, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING)) {
            ByteBuffer bytes = StandardCharsets.UTF_8.encode(text);
            while (bytes.hasRemaining()) channel.write(bytes);
            channel.force(true);
        }
        replace(fresh, file);
    }

    //What to tell the player about files that could not be read, once each
    public static synchronized List<String> takeNotices() {
        if (NOTICES.isEmpty()) return List.of();
        List<String> taken = List.copyOf(NOTICES);
        NOTICES.clear();
        return taken;
    }

    private static void replace(Path fresh, Path file) throws IOException {
        for (int attempt = 1; ; attempt++) {
            try {
                move(fresh, file);
                return;
            } catch (IOException exception) {
                if (attempt == MOVE_TRIES) throw exception;
                try {
                    Thread.sleep(MOVE_WAIT_MS);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw exception;
                }
            }
        }
    }

    private static void move(Path fresh, Path file) throws IOException {
        try {
            Files.move(fresh, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void setAside(Path file) {
        String name = file.getFileName() + ".damaged-" + LocalDateTime.now().format(DATE);
        Path kept = file.resolveSibling(name);
        for (int copy = 2; Files.exists(kept); copy++) kept = file.resolveSibling(name + "-" + copy);
        try {
            Files.move(file, kept);
        } catch (IOException exception) {
            lock(file);
            return;
        }
        NOTICES.add(file.getFileName() + " was damaged and starts over. The old file is kept as " + kept.getFileName()
                + " in the config folder.");
    }

    private static void lock(Path file) {
        LOCKED.add(file);
        NOTICES.add(file.getFileName() + " could not be read. Changes to it are not saved until you restart the game.");
    }
}
