package br.com.psoa.smbox;

import java.util.regex.Pattern;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;

/**
 * The EN/PT links of the language switcher: the current page (when it is a GET page that can be
 * reloaded) with the list filter and the new {@code lang}. Only whitelisted paths are used, and no
 * other request parameter is copied, so a link can never leave the app (no open redirect).
 */
public record LanguageLinks(String en, String pt) {

    // The GET pages that may be reloaded in another language. Anything else falls back to /posts.
    static final Pattern SWITCHABLE = Pattern.compile(
        "/(posts|add|\\d{1,18}|edit/\\d{1,18}|categories|categories/add|categories/\\d{1,18}|categories/edit/\\d{1,18})");

    public static LanguageLinks of(String path, ListFilter filter) {
        String target = isSwitchable(path) ? path : "/posts";
        ListFilter carried = filter != null ? filter : ListFilter.NONE;
        return new LanguageLinks(carried.url(target, "en"), carried.url(target, "pt"));
    }

    /** For a GET (or HEAD) request, its own path; for a POST or an error dispatch, the post list. */
    public static LanguageLinks forRequest(HttpServletRequest request, ListFilter filter) {
        String method = request.getMethod();
        boolean reloadable = ("GET".equals(method) || "HEAD".equals(method))
            && request.getDispatcherType() == DispatcherType.REQUEST;
        String path = null;
        if (reloadable && request.getRequestURI() != null) {
            String contextPath = request.getContextPath() != null ? request.getContextPath() : "";
            String uri = request.getRequestURI();
            path = uri.startsWith(contextPath) ? uri.substring(contextPath.length()) : null;
        }
        return of(path, filter);
    }

    static boolean isSwitchable(String path) {
        return path != null && SWITCHABLE.matcher(path).matches();
    }
}
