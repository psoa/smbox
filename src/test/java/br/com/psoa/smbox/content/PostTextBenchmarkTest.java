package br.com.psoa.smbox.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import br.com.psoa.smbox.model.ContentFormat;
import br.com.psoa.smbox.model.Post;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Design §2.2: 2,000 Markdown posts × 2,000 words. If listing or search takes over about
 * 150 ms, add an LRU in {@link PostTextService}. Excluded from {@code ./gradlew test};
 * run with {@code ./gradlew benchmark}. Reports timings, asserts no threshold.
 */
@Tag("benchmark")
class PostTextBenchmarkTest {

    private static final int POSTS = 2_000;
    private static final int WORDS = 2_000;

    @Test
    void listingAndSearch() {
        List<Post> posts = buildPosts();

        // Warm the JIT on a throw-away instance so its cache does not help the measured one.
        PostTextService warmUp = new PostTextService(new MarkdownService());
        for (int i = 0; i < 2; i++) {
            posts.forEach(warmUp::preview);
        }

        PostTextService service = new PostTextService(new MarkdownService());
        long coldListingMs = time(() -> posts.forEach(service::preview));
        long warmListingMs = time(() -> posts.forEach(service::preview));
        long[] hits = new long[1];
        long warmSearchMs = time(() -> hits[0] = posts.stream().filter(p -> service.matches(p, "needle")).count());

        System.out.printf("BENCHMARK posts=%d words=%d coldListing=%d ms warmListing=%d ms warmSearch=%d ms%n",
            POSTS, WORDS, coldListingMs, warmListingMs, warmSearchMs);
        assertEquals(POSTS / 100, hits[0]);
    }

    private static long time(Runnable action) {
        long start = System.nanoTime();
        action.run();
        return (System.nanoTime() - start) / 1_000_000;
    }

    private static List<Post> buildPosts() {
        String[] vocabulary = {"idea", "plan", "**bold**", "*soft*", "==mark==", "`code`", "[link](https://e.com)",
            "ação", "texto", "brainstorm", "~~old~~", "word"};
        Random random = new Random(42);
        List<Post> posts = new ArrayList<>(POSTS);
        for (int p = 0; p < POSTS; p++) {
            StringBuilder content = new StringBuilder("## Post ").append(p).append("\n\n");
            for (int w = 0; w < WORDS; w++) {
                content.append(vocabulary[random.nextInt(vocabulary.length)]);
                content.append(w % 100 == 99 ? "\n\n" : w % 20 == 19 ? "\n" : " ");
            }
            content.append("\n\n- [ ] task\n\n| A | B |\n| --- | --- |\n| 1 | 2 |\n");
            if (p % 100 == 0) {
                content.append("\nThe needle is here.\n");
            }
            Post post = new Post("2024-03-15", "Subject " + p, content.toString());
            post.setId((long) p + 1);
            post.setContentFormat(ContentFormat.MARKDOWN);
            posts.add(post);
        }
        return posts;
    }
}
