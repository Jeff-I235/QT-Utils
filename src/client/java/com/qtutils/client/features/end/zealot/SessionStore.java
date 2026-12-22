package com.qtutils.client.features.end.zealot;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Keeps the Zealot Tracker's counts in the config folder, so a session carries on after the game is
 * closed and reopened. It writes a few seconds after the counts change and once more when the game
 * closes. the Reset Zealot Session button starts a new session and clears the saved counts.
 */
final class SessionStore {

    private static final long NEVER = -1_000_000_000_000L;
    //Wait this long after a change before writing, so a busy farm does not write every kill
    private static final long SAVE_DELAY_MS = 10_000L;
    private static final String FILE_NAME = "qtutils-zealot-session.properties";

    private ZealotKillEngine.Saved written;
    private long changedSince = NEVER;

    //Creates a store that has written nothing yet
    SessionStore() {
    }

    /**
     * Restores the counts saved by an earlier game launch, if any.
     *
     * @param engine the engine to restore into
     */
    void load(ZealotKillEngine engine) {
        Path file = file();
        if (!Files.isRegularFile(file)) return;
        try {
            Properties properties = new Properties();
            properties.load(new StringReader(Files.readString(file, StandardCharsets.UTF_8)));
            ZealotKillEngine.Saved saved = new ZealotKillEngine.Saved(
                    intOf(properties, "kills"), intOf(properties, "specials"), intOf(properties, "eyes"),
                    intOf(properties, "total_at_special"), longOf(properties, "active_millis"));
            engine.restore(saved);
            written = saved;
        } catch (IOException | RuntimeException exception) {
            //A damaged file starts a fresh session
        }
    }

    /**
     * Writes the counts a little while after they change.
     *
     * @param engine the engine
     * @param now    the current time
     */
    void tick(ZealotKillEngine engine, long now) {
        ZealotKillEngine.Saved current = engine.saved();
        if (sameCounts(current, written)) {
            changedSince = NEVER;
            return;
        }
        if (changedSince == NEVER) changedSince = now;
        if (now - changedSince < SAVE_DELAY_MS) return;
        write(current);
    }

    /**
     * Writes the counts now if they changed, for example when the game closes or after a reset.
     *
     * @param engine the engine
     */
    void flush(ZealotKillEngine engine) {
        ZealotKillEngine.Saved current = engine.saved();
        //Here the active time counts too, so closing the game keeps the kills per hour right
        if (current.equals(written)) return;
        write(current);
    }

    /**
     * Tells whether two snapshots hold the same counts. Active time alone does not count as a change,
     * so an idle player does not cause writes.
     *
     * @param a one snapshot
     * @param b the other, or {@code null}
     * @return {@code true} if kills, Specials and Eyes match
     */
    private static boolean sameCounts(ZealotKillEngine.Saved a, ZealotKillEngine.Saved b) {
        return b != null && a.kills() == b.kills() && a.specials() == b.specials() && a.eyes() == b.eyes()
                && a.totalAtSpecial() == b.totalAtSpecial();
    }

    /**
     * Writes a snapshot to the file.
     *
     * @param saved the counts
     */
    private void write(ZealotKillEngine.Saved saved) {
        changedSince = NEVER;
        Properties properties = new Properties();
        properties.setProperty("kills", String.valueOf(saved.kills()));
        properties.setProperty("specials", String.valueOf(saved.specials()));
        properties.setProperty("eyes", String.valueOf(saved.eyes()));
        properties.setProperty("total_at_special", String.valueOf(saved.totalAtSpecial()));
        properties.setProperty("active_millis", String.valueOf(saved.activeMillis()));
        try {
            StringWriter text = new StringWriter();
            properties.store(text, "QTUtils Zealot Tracker session");
            Files.writeString(file(), text.toString(), StandardCharsets.UTF_8);
            written = saved;
        } catch (IOException exception) {
            //Saving is a convenience only; the next change tries again
        }
    }

    /**
     * Reads a whole number, or 0 if it is missing.
     *
     * @param properties the saved values
     * @param key        the key
     * @return the value
     */
    private static int intOf(Properties properties, String key) {
        return Integer.parseInt(properties.getProperty(key, "0").trim());
    }

    /**
     * Reads a long number, or 0 if it is missing.
     *
     * @param properties the saved values
     * @param key        the key
     * @return the value
     */
    private static long longOf(Properties properties, String key) {
        return Long.parseLong(properties.getProperty(key, "0").trim());
    }

    /**
     * Returns the session file in the config folder.
     *
     * @return the path
     */
    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }
}
