package br.com.psoa.smbox;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import java.util.Properties;

import br.com.psoa.smbox.model.Category;
import br.com.psoa.smbox.model.Post;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Language-switch guard and the in-page dialog (design step 10), including Delete, which used a
 * confirm() that the WebView never shows. Temp {@code user.home} and DB.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext
class LangSwitchGuardIT {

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

    @ParameterizedTest
    @CsvSource({"/posts, en", "/posts, pt", "/add, en", "/add, pt", "/{post}, en", "/edit/{post}, pt",
        "/categories, en", "/categories/add, pt", "/categories/{category}, en", "/categories/edit/{category}, pt"})
    void everyPageCarriesTheSwitcherAndBothDialogs(String path, String lang) throws Exception {
        String url = path.replace("{post}", postRepository.save(new Post("2024-05-01", "Any", "text")).getId().toString())
            .replace("{category}", categoryRepository.save(new Category("Any", "")).getId().toString());
        String html = page(url + "?lang=" + lang);

        assertFalse(html.contains("??"), "unresolved message key");
        assertTrue(html.contains("<html lang=\"" + lang + "\""));
        assertTrue(html.contains("data-lang-switch=\"en\""));
        assertTrue(html.contains("data-lang-switch=\"pt\""));
        assertTrue(html.contains("<script src=\"/js/dialog.js\" defer></script>"));
        assertTrue(html.contains("<script src=\"/js/lang-guard.js\" defer></script>"));

        Properties messages = messages(lang);
        assertDialog(html, "lang-switch-dialog", messages,
            "lang.switch.title", "lang.switch.body", "lang.switch.stay", "lang.switch.anyway");
        assertDialog(html, "leave-dialog", messages, "leave.title", "leave.body", "leave.stay", "leave.discard");
    }

    private static void assertDialog(String html, String id, Properties messages, String... keys) {
        String dialog = element(html, "id=\"" + id + "\"");
        assertTrue(dialog.contains("data-dialog hidden"), "rendered hidden");
        assertTrue(dialog.contains("role=\"dialog\"") && dialog.contains("aria-modal=\"true\""));
        assertTrue(dialog.contains("aria-labelledby=\"" + id + "-title\""));
        assertTrue(dialog.contains("aria-describedby=\"" + id + "-body\""));
        String text = HtmlUtils.htmlUnescape(dialog);
        for (String key : keys) {
            assertTrue(text.contains(messages.getProperty(key)), key);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pt"})
    void deleteUsesTheDialogInsteadOfConfirm(String lang) throws Exception {
        Post post = postRepository.save(new Post("2024-05-01", "To delete", "content"));
        Category category = categoryRepository.save(new Category("Doomed", ""));
        Properties messages = messages(lang);

        String postPage = page("/" + post.getId() + "?lang=" + lang);
        assertDeleteDialog(postPage, "/delete/" + post.getId(), messages.getProperty("post.delete.confirm"), messages);

        String categoryPage = page("/categories/" + category.getId() + "?lang=" + lang);
        assertDeleteDialog(categoryPage, "/categories/delete/" + category.getId(),
            messages.getProperty("category.delete.confirm"), messages);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/js/lang-guard.js", "/js/dialog.js", "/js/editor-page.js", "/js/panes.js"})
    void scriptsAreServedWithoutNativeDialogs(String url) throws Exception {
        String script = page(url);
        assertFalse(script.contains("alert(") || script.contains("confirm(") || script.contains("prompt("), url);
    }

    @Test
    void editorPageRegistersTheDirtyCheck() throws Exception {
        assertTrue(page("/js/editor-page.js").contains("window.smboxDirty"));
        assertTrue(page("/js/lang-guard.js").contains("data-lang-switch"));
    }

    private void assertDeleteDialog(String html, String href, String question, Properties messages) {
        assertFalse(html.contains("??"));
        assertFalse(html.contains("confirm("), "no native confirm()");
        assertTrue(html.contains("href=\"" + href + "\" data-confirm-dialog=\"delete-dialog\""), html);
        String dialog = HtmlUtils.htmlUnescape(element(html, "id=\"delete-dialog\""));
        assertTrue(dialog.contains(question), question);
        assertTrue(dialog.contains(messages.getProperty("action.cancel")));
        assertTrue(dialog.contains(messages.getProperty("action.delete")));
    }

    // The dialog from its root <div> to the end of its confirm button, its last element.
    private static String element(String html, String marker) {
        int at = html.indexOf(marker);
        assertTrue(at >= 0, "missing " + marker);
        int start = html.lastIndexOf("<div", at);
        int confirm = html.indexOf("data-dialog-confirm", at);
        assertTrue(confirm > at, "dialog without a confirm button");
        return html.substring(start, html.indexOf("</button>", confirm) + "</button>".length());
    }

    private String page(String url) throws Exception {
        return mockMvc.perform(get(url)).andExpect(status().isOk()).andReturn().getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    }

    private static Properties messages(String lang) throws IOException {
        Properties properties = new Properties();
        String file = lang.equals("pt") ? "/messages_pt.properties" : "/messages.properties";
        try (InputStream in = LangSwitchGuardIT.class.getResourceAsStream(file)) {
            properties.load(in);
        }
        return properties;
    }
}
