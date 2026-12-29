package com.qtutils.client.config;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Properties;
import java.util.function.Consumer;

//A feature's saved values in a .properties file, read and written through SafeFile. No game code
public final class PropertiesFile {

    private final Path file;
    private final String title;

    /**
     * Creates it without reading anything.
     *
     * @param file  where the values are kept, see {@link ConfigFolder#file}
     * @param title the first line of the file
     */
    public PropertiesFile(Path file, String title) {
        this.file = file;
        this.title = title;
    }

    //Hands over the saved values, if there are any; a reader that throws says the file is damaged
    public void load(Consumer<Properties> reader) {
        SafeFile.read(file, text -> {
            Properties properties = new Properties();
            try {
                properties.load(new StringReader(text));
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
            reader.accept(properties);
        });
    }

    //Writes the values; false if that failed and should be tried again
    public boolean save(Properties properties) {
        try {
            StringWriter text = new StringWriter();
            properties.store(text, title);
            SafeFile.write(file, text.toString());
            return true;
        } catch (IOException exception) {
            return false;
        }
    }
}
