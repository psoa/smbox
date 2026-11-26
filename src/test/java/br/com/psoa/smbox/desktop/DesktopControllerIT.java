package br.com.psoa.smbox.desktop;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.util.FileSystemUtils;

import br.com.psoa.smbox.PostRepository;
import br.com.psoa.smbox.SmboxPaths;
import br.com.psoa.smbox.model.ContentFormat;
import br.com.psoa.smbox.model.Post;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code POST /desktop/open-link} with a mock opener (no JavaFX), against a temp
 * {@code user.home} and DB.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext
class DesktopControllerIT {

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

    @MockitoBean
    private ExternalLinkOpener opener;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PostRepository postRepository;

    @AfterAll
    static void restoreHome() {
        System.setProperty("user.home", PREVIOUS_HOME);
        FileSystemUtils.deleteRecursively(TEMP_HOME.toFile());
    }

    private static MockHttpServletRequestBuilder openLink(String json) {
        return post("/desktop/open-link").contentType(MediaType.APPLICATION_JSON).content(json);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "0", "true", "yes"})
    void missingOrWrongHeaderIsForbidden(String header) throws Exception {
        MockHttpServletRequestBuilder request = openLink("{\"url\":\"https://example.com\"}");
        if (!header.isEmpty()) {
            request.header("X-Smbox", header);
        }
        mockMvc.perform(request).andExpect(status().isForbidden());
        mockMvc.perform(openLink("not json")).andExpect(status().isForbidden());
        verify(opener, never()).open(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"file:///etc/passwd", "javascript:alert(1)", "/delete/1", "//evil.example/", "", "ftp://x/"})
    void disallowedUrlIsNoContentAndNeverOpened(String url) throws Exception {
        mockMvc.perform(openLink("{\"url\":\"" + url + "\"}").header("X-Smbox", "1"))
            .andExpect(status().isNoContent());
        verify(opener, never()).open(any());
    }

    @Test
    void allowedUrlIsOpenedOnce() throws Exception {
        mockMvc.perform(openLink("{\"url\":\"https://example.com/docs\"}").header("X-Smbox", "1"))
            .andExpect(status().isNoContent());
        verify(opener, times(1)).open(URI.create("https://example.com/docs"));

        clearInvocations(opener);
        mockMvc.perform(openLink("{\"url\":\"mailto:me@example.com\"}").header("X-Smbox", "1"))
            .andExpect(status().isNoContent());
        verify(opener, times(1)).open(URI.create("mailto:me@example.com"));
    }

    @Test
    void openerFailureStillReturnsNoContent() throws Exception {
        doThrow(new IllegalStateException("no browser")).when(opener).open(any());
        mockMvc.perform(openLink("{\"url\":\"https://example.com\"}").header("X-Smbox", "1"))
            .andExpect(status().isNoContent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "{\"url\":", "[\"https://example.com\"]", "{}", "{\"url\":42}", "{\"link\":\"https://x\"}"})
    void malformedJsonIsBadRequest(String body) throws Exception {
        mockMvc.perform(openLink(body).header("X-Smbox", "1")).andExpect(status().isBadRequest());
        verify(opener, never()).open(any());
    }

    @Test
    void emptyBodyIsBadRequest() throws Exception {
        mockMvc.perform(post("/desktop/open-link").header("X-Smbox", "1")).andExpect(status().isBadRequest());
    }

    @Test
    void pagesLoadTheShellScript() throws Exception {
        Post post = new Post("2024-05-01", "Shell script", "[docs](https://example.com)");
        post.setContentFormat(ContentFormat.MARKDOWN);
        post = postRepository.save(post);

        String html = mockMvc.perform(get("/" + post.getId())).andExpect(status().isOk()).andReturn()
            .getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(html.contains("<script src=\"/js/smbox-shell.js\" defer></script>"), html);

        String script = mockMvc.perform(get("/js/smbox-shell.js")).andExpect(status().isOk()).andReturn()
            .getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(script.contains("/desktop/open-link") && script.contains("'X-Smbox': '1'"), script);
        assertTrue(!script.contains("alert(") && !script.contains("confirm(") && !script.contains("prompt("));
    }
}
