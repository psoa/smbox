package br.com.psoa.smbox;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * The JavaFX WebView cannot load WOFF2, only WOFF and TTF, and draws a variable-weight file at its
 * default weight, so bold is lost. Every icon and app font therefore needs a WOFF or TTF source, and
 * Inter and Merriweather need one static file per weight. WOFF2 sources next to them do no harm.
 */
class WebViewFontsTest {

    private static final Path STATIC = Path.of("src/main/resources/static");
    private static final String APP_FONTS = "css/fonts.css";
    private static final String ICONS = "vendor/fontawesome/css/all.min.css";

    private static final Pattern FONT_FACE = Pattern.compile("@font-face\\s*\\{([^}]*)}");
    private static final Pattern SOURCE = Pattern.compile(
        "url\\(\\s*[\"']?([^\"')]+)[\"']?\\s*\\)(?:\\s*format\\(\\s*[\"']?([^\"')]+)[\"']?\\s*\\))?");

    @ParameterizedTest
    @ValueSource(strings = {APP_FONTS, ICONS})
    void everyFontFaceHasAFileTheWebViewCanLoad(String css) throws IOException {
        List<FontFace> faces = fontFaces(css);
        assertFalse(faces.isEmpty(), "no @font-face in " + css);

        List<String> broken = new ArrayList<>();
        for (FontFace face : faces) {
            if (face.loadable().isEmpty()) {
                broken.add(face.toString());
            }
        }
        assertEquals(List.of(), broken, "@font-face without an existing WOFF or TTF file in " + css);
    }

    // The weights the app uses. Weight 300 is declared today but nothing uses it.
    @ParameterizedTest(name = "{0} {1}: {2}")
    @CsvSource({
        "Inter,        400, body text (font-sans on <body>)",
        "Inter,        500, 'buttons, links and category chips (font-medium)'",
        "Inter,        600, 'form labels and folder headings (font-semibold), toolbar sub (input.css)'",
        "Inter,        700, post titles in the list rows (font-bold)",
        "Merriweather, 400, post content and the editor (font-serif)",
        "Merriweather, 600, empty-list titles (font-serif font-semibold)",
        "Merriweather, 700, 'page headings (font-bold), .md-content h2-h6, th and strong, .dialog-title'",
    })
    void everyWeightInUseHasItsOwnStaticFile(String family, String weight, String usedBy) throws IOException {
        List<FontFace> faces = fontFaces(APP_FONTS).stream()
            .filter(face -> face.family().equals(family) && face.weight().equals(weight)).toList();
        // English and Portuguese text: a face for latin-ext only does not count.
        for (int letter : new int[] {'A', 'ã'}) {
            List<Path> files = faces.stream().filter(face -> face.covers(letter))
                .flatMap(face -> face.loadable().stream()).toList();
            assertFalse(files.isEmpty(), "no @font-face with a WOFF or TTF file for " + family + " " + weight
                + " and the letter " + Character.toString(letter) + "; used by " + usedBy);
        }
    }

    @Test
    void appFontFilesAreStaticAndNotSharedBetweenWeights() throws IOException {
        List<FontFace> faces = fontFaces(APP_FONTS).stream()
            .filter(face -> List.of("Inter", "Merriweather").contains(face.family())).toList();
        List<String> wrong = new ArrayList<>();
        int checked = 0;
        for (FontFace face : faces) {
            for (Path file : face.loadable()) {
                checked++;
                if (tables(file).contains("fvar")) {
                    wrong.add(file + " is a variable font");
                }
                for (FontFace other : faces) {
                    for (Path otherFile : other.loadable()) {
                        if (!other.weight().equals(face.weight()) && Files.mismatch(file, otherFile) == -1) {
                            wrong.add(file + " serves both " + face.weight() + " and " + other.weight());
                        }
                    }
                }
            }
        }
        assertFalse(checked == 0, "no WOFF or TTF file for Inter or Merriweather in " + APP_FONTS);
        assertEquals(List.of(), wrong);
    }

    // --- CSS ---

    private record FontFace(String css, String body) {

        String family() {
            return descriptor("font-family", "").replaceAll("[\"']", "");
        }

        /** As a number; a range such as "300 700" stays as written. */
        String weight() {
            String weight = descriptor("font-weight", "400");
            return weight.equals("normal") ? "400" : weight.equals("bold") ? "700" : weight;
        }

        boolean covers(int codePoint) {
            for (String range : descriptor("unicode-range", "U+0-10FFFF").split(",")) {
                String[] ends = range.trim().substring(2).split("-");
                int from = Integer.parseInt(ends[0].replace('?', '0'), 16);
                int to = Integer.parseInt(ends[ends.length - 1].replace('?', 'F'), 16);
                if (from <= codePoint && codePoint <= to) {
                    return true;
                }
            }
            return false;
        }

        /** The sources that exist, really are WOFF or TTF, and are not announced as something else. */
        List<Path> loadable() {
            List<Path> files = new ArrayList<>();
            Matcher source = SOURCE.matcher(body);
            while (source.find()) {
                String url = source.group(1).replaceAll("[?#].*", "");
                Path file = url.startsWith("/") ? STATIC.resolve(url.substring(1))
                    : STATIC.resolve(css).resolveSibling(url).normalize();
                String format = source.group(2);
                if ((format == null || List.of("woff", "truetype").contains(format)) && isWoffOrTtf(file)) {
                    files.add(file);
                }
            }
            return files;
        }

        private String descriptor(String name, String missing) {
            Matcher matcher = Pattern.compile("(?:^|;)\\s*" + name + "\\s*:\\s*([^;]+)").matcher(body);
            return matcher.find() ? matcher.group(1).trim() : missing;
        }

        @Override
        public String toString() {
            return family() + " " + weight() + " " + SOURCE.matcher(body).results().map(m -> m.group(1)).toList();
        }
    }

    private static List<FontFace> fontFaces(String css) throws IOException {
        String text = Files.readString(STATIC.resolve(css)).replaceAll("(?s)/\\*.*?\\*/", "");
        return FONT_FACE.matcher(text).results().map(match -> new FontFace(css, match.group(1))).toList();
    }

    // --- font files ---

    private static final int WOFF = 0x774F4646; // "wOFF"
    private static final int TTF = 0x00010000;

    private static boolean isWoffOrTtf(Path file) {
        try {
            if (!Files.isRegularFile(file) || Files.size(file) < 12) {
                return false;
            }
            int signature = ByteBuffer.wrap(Files.readAllBytes(file)).getInt();
            return signature == WOFF || signature == TTF;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The table tags from the font's directory, which WOFF leaves uncompressed. */
    private static List<String> tables(Path file) throws IOException {
        ByteBuffer font = ByteBuffer.wrap(Files.readAllBytes(file));
        boolean woff = font.getInt(0) == WOFF;
        int count = font.getShort(woff ? 12 : 4);
        List<String> tags = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            byte[] tag = new byte[4];
            font.get(woff ? 44 + i * 20 : 12 + i * 16, tag);
            tags.add(new String(tag, StandardCharsets.US_ASCII));
        }
        return tags;
    }
}
