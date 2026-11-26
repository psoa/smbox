package br.com.psoa.smbox.content;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * Design §2.7.1: the Markdown the editor writes for literal text (captured by the frontend test
 * src/main/frontend/test/alignment.test.js into editor-fixtures/escaping.json) must read back on
 * the server as exactly that text, with no formatting. Both parsers then agree.
 */
class EditorEscapingCrossParserTest {

    private final MarkdownService service = new MarkdownService();

    static Stream<Arguments> fixtures() throws IOException {
        try (InputStream in = EditorEscapingCrossParserTest.class.getResourceAsStream("/editor-fixtures/escaping.json")) {
            JsonNode root = new ObjectMapper().readTree(in);
            List<Arguments> fixtures = new ArrayList<>();
            for (JsonNode fixture : root) {
                List<String> lines = new ArrayList<>();
                fixture.get("lines").forEach(line -> lines.add(line.asText()));
                fixtures.add(arguments(String.join("\n", lines), fixture.get("markdown").asText()));
            }
            return fixtures.stream();
        }
    }

    @Test
    void fixturesArePresent() throws IOException {
        assertTrue(fixtures().count() >= 20);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fixtures")
    void serverReadsTheEditorsMarkdownAsTheSameLiteralText(String text, String markdown) {
        var document = service.parse(markdown);
        assertEquals(text + "\n", VisibleTextExtractor.extract(document), markdown);

        String html = service.render(document);
        assertEquals("", html.replaceAll("</?p>|<br />|\\s", "").replaceAll("[^<]", ""),
            "only a paragraph and line breaks expected: " + html);
    }
}
