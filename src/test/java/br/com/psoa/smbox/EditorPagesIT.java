package br.com.psoa.smbox;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

import br.com.psoa.smbox.model.Post;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The add and edit pages carry the rich editor (design step 9) in English and Portuguese,
 * against a temp {@code user.home} and DB.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext
class EditorPagesIT {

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

    private static final String[] COMMANDS = {"h2", "h3", "bold", "toggleItalic", "strike", "highlight", "code", "link",
        "bullet", "ordered", "checklist", "quote", "codeblock", "insertTable", "clear",
        "addRow", "removeRow", "addCol", "removeCol", "deleteTable"};

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", SmboxPaths::jdbcUrl);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PostRepository postRepository;

    @AfterAll
    static void restoreHome() {
        System.setProperty("user.home", PREVIOUS_HOME);
        FileSystemUtils.deleteRecursively(TEMP_HOME.toFile());
    }

    @ParameterizedTest
    @CsvSource({"add, en", "add, pt", "edit, en", "edit, pt"})
    void formPagesCarryTheEditor(String page, String lang) throws Exception {
        String url = "/add";
        if (page.equals("edit")) {
            Post post = postRepository.save(new Post("2024-03-15", "Legacy", "- legacy line"));
            url = "/edit/" + post.getId();
        }
        String html = mockMvc.perform(get(url).param("lang", lang)).andExpect(status().isOk()).andReturn()
            .getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertFalse(html.contains("??"), "unresolved message key in " + url);
        assertTrue(html.contains("<div class=\"smbox-editor\" data-editor hidden"), "editor starts hidden");
        assertTrue(html.contains("role=\"toolbar\""));
        for (String command : COMMANDS) {
            assertTrue(html.contains("data-cmd=\"" + command + "\""), "toolbar button " + command);
        }
        assertFalse(html.contains("data-cmd=\"toggleHeaderRow\""), "no header toggle");
        assertTrue(html.contains("<script src=\"/js/editor.bundle.js\" defer></script>"));
        assertTrue(html.contains("<script src=\"/js/editor-page.js\" defer></script>"));
        int textarea = html.indexOf("<textarea id=\"content\"");
        assertTrue(textarea >= 0, "textarea kept");
        String textareaTag = html.substring(textarea, html.indexOf('>', textarea));
        assertTrue(textareaTag.contains("name=\"content\"") && textareaTag.contains("required"), textareaTag);
        if (page.equals("edit")) {
            assertTrue(html.contains("\\- legacy line"), "legacy content converted for the editor");
        }

        // Every editor.* message is rendered in this language.
        Properties messages = messages(lang);
        String unescaped = HtmlUtils.htmlUnescape(html);
        for (String key : messages.stringPropertyNames()) {
            if (key.startsWith("editor.")) {
                assertTrue(unescaped.contains(messages.getProperty(key)), key + " (" + lang + ") not rendered");
            }
        }
        assertTrue(unescaped.contains(messages.getProperty("validation.content.required")), "empty-content message");
    }

    @ParameterizedTest
    @CsvSource({"/js/editor.bundle.js, SmboxEditor", "/js/editor-page.js, createEditor"})
    void scriptsAreServed(String url, String marker) throws Exception {
        String body = mockMvc.perform(get(url)).andExpect(status().isOk()).andReturn().getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
        assertTrue(body.contains(marker));
        assertFalse(body.contains("prompt(") || body.contains("alert(") || body.contains("confirm("), url);
    }

    private static Properties messages(String lang) throws IOException {
        Properties properties = new Properties();
        String file = lang.equals("pt") ? "/messages_pt.properties" : "/messages.properties";
        try (InputStream in = EditorPagesIT.class.getResourceAsStream(file)) {
            properties.load(in);
        }
        return properties;
    }
}
