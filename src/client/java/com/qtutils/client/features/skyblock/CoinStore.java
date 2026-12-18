package com.qtutils.client.features.skyblock;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Keeps {@link CoinSources} in a file in the config folder, so the next session starts with it. */
final class CoinStore {

    private static final long NEVER = -1_000_000_000_000L;
    private static final long SAVE_DELAY_MS = 5_000L;

    private long changedSince = NEVER;

    /** Creates a store. */
    CoinStore() {
    }

    /**
     * Loads the saved data, if there is any.
     *
     * @param sources the cache to fill
     */
    void load(CoinSources sources) {
        Path file = file();
        if (!Files.isRegularFile(file)) return;
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            sources.load(text);
        } catch (IOException exception) {
            // The menus will teach it again.
        }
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
        write(sources);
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
     */
    private void write(CoinSources sources) {
        String text = sources.save();
        if (text.isEmpty()) return;
        try {
            Files.writeString(file(), text, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            // Saving is a convenience only.
        }
    }

    /**
     * Returns where the data is kept.
     *
     * @return the file in the config folder
     */
    private static Path file() {
        Path folder = FabricLoader.getInstance().getConfigDir();
        return folder.resolve("qtutils-coin-data.properties");
    }
}
