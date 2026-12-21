package br.com.psoa.smbox;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.util.FileSystemUtils;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

import br.com.psoa.smbox.content.PostTextService;
import br.com.psoa.smbox.model.Category;
import br.com.psoa.smbox.model.ContentFormat;
import br.com.psoa.smbox.model.Post;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Write side (design step 6): forms always save MARKDOWN, legacy posts convert lazily on
 * edit, blank content/title is rejected, and the {@code /api} format contract. Uses a temp
 * {@code user.home} and DB; the language is set with {@code ?lang=} on every request.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext
class PostWriteSideIT {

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

    private static final String LEGACY = "Ideas for the weekend:\n"
        + "- buy *paint* (2 cans)\n"
        + "# not a heading\n"
        + "1. Total: 50% of budget_2024 <b>x</b> ==no==\n"
        + "\n\n\n"
        + "    indented line\n"
        + "\tTabbed line with \\ backslash\n"
        + "Second paragraph & more";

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

    @Autowired
    private PostTextService postTextService;

    @AfterAll
    static void restoreHome() {
        System.setProperty("user.home", PREVIOUS_HOME);
        FileSystemUtils.deleteRecursively(TEMP_HOME.toFile());
    }

    @Test
    void legacyEditFormShowsTheEscapedConversion() throws Exception {
        Post post = legacyPost(null, LEGACY);

        String textarea = textarea(page(get("/edit/" + post.getId())));
        assertTrue(textarea.contains("\\- buy \\*paint\\* \\(2 cans\\)\\\n"), textarea);
        assertTrue(textarea.contains("\\# not a heading"), textarea);
        assertTrue(textarea.contains("\\<b\\>x\\</b\\> \\=\\=no\\=\\="), textarea);
        assertTrue(textarea.contains("    indented line"), textarea);
        assertFalse(textarea.contains("&nbsp;indented"), textarea);
    }

    @Test
    void openingTheEditFormDoesNotConvertThePost() throws Exception {
        Post legacyNull = legacyPost(null, LEGACY);
        Post legacyPlain = legacyPost(ContentFormat.PLAIN, LEGACY);

        page(get("/edit/" + legacyNull.getId()));
        page(get("/edit/" + legacyPlain.getId()));
        page(get("/" + legacyNull.getId()));

        Post reloadedNull = postRepository.findById(legacyNull.getId()).orElseThrow();
        assertNull(reloadedNull.getContentFormat());
        assertEquals(LEGACY, reloadedNull.getContent());
        Post reloadedPlain = postRepository.findById(legacyPlain.getId()).orElseThrow();
        assertEquals(ContentFormat.PLAIN, reloadedPlain.getContentFormat());
        assertEquals(LEGACY, reloadedPlain.getContent());
    }

    @Test
    void savingTheEditFormTurnsALegacyPostIntoMarkdownKeepingItsText() throws Exception {
        Post post = legacyPost(null, LEGACY);
        String editorMarkdown = textarea(page(get("/edit/" + post.getId())));

        mockMvc.perform(form(post("/edit"), post, editorMarkdown).param("id", post.getId().toString()))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/" + post.getId()));

        Post saved = postRepository.findById(post.getId()).orElseThrow();
        assertEquals(ContentFormat.MARKDOWN, saved.getContentFormat());
        assertEquals(editorMarkdown, saved.getContent());
        // Accepted difference: whitespace (runs, indentation as U+00A0, blank lines) may change.
        assertEquals(collapseWhitespace(LEGACY), collapseWhitespace(postTextService.visibleText(saved)));
        String block = HtmlUtils.htmlUnescape(page(get("/" + post.getId())));
        assertTrue(block.contains("- buy *paint* (2 cans)"), "markup-looking text stays literal");
    }

    @Test
    void aPostedContentFormatIsIgnored() throws Exception {
        Post post = legacyPost(null, "plain words");
        mockMvc.perform(form(post("/edit"), post, "now **bold**")
                .param("id", post.getId().toString())
                .param("contentFormat", "PLAIN"))
            .andExpect(status().is3xxRedirection());
        assertEquals(ContentFormat.MARKDOWN, postRepository.findById(post.getId()).orElseThrow().getContentFormat());

        String subject = "Added with PLAIN " + UUID.randomUUID();
        mockMvc.perform(post("/add").param("date", "2024-05-01").param("subject", subject)
                .param("content", "x").param("contentFormat", "PLAIN"))
            .andExpect(status().is3xxRedirection());
        assertEquals(ContentFormat.MARKDOWN, bySubject(subject).getContentFormat());
    }

    @Test
    void addCreatesAMarkdownPostWithItsCategories() throws Exception {
        Category category = categoryRepository.save(new Category("Cat " + UUID.randomUUID(), ""));
        String subject = "Added " + UUID.randomUUID();

        String location = mockMvc.perform(post("/add").param("date", "2024-05-01").param("subject", subject)
                .param("content", "## Heading\n\n- [ ] task").param("categoryIds", category.getId().toString()))
            .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();

        Post saved = bySubject(subject);
        assertEquals("/" + saved.getId(), location);
        assertEquals(ContentFormat.MARKDOWN, saved.getContentFormat());
        assertEquals("## Heading\n\n- [ ] task", saved.getContent());
        assertTrue(page(get("/" + saved.getId())).contains("<h2>Heading</h2>"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "'';                         en; Please write something before saving.",
        "'   ';                      pt; Escreva algo antes de salvar.",
        "'**  **';                   en; Please write something before saving.",
        "'**  **';                   pt; Escreva algo antes de salvar.",
        "'- [ ] ';                   en; Please write something before saving.",
        "'- [ ] \n- [x] ';           pt; Escreva algo antes de salvar.",
        "'| |\n| --- |\n| |';        en; Please write something before saving.",
        "'| |\n| --- |\n| |';        pt; Escreva algo antes de salvar.",
        "'&nbsp;\n\n---';            en; Please write something before saving."
    })
    void blankContentIsRejectedOnAddAndEdit(String content, String lang, String message) throws Exception {
        Category category = categoryRepository.save(new Category("Kept " + UUID.randomUUID(), ""));
        String subject = "Blank content " + UUID.randomUUID();
        long before = postRepository.count();

        String addPage = page(post("/add").param("lang", lang).param("date", "2024-05-01")
            .param("subject", subject).param("content", content)
            .param("categoryIds", category.getId().toString()));
        assertErrorPage(addPage, message, category, subject);
        assertEquals(before, postRepository.count(), "nothing saved");

        Post existing = legacyPost(null, "original text");
        String editPage = page(post("/edit").param("lang", lang).param("id", existing.getId().toString())
            .param("date", "2024-05-01").param("subject", subject).param("content", content)
            .param("categoryIds", category.getId().toString()));
        assertErrorPage(editPage, message, category, subject);
        Post unchanged = postRepository.findById(existing.getId()).orElseThrow();
        assertEquals("original text", unchanged.getContent());
        assertNull(unchanged.getContentFormat());
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "'';    en; Please give your post a title.",
        "'   '; pt; Dê um título ao seu post."
    })
    void blankTitleIsRejectedAndTypedContentIsKept(String subject, String lang, String message) throws Exception {
        Category category = categoryRepository.save(new Category("Kept " + UUID.randomUUID(), ""));
        String typed = "typed **content** " + UUID.randomUUID();

        for (MockHttpServletRequestBuilder request : new MockHttpServletRequestBuilder[] {
                post("/add"),
                post("/edit").param("id", legacyPost(null, "original").getId().toString())}) {
            String html = page(request.param("lang", lang).param("date", "2024-05-01").param("subject", subject)
                .param("content", typed).param("categoryIds", category.getId().toString()));
            assertTrue(html.contains(message), html);
            assertTrue(html.contains("<html lang=\"" + lang + "\""), "localised page");
            assertTrue(HtmlUtils.htmlUnescape(textarea(html)).contains(typed), "typed content kept");
            assertTrue(html.contains(category.getName()), "categories listed");
            assertTrue(checkedCategory(html, category), "category selection kept");
        }
    }

    @Test
    void restPostWithoutFormatStaysPlain() throws Exception {
        String subject = "REST plain " + UUID.randomUUID();
        mockMvc.perform(post("/api").contentType(MediaType.APPLICATION_JSON)
                .content("{\"date\":\"2024-05-01\",\"subject\":\"" + subject + "\",\"content\":\"**not bold**\"}"))
            .andExpect(status().isCreated());

        Post saved = bySubject(subject);
        assertFalse(saved.isMarkdown());
        String html = page(get("/" + saved.getId()));
        assertTrue(html.contains("class=\"prose-content"), "rendered as plain text");
        assertTrue(html.contains("**not bold**"), html);
    }

    @Test
    void restMarkdownPostIsRenderedEscaped() throws Exception {
        String subject = "REST markdown " + UUID.randomUUID();
        mockMvc.perform(post("/api").contentType(MediaType.APPLICATION_JSON)
                .content("{\"date\":\"2024-05-01\",\"subject\":\"" + subject + "\",\"contentFormat\":\"MARKDOWN\","
                    + "\"content\":\"**bold** <script>alert(1)</script> [x](/delete/1)\"}"))
            .andExpect(status().isCreated());

        Post saved = bySubject(subject);
        assertEquals(ContentFormat.MARKDOWN, saved.getContentFormat());
        String html = page(get("/" + saved.getId()));
        String block = html.substring(html.indexOf("<div class=\"md-content"));
        block = block.substring(0, block.indexOf("</div>"));
        assertTrue(block.contains("<strong>bold</strong>"), block);
        assertTrue(block.contains("&lt;script&gt;alert(1)&lt;/script&gt;"), block);
        assertFalse(block.toLowerCase(Locale.ROOT).contains("<script"), block);
        assertFalse(block.contains("href=\"/delete"), block);
    }

    @Test
    void restRejectsAnInvalidFormat() throws Exception {
        long before = postRepository.count();
        mockMvc.perform(post("/api").contentType(MediaType.APPLICATION_JSON)
                .content("{\"date\":\"2024-05-01\",\"subject\":\"bad\",\"contentFormat\":\"HTML\",\"content\":\"x\"}"))
            .andExpect(status().isBadRequest());
        assertEquals(before, postRepository.count());
    }

    private void assertErrorPage(String html, String message, Category category, String subject) {
        assertTrue(html.contains(message), () -> "missing '" + message + "' in:\n" + html);
        assertTrue(html.contains(category.getName()), "categories listed");
        assertTrue(checkedCategory(html, category), "category selection kept");
        assertTrue(html.contains("value=\"" + subject + "\""), "typed title kept");
    }

    private static boolean checkedCategory(String html, Category category) {
        int at = html.indexOf("id=\"category-" + category.getId() + "\"");
        return at >= 0 && html.substring(at, html.indexOf('>', at)).contains("checked=\"checked\"");
    }

    private Post legacyPost(ContentFormat format, String content) {
        Post post = new Post("2024-03-15", "Legacy " + UUID.randomUUID(), content);
        post.setContentFormat(format);
        return postRepository.save(post);
    }

    private Post bySubject(String subject) {
        return postRepository.findAll().stream().filter(p -> subject.equals(p.getSubject())).findFirst().orElseThrow();
    }

    private static MockHttpServletRequestBuilder form(MockHttpServletRequestBuilder request, Post post, String content) {
        return request.param("lang", "en").param("date", post.getDate()).param("subject", post.getSubject())
            .param("content", content);
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    }

    // Raw textarea text, HTML-unescaped. A single LF right after <textarea> is dropped by browsers.
    private static String textarea(String html) {
        int open = html.indexOf('>', html.indexOf("<textarea")) + 1;
        String text = HtmlUtils.htmlUnescape(html.substring(open, html.indexOf("</textarea>", open)));
        return text.startsWith("\n") ? text.substring(1) : text;
    }

    private static String collapseWhitespace(String text) {
        return text.replace(' ', ' ').replaceAll("\\s+", " ").strip();
    }
}
