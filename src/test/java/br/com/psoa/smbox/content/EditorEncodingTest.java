package br.com.psoa.smbox.content;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * The server must read the editor's Markdown the way the editor does. These are the exact
 * strings TipTap 3.35 writes (measured in step 8 and pinned by the frontend test
 * "empty paragraph encoding" in src/main/frontend/test/editor.test.js) with TipTap's own count
 * of empty paragraphs after reloading them.
 */
class EditorEncodingTest {

    private final MarkdownService service = new MarkdownService();

    static Stream<Arguments> tiptapOutput() {
        return Stream.of(
            arguments("A, B", "A\n\nB", 0),
            arguments("A, 1 empty, B", "A\n\n\n\nB", 1),
            arguments("A, 2 empty, B", "A\n\n\n\n&nbsp;\n\nB", 2),
            arguments("A, 3 empty, B", "A\n\n\n\n&nbsp;\n\n&nbsp;\n\nB", 3),
            arguments("table, B", "\n| A   |\n| --- |\n| 1   |\n\n\nB", 0),
            arguments("table, 1 empty, B", "\n| A   |\n| --- |\n| 1   |\n\n\n\n\nB", 1)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void tiptapOutput(String name, String markdown, int emptyParagraphs) {
        String html = service.render(markdown);
        assertEquals(emptyParagraphs, count(html, "<p></p>"), html);
    }

    private static int count(String haystack, String needle) {
        int n = 0;
        for (int i = haystack.indexOf(needle); i >= 0; i = haystack.indexOf(needle, i + 1)) {
            n++;
        }
        return n;
    }
}
