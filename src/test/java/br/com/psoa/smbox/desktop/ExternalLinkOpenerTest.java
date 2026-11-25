package br.com.psoa.smbox.desktop;

import java.net.URI;

import javafx.application.HostServices;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ExternalLinkOpenerTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "http://example.com",
        "https://example.com/path?q=1#frag",
        "HTTPS://EXAMPLE.COM/",
        "HtTp://example.com",
        "mailto:me@example.com",
        "MAILTO:me@example.com?subject=Hi",
        "  https://example.com/padded  ",
        "https://example.com/caf%C3%A9",
        "https://user@example.com/"
    })
    void allowed(String url) {
        assertTrue(ExternalLinkOpener.parseAllowed(url).isPresent(), url);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {
        "",
        "   ",
        "file:///etc/passwd",
        "FILE:///C:/Windows/win.ini",
        "javascript:alert(1)",
        "JaVaScRiPt:alert(1)",
        " javascript:alert(1)",
        "java\tscript:alert(1)",
        "java\nscript:alert(1)",
        "java%73cript:alert(1)",
        "\u0000javascript:alert(1)",
        "data:text/html,<script>alert(1)</script>",
        "vbscript:msgbox(1)",
        "/delete/1",
        "delete/1",
        "#anchor",
        "//evil.example/x",
        "http:///nohost",
        "http:nohost",
        "https://",
        "mailto:",
        "ftp://example.com/file",
        "about:blank",
        "http://exa mple.com/"
    })
    void refused(String url) {
        assertFalse(ExternalLinkOpener.parseAllowed(url).isPresent(), String.valueOf(url));
    }

    @Test
    void allowedRejectsNullAndRelativeUris() {
        assertFalse(ExternalLinkOpener.allowed(null));
        assertFalse(ExternalLinkOpener.allowed(URI.create("/posts")));
        assertTrue(ExternalLinkOpener.allowed(URI.create("https://example.com")));
    }

    @Test
    void hostServicesOpenerOpensOnlyAllowedLinksAndNeverThrows() {
        HostServices hostServices = mock(HostServices.class);
        HostServicesLinkOpener opener = new HostServicesLinkOpener(hostServices);

        opener.open(URI.create("file:///etc/passwd"));
        opener.open(URI.create("/delete/1"));
        verify(hostServices, never()).showDocument(anyString());

        opener.open(URI.create("https://example.com/docs"));
        verify(hostServices).showDocument("https://example.com/docs");

        doThrow(new IllegalStateException("no browser")).when(hostServices).showDocument(anyString());
        assertDoesNotThrow(() -> opener.open(URI.create("https://example.com/fails")));
    }

    @Test
    void desktopOpenerDelegatesOnceSetAndIsANoOpBefore() {
        DesktopLinkOpener holder = new DesktopLinkOpener();
        assertDoesNotThrow(() -> holder.open(URI.create("https://example.com")));

        ExternalLinkOpener delegate = mock(ExternalLinkOpener.class);
        holder.setDelegate(delegate);
        URI uri = URI.create("https://example.com");
        holder.open(uri);
        verify(delegate).open(uri);
    }
}
