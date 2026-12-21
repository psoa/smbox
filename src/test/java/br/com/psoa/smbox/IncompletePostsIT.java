package br.com.psoa.smbox;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.FileSystemUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Posts created through the REST API without a title, content or valid date must not break the pages
 * that show them (feature email-layout, criterion 42). Temp {@code user.home} and DB.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext
class IncompletePostsIT {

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

    // The temp database only: each case must fail or pass because of its own post.
    @BeforeEach
    void onlyThisTestsPosts() {
        postRepository.deleteAll();
    }

    @AfterAll
    static void restoreHome() {
        System.setProperty("user.home", PREVIOUS_HOME);
        FileSystemUtils.deleteRecursively(TEMP_HOME.toFile());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"date\":\"2024-05-01\",\"content\":\"no title\"}",
        "{\"date\":\"2024-05-01\",\"subject\":\"no content\"}",
        "{\"subject\":\"no date\",\"content\":\"words\"}",
        "{\"date\":\"soon\",\"subject\":\"bad date\",\"content\":\"text\"}",
        "{\"contentFormat\":\"MARKDOWN\"}"
    })
    void everyPageOpensWithAnIncompletePost(String json) throws Exception {
        String id = create(json);

        page("/posts");
        page("/posts?search=x");
        page("/" + id);
        page("/edit/" + id);
        // The list is beside every post page, with a row for the incomplete post.
        for (String url : new String[] {"/posts", "/" + id, "/edit/" + id, "/add"}) {
            assertTrue(HtmlLinks.rows(page(url)).contains("/" + id), url);
        }
    }

    @Test
    void anInvalidDateIsShownAsStored() throws Exception {
        create("{\"date\":\"soon\",\"subject\":\"bad date\",\"content\":\"text\"}");

        assertTrue(page("/posts").contains(">soon<"));
        assertTrue(page("/add").contains(">soon<"));
    }

    /** Creates a post through the REST API and returns its id. */
    private String create(String json) throws Exception {
        String location = mockMvc.perform(post("/api").contentType(MediaType.APPLICATION_JSON).content(json))
            .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        return location.substring(location.lastIndexOf('/') + 1);
    }

    private String page(String url) throws Exception {
        return mockMvc.perform(get(url)).andExpect(status().isOk()).andReturn().getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    }
}
