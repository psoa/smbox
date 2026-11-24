package br.com.psoa.smbox;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.FileSystemUtils;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import br.com.psoa.smbox.model.Category;
import br.com.psoa.smbox.model.ContentFormat;
import br.com.psoa.smbox.model.Post;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Read side of Markdown posts (design step 5), against a temp {@code user.home} and DB.
 * Legacy posts must render byte-identically to the snapshots captured before step 5.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext
class PostReadSideIT {

    private static final String PREVIOUS_HOME = System.getProperty("user.home");
    private static final Path TEMP_HOME;

    // Runs at class load, before Spring resolves ${user.home} or anything touches SmboxPaths.
    static {
        try {
            TEMP_HOME = Files.createTempDirectory("smbox-it-home");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        System.setProperty("user.home", TEMP_HOME.toString());
        SmboxPaths.ensureDirectories();
    }

    private static final String MARKDOWN = String.join("\n",
        "# Big title",
        "",
        "Some **bold** words, ==highlighted== text and a [docs link](https://example.com/docs).",
        "Mail [me](mailto:me@example.com).",
        "",
        "| Name | Value |",
        "| --- | --- |",
        "| alpha | beta |",
        "",
        "- [ ] open task",
        "- [x] done task",
        "",
        "",
        "<script>alert(1)</script>",
        "",
        "See ![picture alt](https://evil.example/x.png) and [relative](/delete/1).");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", SmboxPaths::jdbcUrl);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @AfterAll
    static void restoreHome() {
        System.setProperty("user.home", PREVIOUS_HOME);
        FileSystemUtils.deleteRecursively(TEMP_HOME.toFile());
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "plain"})
    void legacyPostsRenderByteIdenticalToTheSnapshots(String name) throws Exception {
        Post post = new Post("2024-03-15", LegacySnapshots.subject(name), LegacySnapshots.CONTENT);
        post.setContentFormat(name.equals("plain") ? ContentFormat.PLAIN : null);
        post = postRepository.save(post);

        assertEquals(snapshot("legacy-show-" + name + ".html"),
            LegacySnapshots.showBlock(page("/" + post.getId()), post.getId()));
        assertEquals(snapshot("legacy-list-" + name + ".html"),
            LegacySnapshots.listItem(page("/posts"), LegacySnapshots.subject(name), post.getId()));
    }

    @Test
    void markdownPostRendersFormattingAndNothingUnsafe() throws Exception {
        Post post = markdownPost("Markdown show", MARKDOWN);
        String block = markdownBlock(page("/" + post.getId()));

        assertTrue(block.contains("<h2>Big title</h2>"), block);
        assertTrue(block.contains("<strong>bold</strong>"), block);
        assertTrue(block.contains("<mark>highlighted</mark>"), block);
        assertTrue(block.contains("<thead><tr><th>Name</th><th>Value</th></tr></thead>"), block);
        assertTrue(block.contains("<span class=\"task-box\" role=\"checkbox\" aria-checked=\"false\" aria-disabled=\"true\"></span>"), block);
        assertTrue(block.contains("<li class=\"task-item task-done\">"), block);
        assertTrue(block.contains("<a rel=\"noopener noreferrer\" href=\"https://example.com/docs\">docs link</a>"), block);
        // The sanitiser writes '@' as &#64; inside attributes.
        assertTrue(block.contains("href=\"mailto:me&#64;example.com\""), block);

        String lower = block.toLowerCase(Locale.ROOT);
        assertFalse(lower.contains("<script"), block);
        assertFalse(lower.contains("<img"), block);
        assertFalse(lower.contains("href=\"/"), block);
        assertTrue(HtmlUtils.htmlUnescape(block).contains("<script>alert(1)</script>"), "raw HTML shown as text");
        assertTrue(block.contains("<p>See picture alt and relative.</p>"), block);
    }

    @Test
    void markdownListPreviewShowsVisibleTextOnly() throws Exception {
        String subject = "Markdown preview " + UUID.randomUUID();
        markdownPost(subject, MARKDOWN);

        String preview = previewOf(page("/posts"), subject);
        assertTrue(preview.startsWith("Big title Some bold words, highlighted text and a docs link."), preview);
        assertTrue(preview.contains("Name Value alpha beta open task done task <script>alert(1)</script> See picture alt and relative."),
            preview);
        for (String marker : new String[] {"#", "**", "==", "|", "[ ]", "[x]", "](", "https://", "/delete"}) {
            assertFalse(preview.contains(marker), () -> marker + " in preview: " + preview);
        }
    }

    @Test
    void searchMatchesVisibleTextButNotMarkup() throws Exception {
        // The subject is searched too, so it must not contain any of the "miss" words.
        String subject = "Search subject " + UUID.randomUUID();
        markdownPost(subject, MARKDOWN);

        for (String hit : new String[] {"bold words", "HIGHLIGHTED", "docs link", "alpha beta", "open task"}) {
            assertTrue(page("/posts?search=" + hit).contains(subject), "should match: " + hit);
        }
        for (String miss : new String[] {"strong", "href", "mark", "table", "**bold**", "example.com/docs"}) {
            assertFalse(page("/posts?search=" + miss).contains(subject), "should not match: " + miss);
        }
    }

    @Test
    void categoryFilterCombinesWithSearch() throws Exception {
        String word = "zebra" + UUID.randomUUID().toString().substring(0, 8);
        Category category = categoryRepository.save(new Category("Animals " + word, ""));

        Post inCategory = markdownPost("In category " + word, "A **" + word + "** here");
        inCategory.setCategories(Set.of(category));
        postRepository.save(inCategory);
        markdownPost("Outside category " + word, "Another " + word);
        Post otherInCategory = markdownPost("No word " + word.toUpperCase(Locale.ROOT).replace('Z', 'Q'), "nothing");
        otherInCategory.setCategories(Set.of(category));
        postRepository.save(otherInCategory);

        String html = page("/posts?category=" + category.getId() + "&search=" + word);
        assertTrue(html.contains("In category " + word), html);
        assertFalse(html.contains("Outside category " + word), html);
        assertFalse(html.contains("No word "), html);
        assertTrue(html.matches("(?s).*<span>1</span>\\s*<span>post</span>.*"), "count shows 1 post");

        String searchOnly = page("/posts?search=" + word);
        assertTrue(searchOnly.contains("In category " + word) && searchOnly.contains("Outside category " + word));
    }

    private Post markdownPost(String subject, String content) {
        Post post = new Post("2024-05-01", subject, content);
        post.setContentFormat(ContentFormat.MARKDOWN);
        return postRepository.save(post);
    }

    private String page(String url) throws Exception {
        return mockMvc.perform(get(url)).andExpect(status().isOk()).andReturn().getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    }

    // The sanitiser allows no <div>, so the first </div> closes the block.
    private static String markdownBlock(String html) {
        int start = html.indexOf("<div class=\"md-content");
        assertTrue(start >= 0, html);
        assertFalse(html.contains("class=\"prose-content"), "a Markdown post must not use the plain block");
        return html.substring(start, html.indexOf("</div>", start));
    }

    private static String previewOf(String html, String subject) {
        String article = LegacySnapshots.listItem(html, subject, -1L);
        String marker = "<div class=\"mt-3 text-sm leading-relaxed text-gray-600\">";
        int start = article.indexOf("<span>", article.indexOf(marker)) + "<span>".length();
        return HtmlUtils.htmlUnescape(article.substring(start, article.indexOf("</span>", start)));
    }

    private static String snapshot(String name) throws IOException {
        try (InputStream in = PostReadSideIT.class.getResourceAsStream("/snapshots/" + name)) {
            if (in == null) {
                throw new IllegalStateException("Missing snapshot " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
