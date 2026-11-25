package br.com.psoa.smbox.desktop;

import java.net.URI;

import javafx.application.HostServices;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Opens allowed links with JavaFX {@link HostServices#showDocument}. Failures (no default
 * browser, desktop not supported...) are logged and never reach the caller.
 */
public class HostServicesLinkOpener implements ExternalLinkOpener {

    private static final Logger log = LoggerFactory.getLogger(HostServicesLinkOpener.class);

    private final HostServices hostServices;

    public HostServicesLinkOpener(HostServices hostServices) {
        this.hostServices = hostServices;
    }

    @Override
    public void open(URI uri) {
        if (!ExternalLinkOpener.allowed(uri)) {
            log.warn("Refused to open link {}", uri);
            return;
        }
        try {
            hostServices.showDocument(uri.toString());
        } catch (Throwable e) {
            log.warn("Could not open link {}", uri, e);
        }
    }
}
