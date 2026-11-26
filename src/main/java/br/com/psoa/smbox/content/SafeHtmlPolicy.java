package br.com.psoa.smbox.content;

import java.util.List;
import java.util.regex.Pattern;

import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;

/**
 * Last line of defence for rendered Markdown: an OWASP allowlist applied on every render.
 * Links must be absolute http(s) or mailto; relative URLs (e.g. {@code /delete/5}) are refused,
 * and a link that loses its href is unwrapped to its text.
 */
public final class SafeHtmlPolicy {

    private static final Pattern LINK_HREF = Pattern.compile("^(?i)(https?:|mailto:).*", Pattern.DOTALL);
    private static final Pattern ALIGN = Pattern.compile("^(left|center|right)$");
    private static final Pattern NUMBER = Pattern.compile("^\\d{1,9}$");
    private static final Pattern TASK_CLASS =
        Pattern.compile("^(task-box|task-item|task-done|task-list)( (task-box|task-item|task-done|task-list))*$");
    private static final Pattern CODE_CLASS = Pattern.compile("^language-[A-Za-z0-9_+#.-]{1,40}$");
    private static final Pattern REL = Pattern.compile("^noopener noreferrer$");
    private static final Pattern ROLE = Pattern.compile("^checkbox$");
    private static final Pattern BOOLEAN = Pattern.compile("^(true|false)$");

    private static final PolicyFactory POLICY = new HtmlPolicyBuilder()
        .allowElements("p", "br", "hr", "h2", "h3", "h4", "h5", "h6", "strong", "em", "del", "s", "mark",
            "code", "pre", "blockquote", "ul", "ol", "li", "table", "thead", "tbody", "tr", "th", "td", "span")
        .allowElements((name, attrs) -> "h2", "h1")
        .allowElements((name, attrs) -> hasAttribute(attrs, "href") ? name : null, "a")
        .allowUrlProtocols("http", "https", "mailto")
        .allowAttributes("href").matching(LINK_HREF).onElements("a")
        .allowAttributes("rel").matching(REL).onElements("a")
        .allowAttributes("align").matching(ALIGN).onElements("th", "td")
        .allowAttributes("start").matching(NUMBER).onElements("ol")
        .allowAttributes("class").matching(TASK_CLASS).onElements("ul", "li", "span")
        .allowAttributes("class").matching(CODE_CLASS).onElements("code")
        .allowAttributes("role").matching(ROLE).onElements("span")
        .allowAttributes("aria-checked", "aria-disabled").matching(BOOLEAN).onElements("span")
        .toFactory();

    private SafeHtmlPolicy() {}

    public static String sanitize(String html) {
        return POLICY.sanitize(html);
    }

    private static boolean hasAttribute(List<String> attrs, String name) {
        for (int i = 0; i < attrs.size(); i += 2) {
            if (attrs.get(i).equals(name)) {
                return true;
            }
        }
        return false;
    }
}
