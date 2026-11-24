package br.com.psoa.smbox.content;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class VisibleTextExtractorTest {

    private final MarkdownService service = new MarkdownService();

    private String extract(String markdown) {
        return VisibleTextExtractor.extract(service.parse(markdown));
    }

    static Stream<Arguments> visibleText() {
        return Stream.of(
            arguments("**bold** and *it*", "bold and it\n"),
            arguments("Partly hi==ghli==ghted", "Partly highlighted\n"),
            arguments("[link text](https://example.com/secret)", "link text\n"),
            arguments("![alt words](https://x/y.png)", "alt words\n"),
            arguments("`inline` code", "inline code\n"),
            arguments("```\nblock\ncode\n```", "block\ncode\n"),
            arguments("Raw <b>html</b>", "Raw <b>html</b>\n"),
            arguments("soft\nbreak", "soft break\n"),
            arguments("hard\\\nbreak", "hard\nbreak\n"),
            arguments("## Title\n\nBody", "Title\nBody\n"),
            arguments("- [ ] open\n- [x] done", "open\ndone\n"),
            arguments("| A | B |\n| --- | --- |\n| 1 | 2 |", "A B\n1 2\n"),
            arguments("~~gone~~ kept", "gone kept\n"),
            arguments("café", "café\n"),
            arguments("a\\*b\\*", "a*b*\n")
        );
    }

    @ParameterizedTest
    @MethodSource
    void visibleText(String markdown, String expected) {
        assertEquals(expected, extract(markdown));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "&nbsp;", " ", "| |\n| --- |\n| |", "- [ ] ", "- [ ]\n- [x]", "**  **",
        "\n\n\n\n", "---","![](https://x/y.png)"})
    void blank(String markdown) {
        assertTrue(VisibleTextExtractor.isBlank(service.parse(markdown)), markdown);
    }

    @ParameterizedTest
    @ValueSource(strings = {"x", "`x`", "- [ ] x", "| a |\n| --- |", "![a](https://x/y.png)", "<b></b>"})
    void notBlank(String markdown) {
        assertFalse(VisibleTextExtractor.isBlank(service.parse(markdown)), markdown);
    }
}
