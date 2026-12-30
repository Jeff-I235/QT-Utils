package com.qtutils.client.features.end.zealot;

import com.qtutils.client.config.ConfigFolder;
import com.qtutils.client.config.SafeFile;

import java.io.IOException;
import java.nio.file.Path;

//Keeps PetBonuses in a file in the config folder, so the next session starts with it
final class PetStore {

    private static final long NEVER = -1_000_000_000_000L;
    private static final long SAVE_DELAY_MS = 5_000L;

    private final Path file = ConfigFolder.file("qtutils-pets.properties");
    private long changedSince = NEVER;

    //Creates a store
    PetStore() {
    }

    /**
     * Loads the saved data, if there is any.
     *
     * @param pets the bonuses to fill
     */
    void load(PetBonuses pets) {
        SafeFile.read(file, pets::load);
    }

    /**
     * Saves the data a few seconds after it last changed. Call every tick.
     *
     * @param pets the bonuses
     * @param now  the current time in milliseconds
     */
    void tick(PetBonuses pets, long now) {
        boolean changed = pets.takeDirty();
        if (changed && changedSince == NEVER) changedSince = now;
        boolean due = changedSince != NEVER && now - changedSince >= SAVE_DELAY_MS;
        if (!due) return;
        changedSince = NEVER;
        //Tried again a little later if it fails
        if (!write(pets)) changedSince = now;
    }

    /**
     * Saves at once if anything changed since the last save. Call when the game closes or the
     * world changes, so that a change from the last few seconds is not lost.
     *
     * @param pets the bonuses
     */
    void flush(PetBonuses pets) {
        boolean changed = pets.takeDirty();
        boolean pending = changedSince != NEVER;
        if (!changed && !pending) return;
        changedSince = NEVER;
        write(pets);
    }

    /**
     * Writes the data to the file.
     *
     * @param pets the bonuses
     * @return {@code false} if it failed
     */
    private boolean write(PetBonuses pets) {
        String text = pets.save();
        if (text.isEmpty()) return true;
        try {
            SafeFile.write(file, text);
            return true;
        } catch (IOException exception) {
            return false;
        }
    }
}
