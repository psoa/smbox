package br.com.psoa.smbox.desktop;

import java.net.URI;
import java.util.Optional;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import br.com.psoa.smbox.desktop.NavigationPolicy.Action;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NavigationPolicyTest {

    private static final int PORT = 41507;

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        // The app itself, including redirects such as / -> /posts.
        "http://127.0.0.1:41507/;                         ALLOW",
        "http://127.0.0.1:41507/posts;                    ALLOW",
        "http://127.0.0.1:41507/posts?lang=pt;            ALLOW",
        "http://127.0.0.1:41507;                          ALLOW",
        "HTTP://127.0.0.1:41507/5;                        ALLOW",
        // Rule: only 127.0.0.1 on the app's port is local. localhost and other ports are
        // other origins, so allowed http(s) goes to the system browser.
        "http://localhost:41507/posts;                    OPEN_EXTERNALLY",
        "http://127.0.0.1:8080/;                          OPEN_EXTERNALLY",
        "https://127.0.0.1:41507/;                        OPEN_EXTERNALLY",
        "http://127.0.0.1:41507@evil.example/;            OPEN_EXTERNALLY",
        "http://user@127.0.0.1:41507/;                    OPEN_EXTERNALLY",
        "https://example.com/docs;                        OPEN_EXTERNALLY",
        "mailto:me@example.com;                           OPEN_EXTERNALLY",
        // Never loaded and never opened.
        "about:blank;                                     BLOCK",
        "file:///etc/passwd;                              BLOCK",
        "javascript:alert(1);                             BLOCK",
        "data:text/html,x;                                BLOCK",
        "ftp://example.com/;                              BLOCK"
    })
    void decide(String location, Action expected) {
        NavigationPolicy.Decision decision = NavigationPolicy.decide(location, PORT);
        assertEquals(expected, decision.action(), location);
        assertEquals(expected == Action.OPEN_EXTERNALLY, decision.external().isPresent(), location);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void nothingLoadedYetIsAllowedSoTheInitialLoadIsNeverBlocked(String location) {
        assertEquals(Action.ALLOW, NavigationPolicy.decide(location, PORT).action());
    }

    @ParameterizedTest
    @CsvSource({"http://127.0.0.1:41507/x, true", "http://127.0.0.1:41508/x, false",
        "http://localhost:41507/x, false", "not a url, false"})
    void isLocal(String url, boolean expected) {
        assertEquals(expected, NavigationPolicy.isLocal(url, PORT));
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://example.com/docs"})
    void externalCarriesTheParsedUri(String url) {
        assertEquals(Optional.of(URI.create(url)), NavigationPolicy.decide(url, PORT).external());
    }
}
