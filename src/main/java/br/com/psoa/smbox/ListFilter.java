package br.com.psoa.smbox;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.web.util.UriComponentsBuilder;

/**
 * The post list filter ({@code search} and {@code category}) as it travels from the list to a post,
 * its edit form and back. Built from raw request values, it never throws: an empty search is no
 * search, and a category that is not a positive whole number is no category. Every filtered link and
 * redirect is built here, so the values are always percent-encoded the same way.
 */
public record ListFilter(String search, Long category) {

    public static final ListFilter NONE = new ListFilter(null, null);

    // ASCII digits only; 18 digits always fit in a long.
    private static final Pattern CATEGORY = Pattern.compile("\\d{1,18}");

    public ListFilter {
        if (search != null && search.isEmpty()) {
            search = null;
        }
        if (category != null && category <= 0) {
            category = null;
        }
    }

    /** From raw request parameters. The search is kept exactly as typed (no trim). */
    public static ListFilter of(String search, String category) {
        return new ListFilter(search, parseCategory(category));
    }

    static Long parseCategory(String raw) {
        if (raw == null || !CATEGORY.matcher(raw).matches()) {
            return null;
        }
        long value = Long.parseLong(raw);
        return value > 0 ? value : null;
    }

    public boolean isEmpty() {
        return search == null && category == null;
    }

    public String listUrl() {
        return url("/posts", null);
    }

    public String addUrl() {
        return url("/add", null);
    }

    /** The list without the search, keeping the category (the clear button of the search box). */
    public String clearSearchUrl() {
        return new ListFilter(null, category).listUrl();
    }

    public String postUrl(Long id) {
        return id == null ? listUrl() : url("/" + id, null);
    }

    public String editUrl(Long id) {
        return id == null ? listUrl() : url("/edit/" + id, null);
    }

    public String deleteUrl(Long id) {
        return id == null ? listUrl() : url("/delete/" + id, null);
    }

    // `path` is always a fixed app path chosen in Java, never request input. Values go in as URI
    // template variables, so everything outside RFC 3986 "unreserved" is encoded (space -> %20,
    // + -> %2B); query-param encoding would leave '+', which Tomcat reads back as a space.
    String url(String path, String lang) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(path);
        Map<String, Object> vars = new LinkedHashMap<>();
        if (search != null) {
            builder.queryParam("search", "{search}");
            vars.put("search", search);
        }
        if (category != null) {
            builder.queryParam("category", "{category}");
            vars.put("category", category);
        }
        if (lang != null) {
            builder.queryParam("lang", "{lang}");
            vars.put("lang", lang);
        }
        return builder.encode().buildAndExpand(vars).toUriString();
    }
}
