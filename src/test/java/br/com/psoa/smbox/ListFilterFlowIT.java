package br.com.psoa.smbox;

import org.junit.jupiter.api.AfterAll;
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
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The list filter ({@code search}, {@code category}) travels from the list to a post, its edit form
 * and back (feature keep-list-filter). Temp {@code user.home} and DB. Every test makes its own
 * category and posts with a unique word, so tests do not depend on each other.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext
class ListFilterFlowIT {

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

    private static final String CATEGORY_LINE = "Filtering by category";
    private static final String HIGHLIGHT = "bg-indigo-600 text-white hover:bg-indigo-600";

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

    enum Variant {
        SEARCH, CATEGORY, BOTH;

        /** The filter as the list writes it: search first, then category. */
        String query(Fixture f) {
            return switch (this) {
                case SEARCH -> "search=" + f.word();
                case CATEGORY -> "category=" + f.category().getId();
                case BOTH -> "search=" + f.word() + "&category=" + f.category().getId();
            };
        }
    }

    /** A category and a post in it whose title holds a unique word. */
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

    // --- list page (criteria 1, 2, 18, 22, 23, 23a, 25, 26) ---

    @ParameterizedTest
    @EnumSource(Variant.class)
    void cardLinksCarryTheFilter(Variant variant) throws Exception {
        Fixture f = fixture();
        String query = variant.query(f);
        String card = card(page("/posts?" + query), f.post());
        long id = f.post().getId();

        assertEquals("/" + id + "?" + query, titleHref(card));
        assertEquals("/" + id + "?" + query, readMoreHref(card));
        assertEquals("/edit/" + id + "?" + query, cardEditHref(card));
    }

    @Test
    void cardLinksWithoutFilterAreUnchanged() throws Exception {
        Fixture f = fixture();
        long id = f.post().getId();
        String card = card(page("/posts"), f.post());

        assertEquals("/" + id, titleHref(card));
        assertEquals("/" + id, readMoreHref(card));
        assertEquals("/edit/" + id, cardEditHref(card));
        assertFalse(card.contains("?"), card);
    }

    @Test
    void unknownCategoryIdTravelsAndShowsNoMatches() throws Exception {
        Fixture f = fixture();
        String html = page("/posts?category=999999999");

        assertTrue(html.contains("No matches found"));
        assertTrue(html.contains(CATEGORY_LINE));
        assertTrue(html.contains("const category = 999999999;"));

        String back = backHref(page("/" + f.post().getId() + "?category=999999999"));
        assertEquals("/posts?category=999999999", back);
        assertTrue(page(back).contains("No matches found"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "-1", "0", "1.5", "", "99999999999999999999"})
    void invalidCategoryIsIgnoredEverywhere(String raw) throws Exception {
        Fixture f = fixture();
        long id = f.post().getId();
        String html = page(get("/posts").param("category", raw));

        String card = card(html, f.post());
        assertEquals("/" + id, titleHref(card));
        assertNoCategoryState(html);

        String show = page(get("/" + id).param("category", raw));
        assertEquals("/posts", backHref(show));
        assertEquals("/edit/" + id, showEditHref(show));
        assertEquals("/delete/" + id, HtmlLinks.deleteHref(show));
        assertNoCategoryState(show);

        mockMvc.perform(get("/delete/" + id).param("category", raw))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/posts"));
    }

    @Test
    void invalidCategoryWithSearchFiltersBySearchOnly() throws Exception {
        Fixture f = fixture();
        Fixture other = fixture();
        String bad = page("/posts?category=abc&search=" + f.word());
        String good = page("/posts?search=" + f.word());

        assertEquals(cardTitles(good), cardTitles(bad));
        assertEquals(List.of("/" + f.post().getId() + "?search=" + f.word()), cardTitles(bad));
        assertFalse(bad.contains(other.post().getSubject()));
        assertEquals(f.word(), HtmlLinks.searchBoxValue(bad));
        assertTrue(bad.contains("const category = null;"), "clear (x) goes to /posts");
        assertNull(HtmlLinks.hiddenValue(bad, "category"));
        assertNoCategoryState(bad);
    }

    @Test
    void newPostFormIgnoresTheFilter() throws Exception {
        Fixture f = fixture();
        String query = Variant.BOTH.query(f);

        String list = page("/posts?" + query);
        assertEquals("/add", HtmlLinks.href(list, "href=\"([^\"]*)\" class=\"[^\"]*bg-emerald-600"));
        String form = page("/add?" + query);
        assertEquals("/posts", HtmlLinks.href(form, "href=\"([^\"]*)\" class=\"text-sm font-medium text-gray-600 hover:text-gray-900\""));
        mockMvc.perform(post("/add").param("date", "2024-05-01").param("subject", "New " + f.word())
                .param("content", "text").param("search", f.word())
                .param("category", f.category().getId().toString()))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/posts"));
    }

    @Test
    void deliberateViewChangesAreUnchanged() throws Exception {
        Fixture f = fixture();
        long categoryId = f.category().getId();
        String html = page("/posts?search=" + f.word() + "&category=" + categoryId);

        assertEquals("/posts", HtmlLinks.href(html, "href=\"([^\"]*)\" class=\"font-serif text-lg font-bold"));
        assertTrue(HtmlLinks.hasHref(html, "/posts?category=" + categoryId), "sidebar link has no search");
        assertTrue(html.contains("const category = " + categoryId + ";"), "clear (x) keeps only the category");

        String none = page("/posts?search=nothing" + f.word() + "&category=" + categoryId);
        assertEquals("/posts", HtmlLinks.href(none, "href=\"([^\"]*)\" class=\"font-medium text-indigo-600 hover:text-indigo-500\""));
    }

    // --- post page and Delete (criteria 3, 4, 5, 18, 19, 20, 21, 24, 28) ---

    @ParameterizedTest
    @EnumSource(Variant.class)
    void backToPostsReturnsToTheFilteredList(Variant variant) throws Exception {
        Fixture f = fixture();
        String query = variant.query(f);
        String show = page(titleHref(card(page("/posts?" + query), f.post())));

        String back = backHref(show);
        assertEquals("/posts?" + query, back);
        String list = page(back);
        assertEquals(List.of("/" + f.post().getId() + "?" + query), cardTitles(list));
        assertFilteredListState(list, variant, f, 1);
    }

    @ParameterizedTest
    @EnumSource(Variant.class)
    void postPageEditLinkCarriesTheFilter(Variant variant) throws Exception {
        Fixture f = fixture();
        String query = variant.query(f);

        String show = page("/" + f.post().getId() + "?" + query);
        assertEquals("/edit/" + f.post().getId() + "?" + query, showEditHref(show));
    }

    @ParameterizedTest
    @EnumSource(Variant.class)
    void deleteRedirectsToTheFilteredList(Variant variant) throws Exception {
        Fixture f = fixture();
        Post second = postIn(f.category(), "Match also " + f.word());
        String query = variant.query(f);

        String delete = HtmlLinks.deleteHref(page("/" + f.post().getId() + "?" + query));
        assertEquals("/delete/" + f.post().getId() + "?" + query, delete);
        String location = follow(delete);
        assertEquals("/posts?" + query, location);
        assertFalse(postRepository.existsById(f.post().getId()));

        String list = page(location);
        assertEquals(List.of("/" + second.getId() + "?" + query), cardTitles(list));
        assertFilteredListState(list, variant, f, 1);
    }

    @Test
    void deleteOfTheLastMatchShowsNoMatches() throws Exception {
        Fixture f = fixture();
        String query = Variant.BOTH.query(f);

        String location = follow(HtmlLinks.deleteHref(page("/" + f.post().getId() + "?" + query)));
        assertEquals("/posts?" + query, location);
        String list = page(location);
        assertTrue(list.contains("No matches found"));
        assertEquals("/posts", HtmlLinks.href(list, "href=\"([^\"]*)\" class=\"font-medium text-indigo-600 hover:text-indigo-500\""));
        assertEquals(f.word(), HtmlLinks.searchBoxValue(list));
    }

    @ParameterizedTest
    @ValueSource(strings = {"R&D 100% #1", "ação + reação", "\"quoted\" it's a=b?c/d", " padded term "})
    void specialCharactersSurviveEveryFlow(String term) throws Exception {
        String word = "w" + UUID.randomUUID().toString().replace("-", "");
        Category category = categoryRepository.save(new Category("Cat " + word, ""));
        Post post = postIn(category, "a" + term + "b " + word);
        Post doomed = postIn(category, "a" + term + "b doomed " + word);
        String original = page(get("/posts").param("search", term));
        List<String> results = cardTitles(original);
        assertTrue(results.size() >= 2, results.toString());

        // card -> post -> Back to posts
        String back = backHref(page(titleHref(card(original, post))));
        assertTrue(back.startsWith("/posts?search="), back);
        String list = page(back);
        assertEquals(term, HtmlLinks.searchBoxValue(list));
        assertEquals(results, cardTitles(list));

        // Delete redirect
        String location = follow(HtmlLinks.deleteHref(page(titleHref(card(original, doomed)))));
        assertEquals(back, location);
        list = page(location);
        assertEquals(term, HtmlLinks.searchBoxValue(list));
        assertEquals(results.size() - 1, cardTitles(list).size());
    }

    @Test
    void spacesOnlySearchTravelsAsTyped() throws Exception {
        Fixture f = fixture();
        String card = card(page("/posts?search=%20%20%20"), f.post());
        assertEquals("/" + f.post().getId() + "?search=%20%20%20", titleHref(card));

        String back = backHref(page(titleHref(card)));
        assertEquals("/posts?search=%20%20%20", back);
        assertEquals("   ", HtmlLinks.searchBoxValue(page(back)));
    }

    @Test
    void emptySearchIsNotCarried() throws Exception {
        Fixture f = fixture();
        long id = f.post().getId();

        String show = page("/" + id + "?search=");
        assertEquals("/posts", backHref(show));
        assertEquals("/edit/" + id, showEditHref(show));
        assertEquals("/delete/" + id, HtmlLinks.deleteHref(show));
        assertEquals("/" + id, titleHref(card(page("/posts?search="), f.post())));
    }

    @Test
    void noFilterFlowsGoToThePlainList() throws Exception {
        Fixture f = fixture();
        long id = f.post().getId();

        String show = page("/" + id);
        assertEquals("/posts", backHref(show));
        assertEquals("/edit/" + id, showEditHref(show));
        assertEquals("/delete/" + id, HtmlLinks.deleteHref(show));
        assertEquals("/posts", follow("/delete/" + id));
    }

    @ParameterizedTest
    @ValueSource(strings = {"//evil.example", "http://evil.example", "/delete/1"})
    void generatedLinksStayInTheApp(String term) throws Exception {
        Fixture f = fixture();
        String query = "search=" + java.net.URLEncoder.encode(term, StandardCharsets.UTF_8)
            + "&category=" + f.category().getId();

        assertStaysInTheApp(page("/posts?" + query));
        String show = page("/" + f.post().getId() + "?" + query);
        assertStaysInTheApp(show);
        String location = follow(HtmlLinks.deleteHref(show));
        assertTrue(location.startsWith("/posts?search=") && !location.contains("//"), location);
    }

    // --- helpers ---

    private static void assertStaysInTheApp(String html) {
        for (String href : HtmlLinks.allHrefs(html)) {
            assertTrue(href.startsWith("/") && !href.startsWith("//"), href);
        }
    }

    /** The list state for a filter that matches {@code count} posts. */
    private static void assertFilteredListState(String list, Variant variant, Fixture f, int count) {
        long categoryId = f.category().getId();
        boolean search = variant != Variant.CATEGORY;
        boolean category = variant != Variant.SEARCH;
        assertEquals(search ? f.word() : "", HtmlLinks.searchBoxValue(list));
        assertEquals(search, list.contains("onclick=\"clearSearch()\""), "clear (x) button");
        assertEquals(search, list.matches("(?s).*Found\\s*</span>\\s*<strong[^>]*>" + count + "</strong>.*"),
            "Found N result(s) line");
        assertEquals(category, list.contains(CATEGORY_LINE));
        assertEquals(category, list.matches("(?s).*href=\"/posts\\?category=" + categoryId + "\"[^>]*" + HIGHLIGHT + ".*"),
            "category highlighted");
    }

    /** Follows an already-encoded link that redirects, and returns the redirect target. */
    private String follow(String href) throws Exception {
        return mockMvc.perform(get(URI.create(href))).andExpect(status().is3xxRedirection())
            .andReturn().getResponse().getRedirectedUrl();
    }

    private static String backHref(String show) {
        return HtmlLinks.href(show, "href=\"([^\"]*)\" class=\"inline-flex items-center gap-2 text-sm font-medium text-gray-600");
    }

    private static String showEditHref(String show) {
        return HtmlLinks.href(show, "href=\"([^\"]*)\" class=\"inline-flex items-center gap-1.5 rounded-md border border-gray-300 px-4 py-2");
    }

    private void assertNoCategoryState(String html) {
        assertFalse(html.contains(CATEGORY_LINE), "no 'Filtering by category' line");
        assertFalse(html.contains(HIGHLIGHT), "no highlighted category");
        for (String href : HtmlLinks.allHrefs(html)) {
            assertFalse(href.contains("category=") && !href.matches("/posts\\?category=\\d+"), href);
        }
    }

    private String page(String url) throws Exception {
        return page(get(URI.create(url)));
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    }

    // The list card (<article>) of a post.
    private static String card(String html, Post post) {
        int at = html.indexOf(">" + HtmlUtils.htmlEscape(post.getSubject(), "UTF-8") + "</a>");
        assertTrue(at >= 0, "no card for " + post.getSubject());
        return html.substring(html.lastIndexOf("<article", at), html.indexOf("</article>", at));
    }

    private static List<String> cardTitles(String html) {
        return HtmlLinks.allHrefs(html).stream().filter(h -> h.matches("/\\d+(\\?.*)?")).distinct().toList();
    }

    private static String titleHref(String card) {
        return HtmlLinks.href(card, "href=\"([^\"]*)\" class=\"hover:text-indigo-600\"");
    }

    private static String readMoreHref(String card) {
        return HtmlLinks.href(card, "href=\"([^\"]*)\" class=\"text-sm font-medium text-indigo-600");
    }

    private static String cardEditHref(String card) {
        return HtmlLinks.href(card, "href=\"([^\"]*)\" class=\"inline-flex");
    }
}
