package br.com.psoa.smbox.content;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import br.com.psoa.smbox.model.ContentFormat;
import br.com.psoa.smbox.model.Post;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class PostTextServiceTest {

    private final PostTextService service = new PostTextService(new MarkdownService());

    private static Post post(ContentFormat format, String content) {
        Post post = new Post("2024-03-15", "Weekend Ideas", content);
        post.setContentFormat(format);
        return post;
    }

    static Stream<Arguments> preview() {
        String a199 = "a".repeat(199);
        String emoji = "😀"; // one code point, two chars
        return Stream.of(
            // PLAIN / null: exactly the old template logic (char-based cut, markup kept).
            arguments(null, "**x**", "**x**"),
            arguments(ContentFormat.PLAIN, "a".repeat(200), "a".repeat(200)),
            arguments(ContentFormat.PLAIN, "a".repeat(201), "a".repeat(200) + "..."),
            arguments(null, null, ""),
            // MARKDOWN: visible text, whitespace collapsed, 200 code points.
            arguments(ContentFormat.MARKDOWN, "## Title\n\n**bold**  text\n\n- [ ] task", "Title bold text task"),
            arguments(ContentFormat.MARKDOWN, "| A | B |\n| --- | --- |\n| 1 | 2 |", "A B 1 2"),
            arguments(ContentFormat.MARKDOWN, "A\n\n\n\n&nbsp;\n\nB", "A B"),
            arguments(ContentFormat.MARKDOWN, "a".repeat(200), "a".repeat(200)),
            arguments(ContentFormat.MARKDOWN, "a".repeat(201), "a".repeat(200) + "..."),
            arguments(ContentFormat.MARKDOWN, a199 + emoji + "tail", a199 + emoji + "..."),
            arguments(ContentFormat.MARKDOWN, emoji.repeat(201), emoji.repeat(200) + "..."),
            arguments(ContentFormat.MARKDOWN, "**" + "b".repeat(250) + "**", "b".repeat(200) + "..."),
            arguments(ContentFormat.MARKDOWN, a199 + " b", a199 + "..."),
            arguments(ContentFormat.MARKDOWN, a199 + "b   \n\n", a199 + "b"),
            arguments(ContentFormat.MARKDOWN, "&nbsp; lead  and\ttabs", "lead and tabs"),
            arguments(ContentFormat.MARKDOWN, "", "")
        );
    }

    @ParameterizedTest
    @MethodSource
    void preview(ContentFormat format, String content, String expected) {
        assertEquals(expected, service.preview(post(format, content)));
    }

    static Stream<Arguments> search() {
        String markdown = "Some **bold** text, a [link label](https://secret.example.com/path), "
            + "partly hi==ghli==ghted, `code` and <b>raw</b>.\n\n| Cell |\n| --- |\n| Ação |";
        return Stream.of(
            arguments(ContentFormat.MARKDOWN, markdown, "bold text", true),
            arguments(ContentFormat.MARKDOWN, markdown, "BOLD", true),
            arguments(ContentFormat.MARKDOWN, markdown, "link label", true),
            arguments(ContentFormat.MARKDOWN, markdown, "highlighted", true),
            arguments(ContentFormat.MARKDOWN, markdown, "code", true),
            arguments(ContentFormat.MARKDOWN, markdown, "<b>raw</b>", true),
            arguments(ContentFormat.MARKDOWN, markdown, "ação", true),
            arguments(ContentFormat.MARKDOWN, markdown, "ação", true),
            arguments(ContentFormat.MARKDOWN, markdown, "weekend", true),
            arguments(ContentFormat.MARKDOWN, markdown, "2024-03", true),
            arguments(ContentFormat.MARKDOWN, markdown, "", true),
            arguments(ContentFormat.MARKDOWN, markdown, null, true),
            arguments(ContentFormat.MARKDOWN, markdown, "**bold**", false),
            arguments(ContentFormat.MARKDOWN, markdown, "secret.example", false),
            arguments(ContentFormat.MARKDOWN, markdown, "==ghli==", false),
            arguments(ContentFormat.MARKDOWN, markdown, "| Cell", false),
            arguments(ContentFormat.MARKDOWN, markdown, "nothing like this", false),
            // PLAIN: unchanged, so markup characters are ordinary text.
            arguments(ContentFormat.PLAIN, "Some **bold** text", "**bold**", true),
            arguments(null, "Some **bold** text", "BOLD", true),
            arguments(null, "Some **bold** text", "missing", false)
        );
    }

    @ParameterizedTest
    @MethodSource
    void search(ContentFormat format, String content, String search, boolean expected) {
        assertEquals(expected, service.matches(post(format, content), search));
    }

    @Test
    void cachedTextFollowsEdits() {
        Post post = post(ContentFormat.MARKDOWN, "**first** version");
        post.setId(7L);
        assertEquals("first version", service.preview(post));
        assertEquals("first version", service.preview(post));

        post.setContent("**second** version");
        assertEquals("second version", service.preview(post));
        assertEquals(true, service.matches(post, "second"));
        assertEquals(false, service.matches(post, "first"));
    }

    @Test
    void renderedHtmlIsSanitised() {
        Post post = post(ContentFormat.MARKDOWN, "# T\n\n[x](/delete/1) <script>alert(1)</script>");
        assertEquals("<h2>T</h2>\n<p>x &lt;script&gt;alert(1)&lt;/script&gt;</p>\n", service.renderedHtml(post));
    }

    @Test
    void missingFieldsNeverMatchAndNeverFail() {
        for (ContentFormat format : new ContentFormat[] {null, ContentFormat.PLAIN, ContentFormat.MARKDOWN}) {
            Post empty = new Post(null, null, null);
            empty.setContentFormat(format);
            assertFalse(service.matches(empty, "x"), "format " + format);
            assertFalse(service.matches(empty, "null"), "format " + format);
        }
    }
}
