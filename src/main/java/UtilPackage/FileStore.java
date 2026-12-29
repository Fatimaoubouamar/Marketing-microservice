package UtilPackage;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Properties;

/**
 * Petite "base de données" dans un fichier (dossier output/) pour que les services
 * gardent leurs données (points de fidélité, usage des codes...) même après un redémarrage.
 */
public class FileStore {
    private static final Path DIR = Path.of("output");

    private final Path file;
    private final Properties props = new Properties();

    public FileStore(String fileName) {
        try {
            Files.createDirectories(DIR);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        this.file = DIR.resolve(fileName);
        if (Files.exists(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                props.load(in);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    public synchronized String get(String key) {
        return props.getProperty(key);
    }

    public synchronized boolean has(String key) {
        return props.getProperty(key) != null;
    }

    public synchronized int getInt(String key) {
        return Integer.parseInt(props.getProperty(key, "0"));
    }

    public synchronized void put(String key, String value) {
        props.setProperty(key, value);
        save();
    }

    public synchronized void putInt(String key, int value) {
        put(key, String.valueOf(value));
    }

    public synchronized void remove(String key) {
        props.remove(key);
        save();
    }

    private void save() {
        try (OutputStream out = Files.newOutputStream(file)) {
            props.store(out, "MarketingRabbit data");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // Ajoute une ligne à un fichier texte (journal des emails, factures...)
    public static synchronized void appendLog(String fileName, String line) {
        try {
            Files.createDirectories(DIR);
            Files.writeString(DIR.resolve(fileName), line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
