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
        String list = page("/posts?" + query);
        long id = f.post().getId();

        assertEquals("/" + id + "?" + query, HtmlLinks.rowHref(list, id));
        assertEquals(List.of("/" + id + "?" + query), HtmlLinks.allHrefs(row(list, f.post())), "the row is one link");
    }

    @Test
    void cardLinksWithoutFilterAreUnchanged() throws Exception {
        Fixture f = fixture();
        long id = f.post().getId();
        String row = row(page("/posts"), f.post());

        assertEquals(List.of("/" + id), HtmlLinks.allHrefs(row));
        assertFalse(row.contains("?"), row);
    }

    @Test
    void unknownCategoryIdTravelsAndShowsNoMatches() throws Exception {
        Fixture f = fixture();
        String html = page("/posts?category=999999999");

        assertTrue(html.contains("No matches found"));
        assertEquals("Unknown category", HtmlLinks.listHeading(html));
        assertEquals("/posts?category=999999999",
            HtmlLinks.action(page("/posts?search=x&category=999999999"), "clear-search"));

        String back = HtmlLinks.action(page("/" + f.post().getId() + "?category=999999999"), "back");
        assertEquals("/posts?category=999999999", back);
        assertTrue(page(back).contains("No matches found"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "-1", "0", "1.5", "", "99999999999999999999"})
    void invalidCategoryIsIgnoredEverywhere(String raw) throws Exception {
        Fixture f = fixture();
        long id = f.post().getId();
        String html = page(get("/posts").param("category", raw));

        assertEquals("/" + id, HtmlLinks.rowHref(html, id));
        assertEquals("All Posts", HtmlLinks.listHeading(html));
        assertNoCategoryState(html);

        String show = page(get("/" + id).param("category", raw));
        assertEquals("/posts", HtmlLinks.action(show, "back"));
        assertEquals("/edit/" + id, HtmlLinks.action(show, "edit"));
        assertEquals("/delete/" + id, HtmlLinks.deleteHref(show));
        assertNoCategoryState(show);

        String form = page(get("/edit/" + id).param("category", raw));
        assertNull(HtmlLinks.formValue(form, "category"));
        assertEquals("/" + id, HtmlLinks.action(form, "cancel"));
        mockMvc.perform(update(f.post(), f.post().getSubject(), f.category()).param("category", raw))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/" + id));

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

        assertEquals(HtmlLinks.rows(good), HtmlLinks.rows(bad));
        assertEquals(List.of("/" + f.post().getId() + "?search=" + f.word()), HtmlLinks.rows(bad));
        assertFalse(bad.contains(other.post().getSubject()));
        assertEquals(f.word(), HtmlLinks.searchBoxValue(bad));
        assertEquals("/posts", HtmlLinks.action(bad, "clear-search"));
        assertNull(HtmlLinks.hiddenValue(bad, "category"));
        assertNoCategoryState(bad);
    }

    @ParameterizedTest
    @EnumSource(Variant.class)
    void writeKeepsTheFilter(Variant variant) throws Exception {
        Fixture f = fixture();
        String query = variant.query(f);

        for (String path : new String[] {"/posts", "/" + f.post().getId(), "/edit/" + f.post().getId(), "/add"}) {
            String html = page(path + "?" + query);
            assertEquals("/add?" + query, HtmlLinks.action(html, "write"), path);
        }
        String form = page("/add?" + query);
        assertEquals(variant != Variant.CATEGORY ? f.word() : null, HtmlLinks.formValue(form, "search"));
        assertEquals(variant != Variant.SEARCH ? f.category().getId().toString() : null,
            HtmlLinks.formValue(form, "category"));
        assertEquals("/add", HtmlLinks.action(page("/posts"), "write"));
    }

    @ParameterizedTest
    @EnumSource(Variant.class)
    void newPostCancelReturnsToTheFilteredList(Variant variant) throws Exception {
        Fixture f = fixture();
        String query = variant.query(f);

        String cancel = HtmlLinks.action(page("/add?" + query), "cancel");
        assertEquals("/posts?" + query, cancel);
        assertFilteredListState(page(cancel), variant, f, 1);
        assertEquals("/posts", HtmlLinks.action(page("/add"), "cancel"));
    }

    @ParameterizedTest
    @EnumSource(Variant.class)
    void publishRedirectsToTheNewPost(Variant variant) throws Exception {
        Fixture f = fixture();
        String query = variant.query(f);
        String subject = "New " + f.word();

        String location = mockMvc.perform(withHiddenFilter(publish(subject, f.category()), page("/add?" + query)))
            .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        assertEquals("/" + bySubject(subject).getId() + "?" + query, location);
        String show = page(location);
        assertTrue(show.contains(">" + subject + "</h1>"));
        assertFilteredListState(page(HtmlLinks.action(show, "back")), variant, f, 2);
    }

    @Test
    void publishWithoutAFilterRedirectsToThePlainPost() throws Exception {
        Fixture f = fixture();
        String subject = "Plain " + f.word();
        String location = mockMvc.perform(withHiddenFilter(publish(subject, null), page("/add")))
            .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        assertEquals("/" + bySubject(subject).getId(), location);
    }

    @Test
    void rejectedPublishKeepsTheFilter() throws Exception {
        Fixture f = fixture();
        String query = Variant.BOTH.query(f);

        String rejected = page(withHiddenFilter(publish(" ", f.category()), page("/add?" + query)));
        assertTrue(rejected.contains("data-field-error"), "validation error shown");
        assertEquals(f.word(), HtmlLinks.formValue(rejected, "search"));
        assertEquals(f.category().getId().toString(), HtmlLinks.formValue(rejected, "category"));
        assertEquals("/posts?" + query, HtmlLinks.action(rejected, "cancel"));

        String subject = "Second try " + f.word();
        String location = mockMvc.perform(withHiddenFilter(publish(subject, f.category()), rejected))
            .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        assertEquals("/" + bySubject(subject).getId() + "?" + query, location);
    }

    @Test
    void deliberateViewChangesAreUnchanged() throws Exception {
        Fixture f = fixture();
        long categoryId = f.category().getId();
        String html = page("/posts?search=" + f.word() + "&category=" + categoryId);

        assertEquals("/posts", HtmlLinks.allHrefs(HtmlLinks.pane(html, "folders")).get(0), "logo");
        assertEquals("/posts", HtmlLinks.folderHref(html, "all"));
        assertEquals("/posts?category=" + categoryId, HtmlLinks.folderHref(html, Long.toString(categoryId)),
            "folder link has no search");
        assertEquals("/posts?category=" + categoryId, HtmlLinks.action(html, "clear-search"), "clear keeps only the category");

        String none = page("/posts?search=nothing" + f.word() + "&category=" + categoryId);
        assertEquals("/posts", HtmlLinks.action(none, "view-all"));
    }

    // --- post page and Delete (criteria 3, 4, 5, 18, 19, 20, 21, 24, 28) ---

    @ParameterizedTest
    @EnumSource(Variant.class)
    void backToPostsReturnsToTheFilteredList(Variant variant) throws Exception {
        Fixture f = fixture();
        String query = variant.query(f);
        String show = page(HtmlLinks.rowHref(page("/posts?" + query), f.post().getId()));

        String back = HtmlLinks.action(show, "back");
        assertEquals("/posts?" + query, back);
        String list = page(back);
        assertEquals(List.of("/" + f.post().getId() + "?" + query), HtmlLinks.rows(list));
        assertFilteredListState(list, variant, f, 1);
    }

    @ParameterizedTest
    @EnumSource(Variant.class)
    void postPageEditLinkCarriesTheFilter(Variant variant) throws Exception {
        Fixture f = fixture();
        String query = variant.query(f);

        String show = page("/" + f.post().getId() + "?" + query);
        assertEquals("/edit/" + f.post().getId() + "?" + query, HtmlLinks.action(show, "edit"));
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
        assertEquals(List.of("/" + second.getId() + "?" + query), HtmlLinks.rows(list));
        assertTrue(list.contains("data-empty=\"select\""), "nothing is open");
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
        assertEquals("/posts", HtmlLinks.action(list, "view-all"));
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
        List<String> results = HtmlLinks.rows(original);
        assertTrue(results.size() >= 2, results.toString());

        // card -> post -> Back to posts
        String back = HtmlLinks.action(page(HtmlLinks.rowHref(original, post.getId())), "back");
        assertTrue(back.startsWith("/posts?search="), back);
        String list = page(back);
        assertEquals(term, HtmlLinks.searchBoxValue(list));
        assertEquals(results, HtmlLinks.rows(list));

        // row -> post -> Edit -> Update
        String form = page(editHref(original, post));
        assertEquals(term, HtmlLinks.formValue(form, "search"));
        String updated = mockMvc.perform(update(post, post.getSubject(), category)
                .param("search", HtmlLinks.formValue(form, "search")))
            .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        assertTrue(updated.startsWith("/" + post.getId() + "?search="), updated);
        assertEquals(back, HtmlLinks.action(page(updated), "back"));
        list = page(back);
        assertEquals(term, HtmlLinks.searchBoxValue(list));
        assertEquals(results, HtmlLinks.rows(list));

        // Delete redirect
        String location = follow(HtmlLinks.deleteHref(page(HtmlLinks.rowHref(original, doomed.getId()))));
        assertEquals(back, location);
        list = page(location);
        assertEquals(term, HtmlLinks.searchBoxValue(list));
        assertEquals(results.size() - 1, HtmlLinks.rows(list).size());
    }

    @Test
    void spacesOnlySearchTravelsAsTyped() throws Exception {
        Fixture f = fixture();
        String row = HtmlLinks.rowHref(page("/posts?search=%20%20%20"), f.post().getId());
        assertEquals("/" + f.post().getId() + "?search=%20%20%20", row);

        String back = HtmlLinks.action(page(row), "back");
        assertEquals("/posts?search=%20%20%20", back);
        assertEquals("   ", HtmlLinks.searchBoxValue(page(back)));
    }

    @Test
    void emptySearchIsNotCarried() throws Exception {
        Fixture f = fixture();
        long id = f.post().getId();

        String show = page("/" + id + "?search=");
        assertEquals("/posts", HtmlLinks.action(show, "back"));
        assertEquals("/edit/" + id, HtmlLinks.action(show, "edit"));
        assertEquals("/delete/" + id, HtmlLinks.deleteHref(show));
        assertEquals("/" + id, HtmlLinks.rowHref(page("/posts?search="), id));
    }

    @Test
    void noFilterFlowsGoToThePlainList() throws Exception {
        Fixture f = fixture();
        long id = f.post().getId();

        String show = page("/" + id);
        assertEquals("/posts", HtmlLinks.action(show, "back"));
        assertEquals("/edit/" + id, HtmlLinks.action(show, "edit"));
        assertEquals("/delete/" + id, HtmlLinks.deleteHref(show));

        String form = page("/edit/" + id);
        assertEquals("/" + id, HtmlLinks.action(form, "cancel"));
        assertNull(HtmlLinks.formValue(form, "search"));
        assertNull(HtmlLinks.formValue(form, "category"));
        mockMvc.perform(update(f.post(), f.post().getSubject(), f.category()))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/" + id));

        assertEquals("/posts", follow("/delete/" + id));
    }

    // Feature email-layout, criterion 9: the folder stays highlighted while a post is open or edited.
    @ParameterizedTest
    @EnumSource(Variant.class)
    void postPageAndEditFormHighlightTheCarriedCategory(Variant variant) throws Exception {
        Fixture f = fixture();
        String query = variant.query(f);

        for (String path : new String[] {"/" + f.post().getId(), "/edit/" + f.post().getId()}) {
            String html = page(path + "?" + query);
            assertEquals(List.of(variant == Variant.SEARCH ? "all" : f.category().getId().toString()),
                HtmlLinks.currentFolders(HtmlLinks.pane(html, "folders")), path);
        }
    }

    @Test
    void deletingAMissingPostStillReturnsToTheFilteredList() throws Exception {
        Fixture f = fixture();
        long id = f.post().getId();
        String query = Variant.BOTH.query(f);
        assertEquals("/posts?" + query, follow("/delete/" + id + "?" + query));

        // A second Delete of the same post (e.g. a stale page) does not fail and keeps the filter.
        String location = follow("/delete/" + id + "?" + query);
        assertEquals("/posts?" + query, location);
        assertTrue(page(location).contains("No matches found"));
    }

    @Test
    void anEmptySearchWithACategoryCarriesOnlyTheCategory() throws Exception {
        Fixture f = fixture();
        long id = f.post().getId();
        long categoryId = f.category().getId();

        assertEquals("/" + id + "?category=" + categoryId,
            HtmlLinks.rowHref(page("/posts?search=&category=" + categoryId), id));
        String form = page("/edit/" + id + "?search=&category=" + categoryId);
        assertNull(HtmlLinks.formValue(form, "search"));
        assertEquals("/" + id + "?category=" + categoryId, HtmlLinks.action(form, "cancel"));
        mockMvc.perform(update(f.post(), f.post().getSubject(), f.category()).param("search", "")
                .param("category", Long.toString(categoryId)))
            .andExpect(redirectedUrl("/" + id + "?category=" + categoryId));
    }

    // --- edit form and Update (criteria 7, 8, 9, 10, 11, 18, 19, 23, 24) ---

    @ParameterizedTest
    @EnumSource(Variant.class)
    void cancelReturnsToThePost(Variant variant) throws Exception {
        Fixture f = fixture();
        String query = variant.query(f);
        String form = page(editHref(page("/posts?" + query), f.post()));

        String cancel = HtmlLinks.action(form, "cancel");
        assertEquals("/" + f.post().getId() + "?" + query, cancel);
        assertFilteredListState(page(HtmlLinks.action(page(cancel), "back")), variant, f, 1);
        assertEquals(f.post().getSubject(), postRepository.findById(f.post().getId()).orElseThrow().getSubject());
    }

    @ParameterizedTest
    @EnumSource(Variant.class)
    void updateRedirectsToThePost(Variant variant) throws Exception {
        Fixture f = fixture();
        String query = variant.query(f);
        String form = page("/edit/" + f.post().getId() + "?" + query);
        String subject = "Match " + f.word() + " edited";

        String location = mockMvc.perform(withHiddenFilter(update(f.post(), subject, f.category()), form))
            .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        assertEquals("/" + f.post().getId() + "?" + query, location);
        assertEquals(subject, postRepository.findById(f.post().getId()).orElseThrow().getSubject());
        String list = page(HtmlLinks.action(page(location), "back"));
        assertEquals(subject, HtmlLinks.rowTitle(list, f.post().getId()));
        assertFilteredListState(list, variant, f, 1);
    }

    @Test
    void updateKeepsTheFilterWhenThePostNoLongerMatches() throws Exception {
        // category unticked: the post opens with a notice, and is not in the list
        Fixture f = fixture();
        String form = page("/edit/" + f.post().getId() + "?category=" + f.category().getId());
        String location = mockMvc.perform(withHiddenFilter(update(f.post(), f.post().getSubject(), null), form))
            .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        assertEquals("/" + f.post().getId() + "?category=" + f.category().getId(), location);
        String show = page(location);
        assertTrue(show.contains("data-notice=\"hidden-by-filter\""));
        assertNull(HtmlLinks.currentRow(show));
        String list = page(HtmlLinks.action(show, "back"));
        assertEquals(List.of(), HtmlLinks.rows(list));
        assertTrue(list.contains("No matches found"));

        // search word removed
        Fixture g = fixture();
        form = page("/edit/" + g.post().getId() + "?search=" + g.word());
        location = mockMvc.perform(withHiddenFilter(update(g.post(), "Renamed", g.category()), form))
            .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        assertEquals("/" + g.post().getId() + "?search=" + g.word(), location);
        list = page(HtmlLinks.action(page(location), "back"));
        assertEquals(List.of(), HtmlLinks.rows(list));
        assertTrue(list.contains("No matches found"));
        assertEquals(g.word(), HtmlLinks.searchBoxValue(list));
    }

    @Test
    void rejectedUpdateKeepsTheFilter() throws Exception {
        Fixture f = fixture();
        long id = f.post().getId();
        String query = Variant.BOTH.query(f);
        String form = page("/edit/" + id + "?" + query);

        String rejected = page(withHiddenFilter(update(f.post(), " ", f.category()), form));
        assertTrue(rejected.contains("data-field-error"), "validation error shown");
        assertEquals(f.word(), HtmlLinks.formValue(rejected, "search"));
        assertEquals(f.category().getId().toString(), HtmlLinks.formValue(rejected, "category"));
        assertEquals("/" + id + "?" + query, HtmlLinks.action(rejected, "cancel"));

        mockMvc.perform(withHiddenFilter(update(f.post(), f.post().getSubject(), f.category()), rejected))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/" + id + "?" + query));
    }

    @Test
    void theEditFormHasNoPreview() throws Exception {
        Fixture f = fixture();
        String form = page("/edit/" + f.post().getId() + "?" + Variant.BOTH.query(f));
        assertFalse(HtmlLinks.hasAction(form, "preview"));
        assertFalse(form.contains("Preview"), form);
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
        String form = page("/edit/" + f.post().getId() + "?" + query);
        assertStaysInTheApp(form);
        String updated = mockMvc.perform(withHiddenFilter(update(f.post(), f.post().getSubject(), f.category()), form))
            .andReturn().getResponse().getRedirectedUrl();
        assertTrue(updated.startsWith("/" + f.post().getId() + "?search=") && !updated.contains("//"), updated);
        String location = follow(HtmlLinks.deleteHref(show));
        assertTrue(location.startsWith("/posts?search=") && !location.contains("//"), location);
    }

    // --- helpers ---

    /** POST /edit for a post, as the edit form sends it (no filter fields). */
    private static MockHttpServletRequestBuilder update(Post post, String subject, Category category) {
        MockHttpServletRequestBuilder request = post("/edit").param("id", post.getId().toString())
            .param("date", post.getDate()).param("subject", subject).param("content", "Some content");
        return category == null ? request : request.param("categoryIds", category.getId().toString());
    }

    /** POST /add as the new-post form sends it (no filter fields). */
    private static MockHttpServletRequestBuilder publish(String subject, Category category) {
        MockHttpServletRequestBuilder request = post("/add").param("date", "2024-05-01")
            .param("subject", subject).param("content", "Some content");
        return category == null ? request : request.param("categoryIds", category.getId().toString());
    }

    private Post bySubject(String subject) {
        return postRepository.findAll().stream().filter(p -> subject.equals(p.getSubject())).findFirst().orElseThrow();
    }

    /** Adds the form's hidden search/category inputs, the way the browser submits them. */
    private static MockHttpServletRequestBuilder withHiddenFilter(MockHttpServletRequestBuilder request, String form) {
        for (String name : new String[] {"search", "category"}) {
            String value = HtmlLinks.formValue(form, name);
            if (value != null) {
                request.param(name, value);
            }
        }
        return request;
    }

    private static void assertStaysInTheApp(String html) {
        for (String href : HtmlLinks.allHrefs(html)) {
            assertTrue(href.equals("#main-pane") || href.startsWith("/") && !href.startsWith("//"), href);
        }
    }

    /** The list state for a filter that matches {@code count} posts. */
    private static void assertFilteredListState(String list, Variant variant, Fixture f, int count) {
        long categoryId = f.category().getId();
        boolean search = variant != Variant.CATEGORY;
        boolean category = variant != Variant.SEARCH;
        assertEquals(search ? f.word() : "", HtmlLinks.searchBoxValue(list));
        assertEquals(search, HtmlLinks.hasAction(list, "clear-search"), "clear (x) button");
        assertEquals(search, list.matches("(?s).*Found\\s*</span>\\s*<strong[^>]*>" + count + "</strong>.*"),
            "Found N result(s) line");
        assertEquals(category ? f.category().getName() : "All Posts", HtmlLinks.listHeading(list));
        assertEquals(List.of(category ? Long.toString(categoryId) : "all"),
            HtmlLinks.currentFolders(HtmlLinks.pane(list, "folders")), "highlighted folder");
    }

    /** Follows an already-encoded link that redirects, and returns the redirect target. */
    private String follow(String href) throws Exception {
        return mockMvc.perform(get(URI.create(href))).andExpect(status().is3xxRedirection())
            .andReturn().getResponse().getRedirectedUrl();
    }

    private void assertNoCategoryState(String html) {
        assertEquals(List.of("all"), HtmlLinks.currentFolders(HtmlLinks.pane(html, "folders")), "no highlighted category");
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

    // The row of a post.
    private static String row(String html, Post post) {
        int at = html.indexOf("data-post-row=\"" + post.getId() + "\"");
        assertTrue(at >= 0, "no row for " + post.getSubject());
        return html.substring(html.lastIndexOf('<', at), html.indexOf("</li>", at));
    }

    /** The Edit link of the post page, opened from its row. */
    private String editHref(String list, Post post) throws Exception {
        return HtmlLinks.action(page(HtmlLinks.rowHref(list, post.getId())), "edit");
    }
}
