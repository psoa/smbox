package br.com.psoa.smbox;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.FileSystemUtils;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import br.com.psoa.smbox.model.Category;
import br.com.psoa.smbox.model.Post;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Criterion 19 of keep-list-filter against the real embedded Tomcat, not MockMvc: Tomcat decodes a
 * query string under form rules ('+' is a space) and decodes the Update form body itself, which
 * MockMvc does not. Every link and redirect is followed byte for byte, as the WebView would.
 * Temp {@code user.home} and DB.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext
class ListFilterOverHttpIT {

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

    private final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    @LocalServerPort
    private int port;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @AfterEach
    void backToEnglish() throws Exception {
        assertEquals(200, send(get("/posts?lang=en")).statusCode());
    }

    @AfterAll
    static void restoreHome() {
        System.setProperty("user.home", PREVIOUS_HOME);
        FileSystemUtils.deleteRecursively(TEMP_HOME.toFile());
    }

    static Stream<String> terms() {
        return Stream.of("R&D 100% #1", "ação + reação", "a+b", "\"quoted\" it's a=b?c/d", " padded term ",
            "   ", "50%25 off", "{x} [y] |z| <tag>", "lorem ipsum ação ".repeat(60));
    }

    @ParameterizedTest
    @MethodSource("terms")
    void specialCharactersSurviveEveryFlowOnARealServer(String term) throws Exception {
        String word = "w" + UUID.randomUUID().toString().replace("-", "");
        Category category = categoryRepository.save(new Category("Cat " + word, ""));
        Post post = postIn(category, "a" + term + "b " + word);
        Post doomed = postIn(category, "a" + term + "b doomed " + word);
        String typed = "/posts?search=" + URLEncoder.encode(term, StandardCharsets.UTF_8)
            + "&category=" + category.getId();

        // The list as the search box submits it (form encoding: space -> '+').
        String original = page(typed);
        assertEquals(term, HtmlLinks.searchBoxValue(original));
        List<String> results = cardTitles(original);
        assertEquals(2, results.size(), results.toString());

        // card -> post -> Back to posts
        String back = backHref(page(titleHref(card(original, post))));
        String list = page(back);
        assertEquals(term, HtmlLinks.searchBoxValue(list));
        assertEquals(results, cardTitles(list));

        // card Edit -> Update (the form body is sent the way a browser sends it)
        String form = page(cardEditHref(card(original, post)));
        assertEquals(term, HtmlLinks.hiddenValue(form, "search"));
        HttpResponse<String> updated = send(HttpRequest.newBuilder(uri("/edit"))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(formBody(
                "id", post.getId().toString(), "date", post.getDate(), "subject", post.getSubject(),
                "content", "Some content", "categoryIds", category.getId().toString(),
                "search", HtmlLinks.hiddenValue(form, "search"), "category", HtmlLinks.hiddenValue(form, "category"))))
            .build());
        assertEquals(302, updated.statusCode());
        list = page(location(updated));
        assertEquals(term, HtmlLinks.searchBoxValue(list));
        assertEquals(results, cardTitles(list));

        // Language switch on the filtered list
        String portuguese = page(HtmlLinks.langHref(list, "pt"));
        assertTrue(portuguese.contains("<html lang=\"pt\""));
        assertEquals(term, HtmlLinks.searchBoxValue(portuguese));
        assertEquals(results, cardTitles(portuguese));

        // Delete -> filtered list
        HttpResponse<String> deleted = send(get(HtmlLinks.deleteHref(page(titleHref(card(original, doomed))))));
        assertEquals(302, deleted.statusCode());
        assertFalse(postRepository.existsById(doomed.getId()));
        list = page(location(deleted));
        assertEquals(term, HtmlLinks.searchBoxValue(list));
        assertEquals(List.of(results.get(results.indexOf(titleHref(card(original, post))))), cardTitles(list));
    }

    // --- helpers ---

    private Post postIn(Category category, String subject) {
        Post post = new Post("2024-05-01", subject, "Some content");
        post.setCategories(Set.of(category));
        return postRepository.save(post);
    }

    private URI uri(String pathAndQuery) {
        return URI.create("http://127.0.0.1:" + port + pathAndQuery);
    }

    private HttpRequest get(String pathAndQuery) {
        return HttpRequest.newBuilder(uri(pathAndQuery)).GET().build();
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private String page(String pathAndQuery) throws Exception {
        HttpResponse<String> response = send(get(pathAndQuery));
        assertEquals(200, response.statusCode(), pathAndQuery);
        return response.body();
    }

    /** The redirect target as an in-app path (Tomcat may make it absolute). */
    private String location(HttpResponse<String> response) {
        String location = response.headers().firstValue("Location").orElseThrow();
        String origin = "http://127.0.0.1:" + port;
        String path = location.startsWith(origin) ? location.substring(origin.length()) : location;
        assertTrue(path.startsWith("/posts?search=") && !path.startsWith("//"), location);
        return path;
    }

    private static String formBody(String... pairs) {
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < pairs.length; i += 2) {
            if (body.length() > 0) {
                body.append('&');
            }
            body.append(pairs[i]).append('=').append(URLEncoder.encode(pairs[i + 1], StandardCharsets.UTF_8));
        }
        return body.toString();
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

    private static String cardEditHref(String card) {
        return HtmlLinks.href(card, "href=\"([^\"]*)\" class=\"inline-flex");
    }

    private static String backHref(String show) {
        return HtmlLinks.href(show, "href=\"([^\"]*)\" class=\"inline-flex items-center gap-2 text-sm font-medium text-gray-600");
    }
}
