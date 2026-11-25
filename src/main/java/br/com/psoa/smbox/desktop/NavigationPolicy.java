package br.com.psoa.smbox.desktop;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Optional;

/**
 * Decides what the WebView may load. Only the app itself is local: {@code http} on
 * {@code 127.0.0.1} with the app's port and no user info. {@code localhost}, other ports and
 * other hosts are external (a different origin, which may also resolve to {@code ::1}).
 * External http(s)/mailto URLs are handed to the system browser; anything else is blocked.
 */
public final class NavigationPolicy {

    public enum Action { ALLOW, OPEN_EXTERNALLY, BLOCK }

    public record Decision(Action action, Optional<URI> external) {}

    private NavigationPolicy() {}

    public static boolean isLocal(String url, int port) {
        if (url == null) {
            return false;
        }
        try {
            URI uri = new URI(url.strip());
            return "http".equalsIgnoreCase(uri.getScheme())
                && "127.0.0.1".equals(uri.getHost())
                && uri.getPort() == port
                && uri.getRawUserInfo() == null;
        } catch (URISyntaxException e) {
            return false;
        }
    }

    /** A blank location (nothing loaded yet) is allowed so the initial load is never blocked. */
    public static Decision decide(String location, int port) {
        if (location == null || location.isBlank() || isLocal(location, port)) {
            return new Decision(Action.ALLOW, Optional.empty());
        }
        Optional<URI> external = ExternalLinkOpener.parseAllowed(location);
        return external.isPresent()
            ? new Decision(Action.OPEN_EXTERNALLY, external)
            : new Decision(Action.BLOCK, Optional.empty());
    }
}
