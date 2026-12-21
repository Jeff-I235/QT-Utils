package com.qtutils.client.features.end.golem;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/**
 * Keeps the spots the player recorded with {@code /qtgolem mark} in the config folder.
 */
final class GolemSpotStore {

    private static final String FILE_NAME = "qtutils-golem-spots.properties";

    private GolemSpotStore() {}

    /**
     * Adds the saved marks to a table.
     *
     * @param spots the table to fill
     */
    static void load(GolemSpots spots) {
        Path file = file();
        if (!Files.exists(file)) return;
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        } catch (IOException e) {
            return;
        }
        for (GolemSpot spot : GolemSpot.values()) {
            String value = properties.getProperty(spot.id());
            if (value == null) continue;
            String[] parts = value.split(",");
            if (parts.length != 3) continue;
            try {
                spots.mark(spot, Double.parseDouble(parts[0].trim()), Double.parseDouble(parts[1].trim()),
                        Double.parseDouble(parts[2].trim()));
            } catch (NumberFormatException ignored) {
                //A damaged line is skipped
            }
        }
    }

    /**
     * Writes the marks in a table.
     *
     * @param spots the table
     */
    static void save(GolemSpots spots) {
        Properties properties = new Properties();
        for (GolemSpot spot : GolemSpot.values()) {
            if (!spots.isMarked(spot)) continue;
            double[] at = spots.position(spot);
            properties.setProperty(spot.id(), String.format(Locale.ROOT, "%.1f,%.1f,%.1f", at[0], at[1], at[2]));
        }
        Path file = file();
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file)) {
                properties.store(writer, "End Stone Protector spots recorded in game");
            }
        } catch (IOException ignored) {
            //The marks stay in memory for this session
        }
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }
}
