package br.com.psoa.smbox.desktop;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Optional;

/**
 * Opens a link outside the app window (system browser or mail program). Only http(s) URLs
 * with a host and non-empty mailto URLs are allowed; everything else (file:, javascript:,
 * data:, relative or host-less URLs, other schemes) is refused.
 */
public interface ExternalLinkOpener {

    /** Opens the URI if {@link #allowed(URI)}; never throws. */
    void open(URI uri);

    static boolean allowed(URI uri) {
        if (uri == null || !uri.isAbsolute() || uri.getScheme() == null) {
            return false;
        }
        String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
        return switch (scheme) {
            case "http", "https" -> uri.getHost() != null && !uri.getHost().isBlank();
            case "mailto" -> uri.getSchemeSpecificPart() != null && !uri.getSchemeSpecificPart().isBlank();
            default -> false;
        };
    }

    /**
     * Parses a raw URL and returns it only if allowed. Surrounding whitespace is trimmed;
     * whitespace or control characters inside the URL, or anything {@link URI} can't parse
     * (e.g. {@code java%73cript:}), is refused.
     */
    static Optional<URI> parseAllowed(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String url = raw.strip();
        if (url.isEmpty() || url.chars().anyMatch(c -> Character.isWhitespace(c) || Character.isISOControl(c))) {
            return Optional.empty();
        }
        try {
            URI uri = new URI(url);
            return allowed(uri) ? Optional.of(uri) : Optional.empty();
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
    }
}
