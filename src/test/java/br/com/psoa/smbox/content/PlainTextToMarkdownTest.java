package br.com.psoa.smbox.content;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class PlainTextToMarkdownTest {

    private static final String NB = " ";

    private final MarkdownService service = new MarkdownService();

    static Stream<Arguments> conversion() {
        return Stream.of(
            arguments(null, ""),
            arguments("", ""),
            arguments("plain words", "plain words"),
            arguments("a\nb", "a\\\nb"),
            arguments("a\r\nb\rc", "a\\\nb\\\nc"),
            arguments("trailing   \nspaces\t", "trailing\\\nspaces"),
            arguments("a\n\nb", "a\n\nb"),
            arguments("a\n\n\nb", "a\n\n\n\nb"),
            arguments("a\n\n\n\nb", "a\n\n\n\n&nbsp;\n\nb"),
            arguments("a\n\n\n\n\nb", "a\n\n\n\n&nbsp;\n\n&nbsp;\n\nb"),
            arguments("\n\n\nleading and trailing\n\n\n", "leading and trailing"),
            arguments("  two", NB + NB + "two"),
            arguments("\ttab", NB.repeat(4) + "tab"),
            arguments(" \tmixed", NB.repeat(5) + "mixed"),
            arguments("- dash", "\\- dash"),
            arguments("1. one", "1\\. one"),
            arguments("# hash", "\\# hash"),
            arguments("**b** <b>x</b> ==h== `c` [l](u) a|b ~s~ _u_ \\",
                "\\*\\*b\\*\\* \\<b\\>x\\</b\\> \\=\\=h\\=\\= \\`c\\` \\[l\\]\\(u\\) a\\|b \\~s\\~ \\_u\\_ \\\\"),
            arguments("R&D &copy;", "R\\&D \\&copy;"),
            arguments("https://example.com", "https\\://example\\.com"),
            arguments("ends with \\\nnext", "ends with \\\\\\\nnext"),
            arguments("acentuação 50%", "acentuação 50%")
        );
    }

    @ParameterizedTest
    @MethodSource
    void conversion(String plain, String expectedMarkdown) {
        String markdown = PlainTextToMarkdown.convert(plain);
        assertEquals(expectedMarkdown, markdown);
        // &nbsp; only ever forms a whole empty paragraph; indentation uses U+00A0.
        for (String line : markdown.split("\n")) {
            assertFalse(line.contains("&nbsp;") && !line.equals("&nbsp;"), markdown);
        }
    }

    /**
     * Round trip: the converted Markdown shows exactly the original text (indentation as
     * U+00A0, paragraphs and empty paragraphs as line ends) with no formatting at all.
     */
    static Stream<Arguments> roundTrip() {
        return Stream.of(
            arguments("- not a list\n- still not", "- not a list\n- still not\n"),
            arguments("* star\n+ plus", "* star\n+ plus\n"),
            arguments("1. not ordered\n2) nor this", "1. not ordered\n2) nor this\n"),
            arguments("# not a heading\n## nor this", "# not a heading\n## nor this\n"),
            arguments("**not bold** _not em_ ~~not del~~", "**not bold** _not em_ ~~not del~~\n"),
            arguments("<b>literal</b> <script>x</script>", "<b>literal</b> <script>x</script>\n"),
            arguments("> not a quote", "> not a quote\n"),
            arguments("==not highlighted==", "==not highlighted==\n"),
            arguments("[not](a link) ![nor](an image)", "[not](a link) ![nor](an image)\n"),
            arguments("| a | b |\n| - | - |", "| a | b |\n| - | - |\n"),
            arguments("```\nnot code\n```", "```\nnot code\n```\n"),
            arguments("    four spaces", NB.repeat(4) + "four spaces\n"),
            arguments("Ideas:\n  - buy *paint* (2 cans)\n    # not a heading\n\tTab \\ backslash",
                "Ideas:\n" + NB.repeat(2) + "- buy *paint* (2 cans)\n" + NB.repeat(4) + "# not a heading\n"
                    + NB.repeat(4) + "Tab \\ backslash\n"),
            arguments("a\n\nb", "a\nb\n"),
            arguments("a\n\n\nb", "a\n\nb\n"),
            arguments("a\n\n\n\nb", "a\n\n\nb\n"),
            arguments("a\n\n\n\n\nb", "a\n\n\n\nb\n"),
            arguments("---\n***\n___", "---\n***\n___\n"),
            arguments("Title\n===", "Title\n===\n"),
            arguments("&amp; &nbsp; &#65;", "&amp; &nbsp; &#65;\n"),
            arguments("www.example.com and me@example.com", "www.example.com and me@example.com\n")
        );
    }

    @ParameterizedTest
    @MethodSource
    void roundTrip(String plain, String expectedVisibleText) {
        var document = service.parse(PlainTextToMarkdown.convert(plain));
        assertEquals(expectedVisibleText, VisibleTextExtractor.extract(document));

        String html = service.render(document);
        assertEquals("", html.replaceAll("</?p>|<br />|\\s", "").replaceAll("[^<]", ""),
            "only paragraphs and line breaks expected: " + html);
    }
}
