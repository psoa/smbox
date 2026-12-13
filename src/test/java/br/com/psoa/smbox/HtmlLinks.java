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
}
