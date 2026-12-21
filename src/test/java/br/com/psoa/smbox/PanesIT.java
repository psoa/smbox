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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import br.com.psoa.smbox.model.Category;
import br.com.psoa.smbox.model.Post;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

    // --- list and reading panes (criteria 1, 6, 12, 13, 14, 16, 17, 19, 20, 21, 26, 34, 35) ---

    @Test
    void postPagesHaveFoldersListAndReadingPanes() throws Exception {
        seed();
        for (String url : postPages()) {
            String html = page(url);
            assertEquals(List.of("topbar", "folders", "list", "reading"), panes(html), url);
            assertEquals(List.of("/" + first.getId()), HtmlLinks.rows(HtmlLinks.pane(html, "list")), url);
        }
    }

    @Test
    void theListPositionIsSetWhileThePageIsParsed() throws Exception {
        seed();
        String query = "?search=First&category=" + work.getId();
        for (String url : postPages()) {
            String html = page(url + query);
            // Not deferred, and called right before and right after the rows.
            assertInOrder(html, "<script src=\"/js/panes.js\"></script>", "data-list-scroll",
                "<script>SmboxPanes.holdList();</script>", "data-post-row", "</ul>",
                "<script>SmboxPanes.restoreList();</script>", "data-pane=\"reading\"");
            assertEquals("/posts" + query, HtmlLinks.href(html, "data-scroll-key=\"([^\"]*)\""), "one key per filter");
        }
    }

    @Test
    void theListPageAsksToSelectAPost() throws Exception {
        seed();
        String reading = HtmlLinks.pane(page("/posts"), "reading");
        assertTrue(reading.contains("data-empty=\"select\""));
        assertTrue(reading.contains(">Select a post to read it here.<"));
        for (String url : List.of("/" + first.getId(), "/edit/" + first.getId(), "/add")) {
            assertFalse(page(url).contains("data-empty=\"select\""), url);
        }
    }

    @Test
    void rowsShowTitleDatePreviewAndCategories() throws Exception {
        seed();
        Post newer = postIn(null, "2024-06-01", "Newer <post>");
        for (String url : postPages()) {
            String list = HtmlLinks.pane(page(url), "list");
            assertEquals(List.of("/" + newer.getId(), "/" + first.getId()), HtmlLinks.rows(list), "newest first");
            assertEquals("Newer <post>", HtmlLinks.rowTitle(list, newer.getId()));
            assertInOrder(list.substring(list.indexOf("data-post-row=\"" + first.getId() + "\"")),
                ">First post<", ">May 1, 2024<", ">Some content of First post<", ">Work<", "</a></li>");
            assertFalse(HtmlLinks.hasAction(list, "edit"), "rows have no Edit");
        }
    }

    @Test
    void onlyTheOpenRowIsCurrent() throws Exception {
        seed();
        Post second = postIn(work, "2024-06-01", "Second post");
        String id = first.getId().toString();
        assertEquals(id, HtmlLinks.currentRow(page("/" + id)));
        assertEquals(id, HtmlLinks.currentRow(page("/edit/" + id + "?category=" + work.getId())));
        assertEquals(second.getId().toString(), HtmlLinks.currentRow(page("/" + second.getId())));
        assertEquals(id, HtmlLinks.currentRow(page(post("/edit").param("id", id).param("date", "2024-05-01")
            .param("subject", " ").param("content", "text"))), "rejected Update");
        assertNull(HtmlLinks.currentRow(page("/posts")));
        assertNull(HtmlLinks.currentRow(page("/add")));
    }

    @Test
    void theListHeadingNamesTheCategory() throws Exception {
        seed();
        postIn(home, "2024-06-01", "At home");
        for (String url : postPages()) {
            assertListHeading("All Posts", 2, "posts", page(url));
            assertListHeading("Work", 1, "post", page(url + "?category=" + work.getId()));
            assertListHeading("Unknown category", 0, "posts", page(url + "?category=999999999"));
            assertListHeading("Work", 0, "posts", page(url + "?search=nothing&category=" + work.getId()));
        }
    }

    @Test
    void emptyStatesAreInTheListPane() throws Exception {
        String none = HtmlLinks.pane(page("/posts"), "list");
        assertTrue(none.contains("data-empty=\"none\"") && none.contains(">No posts yet<"));

        seed();
        for (String url : postPages()) {
            String list = HtmlLinks.pane(page(url + "?search=nothing"), "list");
            assertTrue(list.contains("data-empty=\"no-matches\"") && list.contains(">No matches found<"), url);
            assertTrue(list.contains("No results found for"), url);
            assertEquals("/posts", HtmlLinks.action(list, "view-all"), url);
            assertFalse(HtmlLinks.pane(page(url), "list").contains("data-empty="), url);
        }
    }

    @Test
    void theActionBarHasEditAndDelete() throws Exception {
        seed();
        String query = "?search=First&category=" + work.getId();
        String reading = HtmlLinks.pane(page("/" + first.getId() + query), "reading");
        assertEquals("/edit/" + first.getId() + query, HtmlLinks.action(reading, "edit"));
        assertEquals("/delete/" + first.getId() + query, HtmlLinks.deleteHref(reading));
        assertInOrder(reading, "data-action=\"edit\"", "data-action=\"delete\"", "id=\"main-pane\"", ">First post</h1>",
            ">May 1, 2024<", ">Work<", "Some content of First post");
    }

    @Test
    void aMissingPostIsA404WithAllPanes() throws Exception {
        seed();
        String query = "?search=First&category=" + work.getId();
        for (String url : List.of("/999999999", "/edit/999999999")) {
            String html = mockMvc.perform(get(URI.create(url + query))).andExpect(status().isNotFound()).andReturn()
                .getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertEquals(List.of("topbar", "folders", "list", "reading"), panes(html), url);
            String reading = HtmlLinks.pane(html, "reading");
            assertTrue(reading.contains("data-empty=\"missing\"") && reading.contains(">Post not found</h1>"), url);
            assertEquals("/posts" + query, HtmlLinks.action(reading, "back"), url);
            assertEquals(List.of("/" + first.getId() + query), HtmlLinks.rows(html), url);
            assertNull(HtmlLinks.currentRow(html), url);
            assertEquals(1, count(html, "<h1[ >]"), url);
            assertEquals(1, count(html, "id=\"main-pane\""), url);

            String portuguese = HtmlUtils.htmlUnescape(mockMvc.perform(get(url + "?lang=pt"))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
            assertTrue(portuguese.contains(">Post não encontrado</h1>") && !portuguese.contains("??"), url);
            backToEnglish();
        }
    }

    @Test
    void aPostOutsideTheFilterShowsTheNotice() throws Exception {
        seed();
        String id = first.getId().toString();
        for (String query : List.of("?category=" + home.getId(), "?search=nothing", "?category=999999999")) {
            String html = page("/" + id + query);
            String reading = HtmlLinks.pane(html, "reading");
            assertInOrder(reading, "data-notice=\"hidden-by-filter\"", ">First post</h1>");
            assertTrue(reading.contains(">This post is not in the list because it does not match the current filter.<"));
            assertEquals("/" + id, HtmlLinks.action(reading, "show-all"), query);
            assertNull(HtmlLinks.currentRow(html), query);
        }
        String portuguese = HtmlUtils.htmlUnescape(page("/" + id + "?search=nothing&lang=pt"));
        assertTrue(portuguese.contains(">Este post não está na lista porque não corresponde ao filtro atual.<"));
        assertTrue(portuguese.contains(">Mostrar em todos os posts<"));
    }

    @Test
    void aListedPostHasNoNotice() throws Exception {
        seed();
        for (String query : List.of("", "?search=First", "?category=" + work.getId())) {
            assertFalse(page("/" + first.getId() + query).contains("data-notice"), query);
        }
    }

    @Test
    void formsOpenBesideTheFilteredList() throws Exception {
        seed();
        postIn(home, "2024-06-01", "At home");
        String query = "?category=" + work.getId();
        for (String url : List.of("/add", "/edit/" + first.getId())) {
            String html = page(url + query);
            assertEquals(List.of("/" + first.getId() + query), HtmlLinks.rows(HtmlLinks.pane(html, "list")), url);
            assertInOrder(HtmlLinks.pane(html, "reading"), "data-guard-form", "data-action=\"submit\"",
                "data-action=\"cancel\"", "id=\"main-pane\"", "id=\"subject\"");
        }
    }

    @Test
    void theNewPostFormTicksNoCategory() throws Exception {
        seed();
        String html = page("/add?category=" + work.getId());
        assertEquals(2, count(html, "name=\"categoryIds\""));
        assertFalse(html.contains("checked=\"checked\""));
    }

    @Test
    void theNarrowWindowShowsTheMainPane() throws Exception {
        seed();
        for (String url : postPages()) {
            String html = page(url);
            boolean listIsMain = url.equals("/posts");
            assertEquals(!listIsMain, isWideOnly(html, "list"), url);
            assertEquals(listIsMain, isWideOnly(html, "reading"), url);
            assertTrue(isWideOnly(html, "folders"), url);
            assertTrue(HtmlLinks.pane(html, listIsMain ? "list" : "reading").contains("id=\"main-pane\""), url);
        }
        for (String url : allPages()) {
            String topbar = HtmlLinks.pane(page(url), "topbar");
            assertTrue(openingTag(topbar).contains("lg:hidden"), url);
            assertInOrder(topbar, ">Smbox<", ">Write<", "<details", ">Menu<", ">All posts<");
        }
    }

    @Test
    void backToPostsIsForNarrowWindowsOnly() throws Exception {
        seed();
        String html = page("/" + first.getId() + "?search=First");
        assertEquals("/posts?search=First", HtmlLinks.action(html, "back"));
        assertTrue(html.matches("(?s).*<a [^>]*data-action=\"back\"[^>]*lg:hidden.*"));
    }

    // --- category chips ---

    // Many categories, so a hash order cannot match by luck. Names run against the ids, so sorting by
    // name is not the same, and the post is linked to them from the last to the first.
    @Test
    void categoryChipsFollowTheFolderOrder() throws Exception {
        List<Category> categories = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            categories.add(categoryRepository.save(new Category("Chip " + (char) ('Z' - i), "")));
        }
        List<String> byId = categories.stream().map(Category::getName).toList();
        Post post = new Post("2024-05-01", "Many categories", "Some content");
        post.setCategories(new LinkedHashSet<>(categories.reversed()));
        Long id = postRepository.save(post).getId();

        String html = page("/" + id);
        assertEquals(byId, chipNames(html, "folders"), "folder pane");
        assertAll(
            () -> assertEquals(byId, chipNames(page("/posts"), "list"), "list row"),
            () -> assertEquals(byId, chipNames(html, "reading"), "post page"));
    }

    private static List<String> chipNames(String html, String pane) {
        return Pattern.compile(">(Chip [A-Z])<").matcher(HtmlLinks.pane(html, pane)).results()
            .map(match -> match.group(1)).toList();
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

    private static String openingTag(String pane) {
        return pane.substring(0, pane.indexOf('>') + 1);
    }

    /** True when the pane is hidden under 1024 px. */
    private static boolean isWideOnly(String html, String pane) {
        List<String> classes = List.of(HtmlLinks.href(openingTag(HtmlLinks.pane(html, pane)), "class=\"([^\"]*)\"").split("\\s+"));
        return classes.contains("hidden") && classes.contains("lg:flex");
    }

    private static void assertListHeading(String heading, int count, String noun, String html) {
        String list = HtmlLinks.pane(html, "list");
        assertEquals(heading, HtmlLinks.listHeading(list));
        assertTrue(list.matches("(?s).*data-list-count.*?<span>" + count + "</span>\\s*<span>" + noun + "</span>.*"), heading);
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
