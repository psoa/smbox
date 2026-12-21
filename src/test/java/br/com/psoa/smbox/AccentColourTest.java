package br.com.psoa.smbox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The accent is blue (docs/policies/desktop-webview.md, rule 6): no indigo is left in the pages. */
class AccentColourTest {

    // indigo-600, 500, 200, 300 and 100, as hex and as the rgb forms used by input.css and Tailwind.
    private static final List<String> OLD_ACCENT = List.of("indigo",
        "#4f46e5", "#6366f1", "#c7d2fe", "#a5b4fc", "#e0e7ff",
        "79 70 229", "99 102 241", "199 210 254", "165 180 252", "224 231 255",
        "79, 70, 229", "99, 102, 241", "199, 210, 254", "165, 180, 252", "224, 231, 255");

    @Test
    void noIndigoIsLeft() throws IOException {
        List<Path> files = new ArrayList<>(List.of(Path.of("src/main/tailwind/input.css"),
            Path.of("src/main/resources/static/css/app.css")));
        try (Stream<Path> templates = Files.walk(Path.of("src/main/resources/templates"))) {
            templates.filter(path -> path.toString().endsWith(".html")).forEach(files::add);
        }
        assertTrue(files.size() > 10, files.toString());

        List<String> found = new ArrayList<>();
        for (Path file : files) {
            String text = Files.readString(file).toLowerCase(Locale.ROOT);
            OLD_ACCENT.stream().filter(text::contains).forEach(colour -> found.add(file + ": " + colour));
        }
        assertEquals(List.of(), found);
    }
}
