package br.com.psoa.smbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/**
 * User settings in {@code ~/smbox/settings.properties} (UTF-8). Never throws to the caller:
 * a missing, unreadable or corrupt file is logged and treated as empty, so defaults apply.
 */
@Component
public class AppSettings {

    private static final Logger log = LoggerFactory.getLogger(AppSettings.class);

    private final Path file;
    private final Properties props = new Properties();

    public AppSettings() {
        this.file = SmboxPaths.settingsFile();
        load();
    }

    public synchronized String get(String key, String defaultValue) {
        return props.getProperty(key, defaultValue);
    }

    /**
     * Stores the value in memory and writes the file. A failed write is logged; the
     * in-memory value is kept for the rest of the session.
     */
    public synchronized void set(String key, String value) {
        props.setProperty(key, value);
        save();
    }

    private void load() {
        if (!Files.exists(file)) {
            return;
        }
        Properties loaded = new Properties();
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            loaded.load(in);
            props.putAll(loaded);
        } catch (IOException | RuntimeException e) {
            log.warn("Cannot read settings file {}; using defaults", file, e);
        }
    }

    // Write a temp file in the same directory, then move it over the real one so a crash
    // mid-write never leaves a truncated settings file.
    private void save() {
        Path tmp = null;
        try {
            Files.createDirectories(file.getParent());
            tmp = Files.createTempFile(file.getParent(), "settings", ".tmp");
            try (Writer out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                props.store(out, "Smbox settings");
            }
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException e) {
            log.warn("Cannot write settings file {}", file, e);
        } finally {
            if (tmp != null) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException ignored) {
                }
            }
        }
    }
}
