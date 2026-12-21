package br.com.psoa.smbox.content;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;

import br.com.psoa.smbox.model.Post;

/**
 * Preview, search and rendering for a post, by content format. PLAIN (or null) posts keep
 * today's behaviour exactly; MARKDOWN posts work on the visible text, never the markup.
 */
@Service
public class PostTextService {

    static final int PREVIEW_LENGTH = 200;
    static final int CACHE_SIZE = 4_096;

    private final MarkdownService markdownService;

    // Visible text of saved Markdown posts, keyed by (id, content hash, length) so an edit
    // never returns stale text. Parsing every post on each list/search was ~2 s for the
    // design benchmark (2,000 posts × 2,000 words); see PostTextBenchmarkTest.
    private final Map<CacheKey, String> visibleTextCache = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<CacheKey, String> eldest) {
            return size() > CACHE_SIZE;
        }
    };

    private record CacheKey(Long id, int contentHash, int length) {}

    public PostTextService(MarkdownService markdownService) {
        this.markdownService = markdownService;
    }

    /** Sanitised HTML for a MARKDOWN post. PLAIN posts are shown with {@code th:text} instead. */
    public String renderedHtml(Post post) {
        return markdownService.render(post.getContent());
    }

    /**
     * What the edit form shows: stored Markdown as is, or a legacy post converted lazily.
     * Nothing is written; the post only becomes MARKDOWN when the form is saved.
     */
    public String editorMarkdown(Post post) {
        if (post.isMarkdown()) {
            return post.getContent() == null ? "" : post.getContent();
        }
        return PlainTextToMarkdown.convert(post.getContent());
    }

    /** True when Markdown has no visible text (empty, or formatting / empty table / empty task only). */
    public boolean isBlankMarkdown(String markdown) {
        return VisibleTextExtractor.isBlank(markdownService.parse(markdown));
    }

    public String visibleText(Post post) {
        if (!post.isMarkdown()) {
            return post.getContent() == null ? "" : post.getContent();
        }
        String content = post.getContent() == null ? "" : post.getContent();
        if (post.getId() == null) {
            return VisibleTextExtractor.extract(markdownService.parse(content));
        }
        CacheKey key = new CacheKey(post.getId(), content.hashCode(), content.length());
        synchronized (visibleTextCache) {
            String cached = visibleTextCache.get(key);
            if (cached != null) {
                return cached;
            }
        }
        String text = VisibleTextExtractor.extract(markdownService.parse(content));
        synchronized (visibleTextCache) {
            visibleTextCache.put(key, text);
        }
        return text;
    }

    public String preview(Post post) {
        if (!post.isMarkdown()) {
            // Exactly the list.html logic used before Markdown existed.
            String content = post.getContent() == null ? "" : post.getContent();
            return content.length() > PREVIEW_LENGTH ? content.substring(0, PREVIEW_LENGTH) + "..." : content;
        }
        return collapsedPreview(visibleText(post));
    }

    // Collapses whitespace (U+00A0 included) and cuts at PREVIEW_LENGTH code points, scanning
    // only as far as needed. Never splits a surrogate pair.
    static String collapsedPreview(String text) {
        StringBuilder out = new StringBuilder(PREVIEW_LENGTH + 3);
        int codePoints = 0;
        boolean pendingSpace = false;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isWhitespace(cp) || cp == ' ') {
                pendingSpace = out.length() > 0;
                continue;
            }
            int needed = pendingSpace ? 2 : 1;
            if (codePoints + needed > PREVIEW_LENGTH) {
                return out.append("...").toString();
            }
            if (pendingSpace) {
                out.append(' ');
                pendingSpace = false;
            }
            out.appendCodePoint(cp);
            codePoints += needed;
        }
        return out.toString();
    }

    /** Search as on the post list: subject, content (visible text for Markdown) and ISO date. */
    public boolean matches(Post post, String search) {
        if (search == null || search.trim().isEmpty()) {
            return true;
        }
        // Posts created through /api may lack any of these fields.
        String subject = post.getSubject() == null ? "" : post.getSubject();
        String date = post.getDate() == null ? "" : post.getDate();
        if (!post.isMarkdown()) {
            return subject.toLowerCase().contains(search.toLowerCase())
                || visibleText(post).toLowerCase().contains(search.toLowerCase())
                || date.contains(search);
        }
        String needle = Normalizer.normalize(search, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        return subject.toLowerCase(Locale.ROOT).contains(needle)
            || visibleText(post).toLowerCase(Locale.ROOT).contains(needle)
            || date.contains(search);
    }
}
