package br.com.psoa.smbox;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.util.FileSystemUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full context against a temp {@code user.home}: the DB, log and settings file all live there,
 * never in the real {@code ~/smbox}. RANDOM_PORT because {@code SmboxApplication.onReady}
 * needs a real web server.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@DirtiesContext
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class LocalePersistenceIT {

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

    @Value("${spring.datasource.url}")
    private String datasourceUrl;

    // @DirtiesContext closes the context after this; deletion is best effort (open files on Windows).
    @AfterAll
    static void restoreHome() {
        System.setProperty("user.home", PREVIOUS_HOME);
        FileSystemUtils.deleteRecursively(TEMP_HOME.toFile());
    }

    @Test
    @Order(1)
    void usesATempDatabaseAndStartsInEnglish() throws Exception {
        assertTrue(datasourceUrl.contains(TEMP_HOME.toString().replace('\\', '/')), datasourceUrl);

        String html = getPosts("/posts");
        assertTrue(html.contains("No posts yet"), html);
        assertTrue(html.contains("<html lang=\"en\""), html);
    }

    @Test
    @Order(2)
    void langParamSwitchesToPortugueseAndPersists() throws Exception {
        String html = getPosts("/posts?lang=pt");
        assertTrue(html.contains("Nenhum post ainda"), html);
        assertTrue(html.contains("<html lang=\"pt\""), html);

        // MockMvc keeps no cookies between requests, so only the server-side setting remains.
        String next = getPosts("/posts");
        assertTrue(next.contains("Nenhum post ainda"), next);
        assertTrue(next.contains("<html lang=\"pt\""), next);

        assertEquals("pt", readSettings().getProperty("locale"));
    }

    @Test
    @Order(3)
    void unsupportedLangIsIgnored() throws Exception {
        String html = getPosts("/posts?lang=fr");
        assertTrue(html.contains("Nenhum post ainda"), html);
        assertEquals("pt", readSettings().getProperty("locale"));
    }

    @Test
    @Order(4)
    void langEnSwitchesBackEvenWhenTheSystemLocaleIsPortuguese() throws Exception {
        Locale previous = Locale.getDefault();
        Locale.setDefault(Locale.of("pt", "BR"));
        try {
            String html = getPosts("/posts?lang=en");
            assertTrue(html.contains("No posts yet"), html);
            assertTrue(html.contains("<html lang=\"en\""), html);

            String next = getPosts("/posts");
            assertTrue(next.contains("No posts yet"), next);
        } finally {
            Locale.setDefault(previous);
        }
        assertEquals("en", readSettings().getProperty("locale"));
    }

    private String getPosts(String url) throws Exception {
        MvcResult result = mockMvc.perform(get(url)).andExpect(status().isOk()).andReturn();
        assertNull(result.getResponse().getCookie("smbox-locale"));
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static Properties readSettings() throws IOException {
        Properties props = new Properties();
        try (var in = Files.newBufferedReader(SmboxPaths.settingsFile(), StandardCharsets.UTF_8)) {
            props.load(in);
        }
        return props;
    }
}
