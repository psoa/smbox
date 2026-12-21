package br.com.psoa.smbox;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.util.FileSystemUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import br.com.psoa.smbox.model.Category;
import br.com.psoa.smbox.model.Post;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The EN/PT links keep the current page and the list filter (feature keep-list-filter).
 * Temp {@code user.home} and DB. The language choice is persisted, so it is reset after each test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext
class LanguageSwitchLinksIT {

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

    @AfterEach
    void backToEnglish() throws Exception {
        mockMvc.perform(get("/posts?lang=en")).andExpect(status().isOk());
    }

    @AfterAll
    static void restoreHome() {
        System.setProperty("user.home", PREVIOUS_HOME);
        FileSystemUtils.deleteRecursively(TEMP_HOME.toFile());
    }

    enum Variant {
        SEARCH, CATEGORY, BOTH;

        String query(Fixture f) {
            return switch (this) {
                case SEARCH -> "search=" + f.word();
                case CATEGORY -> "category=" + f.category().getId();
                case BOTH -> "search=" + f.word() + "&category=" + f.category().getId();
            };
        }
    }

    record Fixture(String word, Category category, Post post) {}

    private Fixture fixture() {
        String word = "w" + UUID.randomUUID().toString().replace("-", "");
        Category category = categoryRepository.save(new Category("Cat " + word, ""));
        return new Fixture(word, category, postIn(category, "Match " + word));
    }

    private Post postIn(Category category, String subject) {
        Post post = new Post("2024-05-01", subject, "Some content");
        post.setCategories(Set.of(category));
        return postRepository.save(post);
    }

    // --- criteria 12, 13, 18 ---

    @ParameterizedTest
    @EnumSource(Variant.class)
    void filteredListSwitchesInPlace(Variant variant) throws Exception {
        Fixture f = fixture();
        String query = variant.query(f);
        String english = page("/posts?" + query);
        assertTrue(english.contains("<html lang=\"en\""));

        String pt = HtmlLinks.langHref(english, "pt");
        assertEquals("/posts?" + query + "&lang=pt", pt);
        assertEquals("/posts?" + query + "&lang=en", HtmlLinks.langHref(english, "en"));

        String portuguese = page(pt);
        assertTrue(portuguese.contains("<html lang=\"pt\""));
        assertEquals(HtmlLinks.rows(english), HtmlLinks.rows(portuguese));
        assertEquals(List.of("/" + f.post().getId() + "?" + query), HtmlLinks.rows(portuguese));
        boolean search = variant != Variant.CATEGORY;
        boolean category = variant != Variant.SEARCH;
        assertEquals(search ? f.word() : "", HtmlLinks.searchBoxValue(portuguese));
        assertEquals(search, portuguese.matches("(?s).*Encontrado\\(s\\)\\s*</span>\\s*<strong[^>]*>1</strong>.*"),
            "result count line");
        assertEquals(category ? f.category().getName() : "Todos os Posts", HtmlLinks.listHeading(portuguese));
        assertEquals(List.of(category ? f.category().getId().toString() : "all"),
            HtmlLinks.currentFolders(HtmlLinks.pane(portuguese, "folders")), "highlight");
        // The new page's own links drop the old lang.
        assertEquals("/posts?" + query + "&lang=en", HtmlLinks.langHref(portuguese, "en"));
    }

    @ParameterizedTest
    @EnumSource(Variant.class)
    void postAndEditPagesSwitchInPlace(Variant variant) throws Exception {
        Fixture f = fixture();
        long id = f.post().getId();
        String query = variant.query(f);

        String pt = HtmlLinks.langHref(page("/" + id + "?" + query), "pt");
        assertEquals("/" + id + "?" + query + "&lang=pt", pt);
        String show = page(pt);
        assertTrue(show.contains("<html lang=\"pt\""));
        assertTrue(show.contains(">" + f.post().getSubject() + "<"));
        assertTrue(show.contains("Voltar para posts"));
        assertEquals("/posts?" + query, HtmlLinks.action(show, "back"));
        assertEquals("/delete/" + id + "?" + query, HtmlLinks.deleteHref(show));

        String ptEdit = HtmlLinks.langHref(page("/edit/" + id + "?" + query), "pt");
        assertEquals("/edit/" + id + "?" + query + "&lang=pt", ptEdit);
        String form = page(ptEdit);
        assertTrue(form.contains("<html lang=\"pt\""));
        assertEquals("/" + id + "?" + query, HtmlLinks.action(form, "cancel"));
        assertEquals(variant != Variant.CATEGORY ? f.word() : null, HtmlLinks.hiddenValue(form, "search"));
        assertEquals(variant != Variant.SEARCH ? f.category().getId().toString() : null,
            HtmlLinks.hiddenValue(form, "category"));
    }

    // --- criterion 14 ---

    @ParameterizedTest
    @ValueSource(strings = {"/add", "/categories", "/categories/{id}", "/categories/add", "/categories/edit/{id}"})
    void otherGetPagesSwitchInPlace(String template) throws Exception {
        Fixture f = fixture();
        String path = template.replace("{id}", f.category().getId().toString());

        String pt = HtmlLinks.langHref(page(path), "pt");
        assertEquals(path + "?lang=pt", pt);
        String portuguese = page(pt);
        assertTrue(portuguese.contains("<html lang=\"pt\""));
        assertEquals(path + "?lang=en", HtmlLinks.langHref(portuguese, "en"));
    }

    @Test
    void rejectedPublishSwitchesToTheNewPostForm() throws Exception {
        String rejected = page(post("/add").param("date", "2024-05-01").param("subject", " ").param("content", "text")
            .param("search", "x").param("category", "3"));
        assertTrue(rejected.contains("data-field-error"));

        String pt = HtmlLinks.langHref(rejected, "pt");
        assertEquals("/add?search=x&category=3&lang=pt", pt);
        String form = page(pt);
        assertTrue(form.contains("<html lang=\"pt\""));
        assertEquals("x", HtmlLinks.hiddenValue(form, "search"));
    }

    // --- criterion 15 ---

    @Test
    void rejectedUpdateSwitchesToTheEditForm() throws Exception {
        Fixture f = fixture();
        long id = f.post().getId();
        String rejected = page(post("/edit").param("id", Long.toString(id)).param("date", "2024-05-01")
            .param("subject", " ").param("content", "Some content")
            .param("categoryIds", f.category().getId().toString())
            .param("search", f.word()).param("category", f.category().getId().toString()));
        assertTrue(rejected.contains("data-field-error"));

        String pt = HtmlLinks.langHref(rejected, "pt");
        assertEquals("/edit/" + id + "?search=" + f.word() + "&category=" + f.category().getId() + "&lang=pt", pt);
        String form = page(pt);
        assertTrue(form.contains("<html lang=\"pt\""));
        assertTrue(form.contains("value=\"" + f.post().getSubject() + "\""), "the saved title, not the rejected one");
        assertEquals(f.word(), HtmlLinks.hiddenValue(form, "search"));
        assertEquals(f.category().getId().toString(), HtmlLinks.hiddenValue(form, "category"));
    }

    // --- criteria 17, 19, 28 ---

    @Test
    void languageLinksCarryOnlyFilterAndLang() throws Exception {
        Fixture f = fixture();
        long categoryId = f.category().getId();
        String html = page("/posts?lang=pt&foo=bar&search=x&category=" + categoryId);

        assertEquals("/posts?search=x&category=" + categoryId + "&lang=en", HtmlLinks.langHref(html, "en"));
        assertEquals("/posts?search=x&category=" + categoryId + "&lang=pt", HtmlLinks.langHref(html, "pt"));

        String show = page("/" + f.post().getId() + "?lang=pt&foo=bar&category=abc");
        assertEquals("/" + f.post().getId() + "?lang=en", HtmlLinks.langHref(show, "en"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"R&D 100% #1", "ação + reação", "\"quoted\" it's a=b?c/d", " padded term "})
    void languageSwitchKeepsSpecialCharacters(String term) throws Exception {
        String word = "w" + UUID.randomUUID().toString().replace("-", "");
        Category category = categoryRepository.save(new Category("Cat " + word, ""));
        Post post = postIn(category, "a" + term + "b " + word);
        String english = page(get("/posts").param("search", term));

        String list = page(HtmlLinks.langHref(english, "pt"));
        assertTrue(list.contains("<html lang=\"pt\""));
        assertEquals(term, HtmlLinks.searchBoxValue(list));
        assertEquals(HtmlLinks.rows(english), HtmlLinks.rows(list));

        String show = page(HtmlLinks.langHref(page(get("/" + post.getId()).param("search", term)), "pt"));
        assertTrue(show.contains("<html lang=\"pt\""));
        String back = HtmlLinks.action(show, "back");
        assertEquals(term, HtmlLinks.searchBoxValue(page(back)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"//evil.example", "http://evil.example", "/delete/1"})
    void languageLinksStayInTheApp(String term) throws Exception {
        Fixture f = fixture();
        String query = "search=" + URLEncoder.encode(term, StandardCharsets.UTF_8);

        for (String path : new String[] {"/posts", "/" + f.post().getId(), "/edit/" + f.post().getId(), "/add",
                "/categories/" + f.category().getId()}) {
            String html = page(path + "?" + query);
            for (String lang : new String[] {"en", "pt"}) {
                String href = HtmlLinks.langHref(html, lang);
                assertTrue(href.startsWith(path + "?search=") && !href.contains("//"), href);
            }
        }
        // A data-changing GET never becomes a language link.
        assertFalse(LanguageLinks.isSwitchable("/delete/" + f.post().getId()));
    }

    // --- helpers ---

    private String page(String url) throws Exception {
        return page(get(URI.create(url)));
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    }
}
