package br.com.psoa.smbox;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.util.FileSystemUtils;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import br.com.psoa.smbox.model.Category;
import br.com.psoa.smbox.model.Post;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The panes of every page (feature email-layout). Temp {@code user.home} and DB, emptied before each
 * test. The language choice is persisted, so it is reset after each test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext
class PanesIT {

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

    // The temp database only: several tests need to know exactly which posts and categories exist.
    @BeforeEach
    void emptyDatabase() {
        postRepository.deleteAll();
        categoryRepository.deleteAll();
    }

    @AfterEach
    void backToEnglish() throws Exception {
        mockMvc.perform(get("/posts?lang=en")).andExpect(status().isOk());
    }

    @AfterAll
    static void restoreHome() {
        System.setProperty("user.home", PREVIOUS_HOME);
        FileSystemUtils.deleteRecursively(TEMP_HOME.toFile());
    }

    private Category work;
    private Category home;
    private Post first;

    /** Two categories and a post in the first one. */
    private void seed() {
        work = categoryRepository.save(new Category("Work", "About work"));
        home = categoryRepository.save(new Category("Home", ""));
        first = postIn(work, "2024-05-01", "First post");
    }

    private Post postIn(Category category, String date, String subject) {
        Post post = new Post(date, subject, "Some content of " + subject);
        post.setCategories(category == null ? Set.of() : Set.of(category));
        return postRepository.save(post);
    }

    private List<String> postPages() {
        return List.of("/posts", "/" + first.getId(), "/edit/" + first.getId(), "/add");
    }

    private List<String> categoryPages() {
        return List.of("/categories", "/categories/" + work.getId(), "/categories/add", "/categories/edit/" + work.getId());
    }

    private List<String> allPages() {
        List<String> pages = new ArrayList<>(postPages());
        pages.addAll(categoryPages());
        return pages;
    }

    // --- folder pane (criteria 8, 9, 11) ---

    @Test
    void folderPaneShowsItsEntriesInOrder() throws Exception {
        String empty = HtmlLinks.pane(page("/posts"), "folders");
        assertInOrder(empty, ">Smbox<", ">Write<", ">All posts<", ">No categories yet.<", ">Add a new category<",
            "data-lang-switch=\"en\"", "data-lang-switch=\"pt\"", ">A place for your thoughts<");

        seed();
        for (String url : allPages()) {
            String html = page(url);
            for (String pane : new String[] {"folders", "topbar"}) {
                assertInOrder(HtmlLinks.pane(html, pane), ">Smbox<", ">Write<", ">All posts<", ">Work<", ">Home<",
                    ">Add a new category<", "data-lang-switch=\"en\"", "data-lang-switch=\"pt\"",
                    ">A place for your thoughts<");
            }
            assertFalse(html.contains("No categories yet."), url);
        }
    }

    @Test
    void exactlyOneFolderIsCurrent() throws Exception {
        seed();
        for (String url : postPages()) {
            assertEquals(List.of("all"), currentFolders(url), url);
            assertEquals(List.of("all"), currentFolders(url + "?search=First"), url);
            assertEquals(List.of(work.getId().toString()), currentFolders(url + "?category=" + work.getId()), url);
            assertEquals(List.of(home.getId().toString()),
                currentFolders(url + "?search=x&category=" + home.getId()), url);
        }
    }

    @Test
    void noFolderIsCurrentForAnUnknownCategoryOrOnCategoryPages() throws Exception {
        seed();
        for (String url : postPages()) {
            assertEquals(List.of(), currentFolders(url + "?category=999999999"), url);
        }
        for (String url : categoryPages()) {
            assertEquals(List.of(), currentFolders(url), url);
        }
    }

    @Test
    void writeOnACategoryPageHasNoFilter() throws Exception {
        seed();
        for (String url : categoryPages()) {
            assertEquals("/add", HtmlLinks.action(page(url + "?search=x&category=" + work.getId()), "write"), url);
        }
    }

    // --- category pages (criteria 32, 38) ---

    @Test
    void categoryPagesHaveOneWidePane() throws Exception {
        seed();
        for (String url : categoryPages()) {
            String html = page(url);
            assertEquals(List.of("topbar", "folders", "main"), panes(html), url);
            assertFalse(html.contains("data-post-row"), url);
        }
        String list = page("/categories");
        assertTrue(list.contains("href=\"/categories/" + work.getId() + "\""));
        assertEquals("/categories/edit/" + work.getId(), HtmlLinks.action(list, "edit"));
        assertTrue(list.contains(">About work<"));
    }

    @Test
    void formsAreGuarded() throws Exception {
        seed();
        for (String url : List.of("/add", "/edit/" + first.getId(), "/categories/add", "/categories/edit/" + work.getId())) {
            String html = page(url);
            assertTrue(html.matches("(?s).*<form [^>]*method=\"post\"[^>]*data-guard-form.*"), url);
            assertTrue(HtmlLinks.hasAction(html, "submit") && HtmlLinks.hasAction(html, "cancel"), url);
        }
    }

    // --- every page (criteria 39, 40, 41) ---

    @ParameterizedTest
    @ValueSource(strings = {"en", "pt"})
    void everyPageIsTranslated(String lang) throws Exception {
        seed();
        Properties messages = messages(lang);
        for (String url : allPages()) {
            String html = HtmlUtils.htmlUnescape(page(url + "?lang=" + lang));
            assertFalse(html.contains("??"), url);
            assertTrue(html.contains("<html lang=\"" + lang + "\""), url);
            for (String key : new String[] {"nav.menu", "nav.all.posts", "nav.skip.content", "nav.add.category",
                    "post.write", "app.tagline"}) {
                assertTrue(html.contains(">" + messages.getProperty(key) + "<"), key + " on " + url);
            }
        }
        String list = HtmlUtils.htmlUnescape(page("/posts?search=First&lang=" + lang));
        assertTrue(list.contains("title=\"" + messages.getProperty("post.search.submit") + "\""));
        assertTrue(list.contains("title=\"" + messages.getProperty("post.search.clear") + "\""));
        assertEquals(messages.getProperty("post.list.unknown.category"),
            HtmlLinks.listHeading(page("/posts?category=999999999&lang=" + lang)));
    }

    @Test
    void theSkipLinkComesFirst() throws Exception {
        seed();
        for (String url : allPages()) {
            String html = page(url);
            assertEquals("#main-pane", HtmlLinks.allHrefs(html.substring(html.indexOf("<body"))).get(0), url);
            assertTrue(html.contains(">Skip to content</a>"), url);
            assertEquals(1, count(html, "id=\"main-pane\""), url);
            assertEquals(1, count(html, "data-main-pane=\"true\""), url);
        }
    }

    @Test
    void panesAreLabelledLandmarks() throws Exception {
        seed();
        for (String url : allPages()) {
            String html = page(url);
            assertEquals(1, count(html, "<main[ >]"), url);
            assertTrue(html.matches("(?s).*<aside [^>]*aria-label=\"Smbox\".*"), url);
            assertEquals(2, count(html, "<nav [^>]*aria-label=\"Categories\""), url + ": folder pane and menu");
            Matcher sections = Pattern.compile("<section[^>]*>").matcher(html);
            int found = 0;
            while (sections.find()) {
                String label = HtmlLinks.href(sections.group(), "aria-labelledby=\"([^\"]*)\"");
                assertEquals(1, count(html, "id=\"" + label + "\""), url + ": " + label);
                found++;
            }
            assertTrue(found > 0, url);
        }
    }

    @Test
    void eachPageHasOneH1() throws Exception {
        seed();
        for (String url : allPages()) {
            assertEquals(1, count(page(url), "<h1[ >]"), url);
        }
    }

    // --- helpers ---

    private List<String> currentFolders(String url) throws Exception {
        String html = page(url);
        List<String> current = HtmlLinks.currentFolders(HtmlLinks.pane(html, "folders"));
        assertEquals(current, HtmlLinks.currentFolders(HtmlLinks.pane(html, "topbar")), "the menu shows the same");
        return current;
    }

    private static List<String> panes(String html) {
        List<String> panes = new ArrayList<>();
        Matcher matcher = Pattern.compile("data-pane=\"([^\"]*)\"").matcher(html);
        while (matcher.find()) {
            panes.add(matcher.group(1));
        }
        return panes;
    }

    private static int count(String html, String regex) {
        return (int) Pattern.compile(regex).matcher(html).results().count();
    }

    private static void assertInOrder(String html, String... parts) {
        int at = 0;
        for (String part : parts) {
            int next = html.indexOf(part, at);
            assertTrue(next >= 0, "missing or out of order: " + part);
            at = next + part.length();
        }
    }

    private String page(String url) throws Exception {
        return page(get(URI.create(url)));
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    }

    private static Properties messages(String lang) throws IOException {
        Properties properties = new Properties();
        String file = lang.equals("pt") ? "/messages_pt.properties" : "/messages.properties";
        try (InputStream in = PanesIT.class.getResourceAsStream(file)) {
            properties.load(in);
        }
        return properties;
    }
}
