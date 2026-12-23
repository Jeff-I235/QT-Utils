package com.qtutils.client.gui;

import com.qtutils.client.chat.QtChat;
import com.qtutils.client.record.RecordSource;
import com.qtutils.client.record.Recorder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The debug recorder: start or stop, and a switch for each source. Only in the window opened by
 * {@code /qt record}.
 */
final class RecorderPage extends Page {

    static final String KEY = "recorder";

    private final List<Row> rows = new ArrayList<>();

    /**
     * Builds the page.
     *
     * @param ui      the shared window state
     * @param rebuild builds the window again, after the buttons change what the page shows
     */
    RecorderPage(UiContext ui, Runnable rebuild) {
        Recorder recorder = Recorder.shared();
        rows.add(new ButtonRow(ui, recorder.isRecording() ? "Stop Recording" : "Start Recording", () -> {
            toggleRecording();
            rebuild.run();
        }));
        rows.add(new ButtonRow(ui, "Select All", () -> {
            for (RecordSource source : RecordSource.values()) recorder.setSelected(source, true);
            ui.save();
            rebuild.run();
        }));
        rows.add(new ButtonRow(ui, "Clear All", () -> {
            for (RecordSource source : RecordSource.values()) recorder.setSelected(source, false);
            ui.save();
            rebuild.run();
        }));
        RecordSource.Group group = null;
        for (RecordSource source : RecordSource.values()) {
            if (source.group() != group) {
                group = source.group();
                rows.add(new HeadingRow(ui, group.title()));
            }
            rows.add(new ToggleRow(ui, source.label(), source.description(), () -> recorder.isSelected(source),
                    on -> {
                        recorder.setSelected(source, on);
                        ui.save();
                    }));
        }
    }

    private static void toggleRecording() {
        Recorder recorder = Recorder.shared();
        if (recorder.isRecording()) {
            recorder.stop();
            QtChat.info("Recording saved: " + recorder.file().getFileName(), recorder.file().toString());
            return;
        }
        if (recorder.selected().isEmpty()) {
            QtChat.info("Pick at least one source to record.");
            return;
        }
        Path folder = FabricLoader.getInstance().getGameDir();
        Path file = folder.resolve("qt-record-" + System.currentTimeMillis() + ".txt");
        if (recorder.start(file)) {
            QtChat.info("Recording started: " + file.getFileName(), file.toString());
        } else {
            QtChat.info("Could not create the recording file in " + folder + ".");
        }
    }

    @Override
    String key() {
        return KEY;
    }

    @Override
    String title() {
        return "Recorder";
    }

    @Override
    String description() {
        Recorder recorder = Recorder.shared();
        if (!recorder.isRecording()) return "Not recording. Run /qt record to come back here.";
        return String.format(Locale.ROOT, "Recording to %s (%.1f MB so far). Run /qt record to stop.",
                recorder.file().getFileName(), recorder.size() / 1_000_000.0);
    }

    @Override
    String group() {
        return "Mod Settings";
    }

    @Override
    List<Row> rows() {
        return rows;
    }
}
