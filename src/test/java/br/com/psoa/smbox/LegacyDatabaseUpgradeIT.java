package br.com.psoa.smbox;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import br.com.psoa.smbox.model.ContentFormat;
import br.com.psoa.smbox.model.Post;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A pre-contentFormat database (built with raw JDBC in a temp dir) gets the new column from
 * {@code ddl-auto=update} with its rows untouched. Never touches the real {@code ~/smbox}.
 */
@SpringBootTest
@DirtiesContext
class LegacyDatabaseUpgradeIT {

    private static final List<String> ORIGINAL_ROWS = List.of(
        "1|2023-01-02|First|line one\nline two",
        "2|2024-03-15|Second|- not a list\n# not a heading"
    );

    @TempDir
    static Path tempHome;

    private static String previousHome;

    @Autowired
    private PostRepository postRepository;

    // @BeforeAll runs before the Spring context is created (on the first test instance).
    @BeforeAll
    static void createLegacyDatabase() throws Exception {
        previousHome = System.getProperty("user.home");
        System.setProperty("user.home", tempHome.toString());
        SmboxPaths.ensureDirectories();

        try (Connection conn = DriverManager.getConnection(SmboxPaths.jdbcUrl());
             Statement st = conn.createStatement()) {
            st.execute("create table post (post_id integer, post_content TEXT, post_date varchar(255), "
                + "post_subject varchar(255), primary key (post_id))");
            st.execute("create table category (category_id integer, category_description varchar(255), "
                + "category_name varchar(255), primary key (category_id))");
            st.execute("create table post_category (post_id bigint not null, category_id bigint not null, "
                + "primary key (post_id, category_id))");
            st.execute("insert into post values (1, 'line one\nline two', '2023-01-02', 'First')");
            st.execute("insert into post values (2, '- not a list\n# not a heading', '2024-03-15', 'Second')");
        }
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", SmboxPaths::jdbcUrl);
    }

    @AfterAll
    static void restoreHome() {
        System.setProperty("user.home", previousHome);
    }

    @Test
    void columnIsAddedAndExistingRowsAreUntouched() throws Exception {
        try (Connection conn = DriverManager.getConnection(SmboxPaths.jdbcUrl());
             Statement st = conn.createStatement()) {
            List<String> columns = new ArrayList<>();
            try (ResultSet rs = st.executeQuery("pragma table_info(post)")) {
                while (rs.next()) {
                    columns.add(rs.getString("name"));
                }
            }
            assertTrue(columns.contains("post_content_format"), columns.toString());

            List<String> rows = new ArrayList<>();
            try (ResultSet rs = st.executeQuery(
                    "select post_id, post_date, post_subject, post_content, post_content_format "
                        + "from post where post_id <= 2 order by post_id")) {
                while (rs.next()) {
                    rows.add(rs.getLong(1) + "|" + rs.getString(2) + "|" + rs.getString(3) + "|" + rs.getString(4));
                    assertNull(rs.getString(5));
                }
            }
            assertEquals(ORIGINAL_ROWS, rows);

            try (ResultSet rs = st.executeQuery("select sql from sqlite_master where type = 'table' and name = 'post'")) {
                assertTrue(rs.next());
                String ddl = rs.getString(1);
                assertTrue(ddl.contains("post_content_format"), ddl);
                assertFalse(ddl.toLowerCase(Locale.ROOT).contains("check"), ddl);
            }
        }
    }

    @Test
    void legacyRowsLoadAsNullFormatAndNewFormatsPersist() {
        Post legacy = postRepository.findById(1L).orElseThrow();
        assertNull(legacy.getContentFormat());
        assertFalse(legacy.isMarkdown());

        Post post = new Post("2024-05-01", "New", "**bold**");
        post.setContentFormat(ContentFormat.MARKDOWN);
        Long id = postRepository.save(post).getId();
        assertTrue(postRepository.findById(id).orElseThrow().isMarkdown());
    }
}
