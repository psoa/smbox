package br.com.psoa.smbox.content;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class MarkdownServiceTest {

    private final MarkdownService service = new MarkdownService();

    private String render(String markdown) {
        return service.render(markdown).replace("\n", "");
    }

    static Stream<Arguments> rendering() {
        return Stream.of(
            arguments("**b** *i* ~~s~~ `c`", "<p><strong>b</strong> <em>i</em> <del>s</del> <code>c</code></p>"),
            arguments("single ~tilde~ stays", "<p>single ~tilde~ stays</p>"),
            arguments("## Two\n### Three", "<h2>Two</h2><h3>Three</h3>"),
            arguments("# One", "<h2>One</h2>"),
            arguments("One\n===", "<h2>One</h2>"),
            arguments("> quote", "<blockquote><p>quote</p></blockquote>"),
            arguments("- a\n- b", "<ul><li>a</li><li>b</li></ul>"),
            arguments("3. three\n4. four", "<ol start=\"3\"><li>three</li><li>four</li></ol>"),
            arguments("```js\nx<1\n```", "<pre><code class=\"language-js\">x&lt;1</code></pre>"),
            arguments("a\\\nb", "<p>a<br />b</p>"),
            arguments("---", "<hr />"),
            arguments("[l](https://e.com)", "<p><a rel=\"noopener noreferrer\" href=\"https://e.com\">l</a></p>"),
            arguments("bare https://bare.link stays text", "<p>bare https://bare.link stays text</p>"),
            arguments("- [ ] open\n- [x] done",
                "<ul class=\"task-list\">"
                    + "<li class=\"task-item\"><span class=\"task-box\" role=\"checkbox\" aria-checked=\"false\" aria-disabled=\"true\"></span>open</li>"
                    + "<li class=\"task-item task-done\"><span class=\"task-box\" role=\"checkbox\" aria-checked=\"true\" aria-disabled=\"true\"></span>done</li>"
                    + "</ul>"),
            arguments("- [ ] \n- [x]",
                "<ul class=\"task-list\">"
                    + "<li class=\"task-item\"><span class=\"task-box\" role=\"checkbox\" aria-checked=\"false\" aria-disabled=\"true\"></span></li>"
                    + "<li class=\"task-item task-done\"><span class=\"task-box\" role=\"checkbox\" aria-checked=\"true\" aria-disabled=\"true\"></span></li>"
                    + "</ul>"),
            arguments("- [link]", "<ul><li>[link]</li></ul>"),
            arguments("| A | B |\n|:--|--:|\n| 1 | 2 |",
                "<table><thead><tr><th align=\"left\">A</th><th align=\"right\">B</th></tr></thead>"
                    + "<tbody><tr><td align=\"left\">1</td><td align=\"right\">2</td></tr></tbody></table>"),
            arguments("| Only header |\n| --- |",
                "<table><thead><tr><th>Only header</th></tr></thead></table>"),
            arguments("Raw <b>html</b>", "<p>Raw &lt;b&gt;html&lt;/b&gt;</p>"),
            arguments("<div>block</div>", "<p>&lt;div&gt;block&lt;/div&gt;</p>"),
            arguments("![alt *text*](https://x/y.png)", "<p>alt text</p>")
        );
    }

    @ParameterizedTest
    @MethodSource
    void rendering(String markdown, String expectedHtml) {
        assertEquals(expectedHtml, render(markdown));
    }

    // '=' is encoded as &#61; by the sanitiser.
    static Stream<Arguments> highlight() {
        return Stream.of(
            arguments("==hl==", "<p><mark>hl</mark></p>"),
            arguments("==a== ==b==", "<p><mark>a</mark> <mark>b</mark></p>"),
            arguments("Partly hi==ghli==ghted", "<p>Partly hi<mark>ghli</mark>ghted</p>"),
            arguments("==**bold** in==", "<p><mark><strong>bold</strong> in</mark></p>"),
            arguments("a == b == c", "<p>a &#61;&#61; b &#61;&#61; c</p>"),
            arguments("===three===", "<p>&#61;&#61;&#61;three&#61;&#61;&#61;</p>"),
            arguments("==open only", "<p>&#61;&#61;open only</p>"),
            arguments("====", "<p>&#61;&#61;&#61;&#61;</p>"),
            arguments("\\=\\=escaped\\=\\=", "<p>&#61;&#61;escaped&#61;&#61;</p>"),
            arguments("`==code==`", "<p><code>&#61;&#61;code&#61;&#61;</code></p>"),
            arguments("=single=", "<p>&#61;single&#61;</p>")
        );
    }

    @ParameterizedTest
    @MethodSource
    void highlight(String markdown, String expectedHtml) {
        assertEquals(expectedHtml, render(markdown));
    }

    static Stream<String> xss() {
        return Stream.of(
            "<script>alert(1)</script>",
            "x <script>alert(1)</script> y",
            "<img src=x onerror=alert(1)>",
            "![a](javascript:alert(1))",
            "![a](https://evil/x.png)",
            "[relative](/delete/1)",
            "[relative2](delete/1)",
            "[proto-relative](//evil.com/x)",
            "[js](javascript:alert(1))",
            "[js-case](JaVaScRiPt:alert(1))",
            "[js-entity](&#106;avascript:alert(1))",
            "[data](data:text/html;base64,PHNjcmlwdD5hbGVydCgxKTwvc2NyaXB0Pg==)",
            "[vb](vbscript:msgbox(1))",
            "[file](file:///etc/passwd)",
            "<a href=\"javascript:alert(1)\">x</a>",
            "<iframe src=\"https://evil\"></iframe>",
            "<style>body{display:none}</style>",
            "<div style=\"position:fixed\" onclick=\"alert(1)\">x</div>",
            "[t](https://ok.com \"title\" onmouseover=\"alert(1)\")",
            "<https://ok.com/\"onmouseover=\"alert(1)>",
            "<svg onload=alert(1)>",
            "```html\n<script>alert(1)</script>\n```",
            "[x](https://ok.com\"onclick=\"alert(1))",
            "<form action=\"/delete/1\"><button>go</button></form>"
        );
    }

    @ParameterizedTest
    @MethodSource
    void xss(String markdown) {
        String html = service.render(markdown).toLowerCase(Locale.ROOT);
        // Escaped raw HTML is text (&lt;...), so only real tags are inspected.
        Matcher tag = Pattern.compile("<(/?)([a-z0-9]+)([^>]*)>").matcher(html);
        while (tag.find()) {
            assertTrue(ALLOWED_TAGS.contains(tag.group(2)), () -> "tag " + tag.group(2) + " in " + html);
            Matcher attr = Pattern.compile("([a-z-]+)=\"([^\"]*)\"").matcher(tag.group(3));
            while (attr.find()) {
                String name = attr.group(1);
                assertTrue(ALLOWED_ATTRIBUTES.contains(name), () -> "attribute " + name + " in " + html);
                if (name.equals("href")) {
                    assertTrue(attr.group(2).matches("^(https?:|mailto:).*"), html);
                }
            }
        }
        assertFalse(html.contains("<script"), html);
    }

    private static final java.util.Set<String> ALLOWED_TAGS = java.util.Set.of("p", "br", "hr", "h2", "h3", "h4",
        "h5", "h6", "strong", "em", "del", "s", "mark", "code", "pre", "blockquote", "ul", "ol", "li", "table",
        "thead", "tbody", "tr", "th", "td", "a", "span");
    private static final java.util.Set<String> ALLOWED_ATTRIBUTES = java.util.Set.of("href", "rel", "align",
        "start", "class", "role", "aria-checked", "aria-disabled");

    @Test
    void escapedRawHtmlIsShownAsText() {
        assertEquals("<p>&lt;img src&#61;x onerror&#61;alert(1)&gt;</p>", render("<img src=x onerror=alert(1)>"));
    }

    @Test
    void refusedLinksKeepOnlyTheirText() {
        assertEquals("<p>relative</p>", render("[relative](/delete/1)"));
        assertEquals("<p>js</p>", render("[js](javascript:alert(1))"));
    }

    // Empty-paragraph encoding written by the editor (design §2.7.3).
    static Stream<Arguments> emptyParagraphs() {
        return Stream.of(
            // k blank lines -> floor((k - 1) / 2) empty paragraphs, as TipTap reads them.
            arguments("A\n\nB", 0),
            arguments("A\n\n\nB", 0),
            arguments("A\n\n\n\nB", 1),
            arguments("A\n\n\n\n\nB", 1),
            arguments("A\n\n\n\n\n\nB", 2),
            arguments("A\n\n\n\n\n\n\n\nB", 3),
            arguments("A\n\n\n\n&nbsp;\n\nB", 2),
            arguments("A\n\n\n\n&nbsp;\n\n&nbsp;\n\nB", 3),
            arguments("A\r\n\r\n\r\n\r\n&nbsp;\r\n\r\nB", 2),
            arguments("A\n\n \n\n \n\nB", 2),
            arguments("A\n\n&nbsp;\n\nB", 1),
            arguments("- item\n\n\n\nB", 1),
            arguments("## H\n\n\n\n&nbsp;\n\n| a |\n| --- |", 2),
            arguments("A\n\n&nbsp; text\n\nB", 0)
        );
    }

    @ParameterizedTest
    @MethodSource
    void emptyParagraphs(String markdown, int expected) {
        String html = render(markdown);
        assertEquals(expected, countOf(html, "<p></p>"), html);
        // Each empty paragraph adds one extra line end to the visible text (overlapping count).
        assertEquals(expected, countOf(VisibleTextExtractor.extract(service.parse(markdown)), "\n\n"), markdown);
    }

    private static int countOf(String haystack, String needle) {
        int count = 0;
        for (int i = haystack.indexOf(needle); i >= 0; i = haystack.indexOf(needle, i + 1)) {
            count++;
        }
        return count;
    }
}
