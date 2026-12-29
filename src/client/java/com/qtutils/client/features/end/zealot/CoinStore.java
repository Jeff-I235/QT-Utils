package com.qtutils.client.features.end.zealot;

import com.qtutils.client.config.ConfigFolder;
import com.qtutils.client.config.SafeFile;

import java.io.IOException;
import java.nio.file.Path;

//Keeps CoinSources in a file in the config folder, so the next session starts with it
final class CoinStore {

    private static final long NEVER = -1_000_000_000_000L;
    private static final long SAVE_DELAY_MS = 5_000L;

    private final Path file = ConfigFolder.file("qtutils-coin-data.properties");
    private long changedSince = NEVER;

    //Creates a store
    CoinStore() {
    }

    /**
     * Loads the saved data, if there is any.
     *
     * @param sources the cache to fill
     */
    void load(CoinSources sources) {
        SafeFile.read(file, sources::load);
    }

    /**
     * Saves the data a few seconds after it last changed. Call every tick.
     *
     * @param sources the cache
     * @param now     the current time in milliseconds
     */
    void tick(CoinSources sources, long now) {
        boolean changed = sources.takeDirty();
        if (changed && changedSince == NEVER) changedSince = now;
        boolean due = changedSince != NEVER && now - changedSince >= SAVE_DELAY_MS;
        if (!due) return;
        changedSince = NEVER;
        //Tried again a little later if it fails
        if (!write(sources)) changedSince = now;
    }

    /**
     * Saves at once if anything changed since the last save. Call when the game closes or the
     * world changes, so that a change from the last few seconds is not lost.
     *
     * @param sources the cache
     */
    void flush(CoinSources sources) {
        boolean changed = sources.takeDirty();
        boolean pending = changedSince != NEVER;
        if (!changed && !pending) return;
        changedSince = NEVER;
        write(sources);
    }

    /**
     * Writes the data to the file.
     *
     * @param sources the cache
     * @return {@code false} if it failed
     */
    private boolean write(CoinSources sources) {
        String text = sources.save();
        if (text.isEmpty()) return true;
        try {
            SafeFile.write(file, text);
            return true;
        } catch (IOException exception) {
            return false;
        }
    }
}
