package com.qtutils.client.features.skyblock;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Writes timestamped tracker inputs to a local text file so a farming run can be replayed. */
public final class ZealotRecorder {

    private BufferedWriter writer;
    private long startMillis;

    /** Creates an idle recorder. */
    ZealotRecorder() {
    }

    /**
     * Indicates whether a recording is running.
     *
     * @return {@code true} while recording
     */
    boolean isRecording() {
        return writer != null;
    }

    /**
     * Starts a new recording.
     *
     * @param file the output file
     * @param now  the current time
     * @return {@code true} if the file was opened
     */
    boolean start(Path file, long now) {
        stop();
        try {
            writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8);
            startMillis = now;
            return true;
        } catch (IOException exception) {
            return false;
        }
    }

    /**
     * Appends one event if recording.
     *
     * @param now   the current time
     * @param type  the event type
     * @param value the event details
     */
    void log(long now, String type, String value) {
        if (writer == null) return;
        try {
            long offset = now - startMillis;
            writer.write(offset + "\t" + type + "\t" + value);
            writer.newLine();
        } catch (IOException exception) {
            stop();
        }
    }

    /** Closes the file. */
    void stop() {
        if (writer == null) return;
        BufferedWriter closing = writer;
        writer = null;
        try {
            closing.close();
        } catch (IOException exception) {
            // The recording is only diagnostic, so a failed close is ignored.
        }
    }
}