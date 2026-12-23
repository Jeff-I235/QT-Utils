package com.qtutils.client.features.end.zealot;

import com.qtutils.client.record.RecordSource;
import com.qtutils.client.record.Recorder;

//The Zealot Tracker's lines in the shared recording, which the replay tool reads
public final class ZealotRecorder {

    //Creates the writer
    ZealotRecorder() {
    }

    //Whether these lines are being written
    boolean isRecording() {
        return Recorder.shared().isOn(RecordSource.ZEALOT);
    }

    /**
     * Appends one event if these lines are being written.
     *
     * @param now   the current time
     * @param type  the event type
     * @param value the event details
     */
    void log(long now, String type, String value) {
        if (isRecording()) Recorder.shared().log(now, type, value);
    }
}
