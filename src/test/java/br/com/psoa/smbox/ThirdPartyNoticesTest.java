package br.com.psoa.smbox;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Every licence file committed next to fonts or icons under {@code static/} is also copied, whole, into
 * the generated {@code THIRD-PARTY-NOTICES.txt} (see {@code src/main/frontend/scripts/asset-notices.json}).
 */
class ThirdPartyNoticesTest {

    private static final Path STATIC = Path.of("src/main/resources/static");
    private static final Path NOTICES = Path.of("src/main/resources/THIRD-PARTY-NOTICES.txt");

    @Test
    void everyLicenceFileUnderStaticIsInTheNotices() throws IOException {
        List<Path> licences;
        try (Stream<Path> files = Files.walk(STATIC)) {
            licences = files.filter(p -> p.getFileName().toString().toUpperCase().startsWith("LICENSE"))
                    .sorted()
                    .toList();
        }
        assertFalse(licences.isEmpty(), "expected the font and icon licence files under " + STATIC);

        String notices = normalise(Files.readString(NOTICES, StandardCharsets.UTF_8));
        List<Path> missing = licences.stream()
                .filter(p -> !notices.contains(normalise(read(p))))
                .toList();
        assertEquals(List.of(), missing,
                "add these to asset-notices.json and run ./gradlew buildEditorJs");
    }

    private static String read(Path path) {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String normalise(String text) {
        return text.replace("\r\n", "\n").trim();
    }
}
