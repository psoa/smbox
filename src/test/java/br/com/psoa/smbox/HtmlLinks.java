package br.com.psoa.smbox;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.web.util.HtmlUtils;

import static org.junit.jupiter.api.Assertions.fail;

/**
 * Reads links and form values out of rendered pages. Every value is HTML-unescaped (Thymeleaf
 * writes {@code &} as {@code &amp;} in attributes), so it can be compared with a URL or followed with
 * {@code get(URI.create(href))}.
 */
final class HtmlLinks {

    private static final Pattern ANY_HREF = Pattern.compile("href=\"([^\"]*)\"");

    private HtmlLinks() {}

    /** Group 1 of the first match of {@code regex} (DOTALL), unescaped. Fails when nothing matches. */
    static String href(String html, String regex) {
        Matcher matcher = Pattern.compile(regex, Pattern.DOTALL).matcher(html);
        if (!matcher.find()) {
            fail("no match for " + regex);
        }
        return HtmlUtils.htmlUnescape(matcher.group(1));
    }

    static String langHref(String html, String lang) {
        return href(html, "href=\"([^\"]*)\" data-lang-switch=\"" + lang + "\"");
    }

    static String deleteHref(String html) {
        return href(html, "href=\"([^\"]*)\" data-confirm-dialog=\"delete-dialog\"");
    }

    /** The value of the list's search box. */
    static String searchBoxValue(String html) {
        return href(html, "name=\"search\"[^>]*?value=\"([^\"]*)\"");
    }

    /** The value of a hidden input, or null when there is none. */
    static String hiddenValue(String html, String name) {
        Matcher matcher = Pattern.compile("type=\"hidden\" name=\"" + Pattern.quote(name) + "\" value=\"([^\"]*)\"")
            .matcher(html);
        return matcher.find() ? HtmlUtils.htmlUnescape(matcher.group(1)) : null;
    }

    /** The value of a hidden input of the post form. The list's search form has a category too. */
    static String formValue(String html, String name) {
        return hiddenValue(pane(html, "reading"), name);
    }

    static boolean hasHref(String html, String url) {
        return allHrefs(html).contains(url);
    }

    static List<String> allHrefs(String html) {
        List<String> hrefs = new ArrayList<>();
        Matcher matcher = ANY_HREF.matcher(html);
        while (matcher.find()) {
            hrefs.add(HtmlUtils.htmlUnescape(matcher.group(1)));
        }
        return hrefs;
    }

    // --- data-* hooks (docs/features/email-layout/plan.md, D1) ---

    /** The {@code href} of the first tag with this {@code data-action}. */
    static String action(String html, String name) {
        List<String> tags = tagsWith(html, "data-action=\"" + Pattern.quote(name) + "\"");
        if (tags.isEmpty()) {
            fail("no data-action " + name);
        }
        return attribute(tags.get(0), "href");
    }

    static boolean hasAction(String html, String name) {
        return !tagsWith(html, "data-action=\"" + Pattern.quote(name) + "\"").isEmpty();
    }

    /** The {@code href} of every post row, in page order. */
    static List<String> rows(String html) {
        return tagsWith(html, "data-post-row=\"").stream().map(tag -> attribute(tag, "href")).toList();
    }

    /** The {@code href} of the row of this post. */
    static String rowHref(String html, Long id) {
        List<String> tags = tagsWith(html, "data-post-row=\"" + id + "\"");
        if (tags.isEmpty()) {
            fail("no row for post " + id);
        }
        return attribute(tags.get(0), "href");
    }

    /** The title shown in the row of this post. */
    static String rowTitle(String html, Long id) {
        String row = html.substring(indexOfTag(html, "data-post-row=\"" + id + "\""));
        String title = row.substring(indexOfTag(row, "data-row-title"));
        return HtmlUtils.htmlUnescape(title.substring(title.indexOf('>') + 1, title.indexOf("</")));
    }

    /** The heading of the post list: the category's name, "All Posts" or "Unknown category". */
    static String listHeading(String html) {
        return href(html, "data-list-heading[^>]*>([^<]*)<");
    }

    /** The post id of the highlighted row, or null when no row is. Fails when there are several. */
    static String currentRow(String html) {
        List<String> current = tagsWith(html, "data-post-row=\"").stream()
            .filter(tag -> tag.contains("aria-current=\"true\"")).map(tag -> attribute(tag, "data-post-row")).toList();
        if (current.size() > 1) {
            fail("several current rows: " + current);
        }
        return current.isEmpty() ? null : current.get(0);
    }

    /** The {@code data-folder} of every highlighted folder, in page order. */
    static List<String> currentFolders(String html) {
        return tagsWith(html, "data-folder=\"").stream()
            .filter(tag -> tag.contains("aria-current=\"true\"")).map(tag -> attribute(tag, "data-folder")).toList();
    }

    /** The {@code href} of a folder: a category id or {@code all}. */
    static String folderHref(String html, String folder) {
        List<String> tags = tagsWith(html, "data-folder=\"" + folder + "\"");
        if (tags.isEmpty()) {
            fail("no folder " + folder);
        }
        return attribute(tags.get(0), "href");
    }

    /** From the tag with this {@code data-pane} to the next pane (or the end of the page). */
    static String pane(String html, String name) {
        int start = indexOfTag(html, "data-pane=\"" + name + "\"");
        int next = html.indexOf("data-pane=\"", html.indexOf('>', start));
        return html.substring(start, next < 0 ? html.length() : html.lastIndexOf('<', next));
    }

    private static int indexOfTag(String html, String hook) {
        int at = html.indexOf(hook);
        if (at < 0) {
            fail("no " + hook);
        }
        return html.lastIndexOf('<', at);
    }

    // Thymeleaf writes '>' as &gt; in attribute values, so [^>]* never leaves the tag.
    private static List<String> tagsWith(String html, String hookRegex) {
        List<String> tags = new ArrayList<>();
        Matcher matcher = Pattern.compile("<[a-z][^>]*\\s" + hookRegex + "[^>]*>").matcher(html);
        while (matcher.find()) {
            tags.add(matcher.group());
        }
        return tags;
    }

    private static String attribute(String tag, String name) {
        return href(tag, "\\s" + name + "=\"([^\"]*)\"");
    }
}
