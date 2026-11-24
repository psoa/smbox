package br.com.psoa.smbox;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppSettingsTest {

    @TempDir
    Path tempHome;

    private String previousHome;

    @BeforeEach
    void overrideHome() {
        previousHome = System.getProperty("user.home");
        System.setProperty("user.home", tempHome.toString());
    }

    @AfterEach
    void restoreHome() {
        System.setProperty("user.home", previousHome);
    }

    @Test
    void valuesSurviveANewInstance() {
        AppSettings settings = new AppSettings();
        settings.set("locale", "pt");
        settings.set("note", "ação");

        AppSettings reloaded = new AppSettings();
        assertEquals("pt", reloaded.get("locale", "en"));
        assertEquals("ação", reloaded.get("note", null));
        assertTrue(Files.isRegularFile(SmboxPaths.settingsFile()));
    }

    @Test
    void missingFileReturnsDefaults() {
        assertTrue(Files.notExists(SmboxPaths.settingsFile()));
        AppSettings settings = new AppSettings();
        assertEquals("en", settings.get("locale", "en"));
    }

    @Test
    void corruptFileReturnsDefaults() throws Exception {
        Files.createDirectories(SmboxPaths.homeDir());
        // A malformed \\u escape makes Properties.load throw IllegalArgumentException.
        Files.writeString(SmboxPaths.settingsFile(), "locale=pt\nbroken=\\uZZZZ\n", StandardCharsets.UTF_8);

        AppSettings settings = assertDoesNotThrow(AppSettings::new);
        assertEquals("en", settings.get("locale", "en"));
    }

    @Test
    void invalidUtf8ReturnsDefaults() throws Exception {
        Files.createDirectories(SmboxPaths.homeDir());
        Files.write(SmboxPaths.settingsFile(), new byte[] {'l', '=', (byte) 0xC3, (byte) 0x28, '\n'});

        AppSettings settings = assertDoesNotThrow(AppSettings::new);
        assertEquals("en", settings.get("locale", "en"));
    }

    @Test
    void unreadableFileReturnsDefaultsAndWritesDoNotThrow() throws Exception {
        // A directory where the file should be cannot be read or replaced on any OS.
        Files.createDirectories(SmboxPaths.settingsFile());

        AppSettings settings = assertDoesNotThrow(AppSettings::new);
        assertEquals("en", settings.get("locale", "en"));
        assertDoesNotThrow(() -> settings.set("locale", "pt"));
        // The value is kept in memory for the session even though the write failed.
        assertEquals("pt", settings.get("locale", "en"));
        assertEquals(List.of(SmboxPaths.settingsFile()), listHomeDir());
    }

    @Test
    void writeLeavesNoTempFiles() throws Exception {
        AppSettings settings = new AppSettings();
        settings.set("locale", "pt");
        settings.set("locale", "en");

        assertEquals(List.of(SmboxPaths.settingsFile()), listHomeDir());
    }

    private static List<Path> listHomeDir() throws Exception {
        try (Stream<Path> files = Files.list(SmboxPaths.homeDir())) {
            return files.toList();
        }
    }
}
