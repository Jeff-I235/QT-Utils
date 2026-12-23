package com.qtutils.client.record;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The one recording: a text file with a line per event, each the time since the start, a tag and
 * the details, separated by tabs. Which sources are written is chosen on the recorder page. Lines
 * may come from the network thread as well as the game thread. No game code.
 */
public final class Recorder {

    /**
     * Told when a source starts or stops being written, so it can add its opening or closing lines.
     */
    public interface Listener {
        /**
         * A recording is now writing this source.
         *
         * @param source the source
         * @param now    the time, from {@link #now()}
         */
        default void sourceStarted(RecordSource source, long now) {}

        /**
         * A recording is about to stop writing this source.
         *
         * @param source the source
         * @param now    the time, from {@link #now()}
         */
        default void sourceStopped(RecordSource source, long now) {}
    }

    //A recording left running stops here, about 1 GB of text
    static final long MAX_CHARS = 1_000_000_000L;

    private static final long CLOCK_START = System.nanoTime();
    private static final Recorder SHARED = new Recorder();

    private final Set<RecordSource> selected = EnumSet.noneOf(RecordSource.class);
    private final List<Listener> listeners = new ArrayList<>();
    //Read without the lock on the network thread, so that nothing is done while not recording
    private volatile Set<RecordSource> writing = Set.of();
    private BufferedWriter writer;
    private Path file;
    private long startMillis;
    private long chars;

    //The recorder the game uses
    public static Recorder shared() {
        return SHARED;
    }

    //The clock every line is timed with, in milliseconds
    public static long now() {
        return (System.nanoTime() - CLOCK_START) / 1_000_000L;
    }

    public void addListener(Listener listener) {
        listeners.add(listener);
    }

    //Whether a file is being written
    public synchronized boolean isRecording() {
        return writer != null;
    }

    //Whether a line from this source would be written now
    public boolean isOn(RecordSource source) {
        return writing.contains(source);
    }

    public synchronized boolean isSelected(RecordSource source) {
        return selected.contains(source);
    }

    //The chosen sources, in order
    public synchronized List<RecordSource> selected() {
        return List.copyOf(selected);
    }

    /**
     * Chooses whether a source is written. This takes effect at once on a running recording.
     *
     * @param source the source
     * @param on     {@code true} to write it
     */
    public void setSelected(RecordSource source, boolean on) {
        if (isSelected(source) == on) return;
        boolean recording = isRecording();
        //The last lines go in while the source is still being written
        if (recording && !on) listeners.forEach(listener -> listener.sourceStopped(source, now()));
        synchronized (this) {
            if (on) selected.add(source);
            else selected.remove(source);
            if (writer != null) writing = Set.copyOf(selected);
        }
        if (!recording) return;
        log(now(), "SOURCE", source.name() + (on ? " on" : " off"));
        if (on) listeners.forEach(listener -> listener.sourceStarted(source, now()));
    }

    //The file of the running or last recording
    public synchronized Path file() {
        return file;
    }

    //How much was written, in characters
    public synchronized long size() {
        return chars;
    }

    /**
     * Starts a new recording with the chosen sources.
     *
     * @param target the file to write
     * @return {@code false} if the file could not be opened
     */
    public boolean start(Path target) {
        stop();
        long now = now();
        synchronized (this) {
            try {
                writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8);
            } catch (IOException exception) {
                return false;
            }
            file = target;
            startMillis = now;
            chars = 0;
            writing = Set.copyOf(selected);
        }
        log(now, "SESSION", "sources=" + selected());
        for (RecordSource source : selected()) {
            listeners.forEach(listener -> listener.sourceStarted(source, now));
        }
        return true;
    }

    /**
     * Appends one line if a file is being written. Line breaks and tabs in the details become spaces.
     *
     * @param now   the time, from {@link #now()}
     * @param tag   what kind of line it is
     * @param value the details
     */
    public synchronized void log(long now, String tag, String value) {
        if (writer == null) return;
        try {
            String line = (now - startMillis) + "\t" + tag + "\t"
                    + value.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ');
            writer.write(line);
            writer.newLine();
            chars += line.length() + 1;
            if (chars >= MAX_CHARS) close();
        } catch (IOException exception) {
            close();
        }
    }

    //Lets the sources add their last lines, then closes the file
    public void stop() {
        if (!isRecording()) return;
        for (RecordSource source : selected()) {
            listeners.forEach(listener -> listener.sourceStopped(source, now()));
        }
        synchronized (this) {
            close();
        }
    }

    private void close() {
        BufferedWriter closing = writer;
        writer = null;
        writing = Set.of();
        if (closing == null) return;
        try {
            closing.close();
        } catch (IOException exception) {
            //The recording is only for debugging, so a failed close is ignored
        }
    }
}
