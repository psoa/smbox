package br.com.psoa.smbox.desktop;

import java.net.URI;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The {@link ExternalLinkOpener} bean. Spring starts before the JavaFX stage exists, so
 * {@code SmboxApplication.start()} sets the real opener here; until then (and in tests,
 * which never start JavaFX) links are only logged.
 */
@Component
public class DesktopLinkOpener implements ExternalLinkOpener {

    private static final Logger log = LoggerFactory.getLogger(DesktopLinkOpener.class);

    private volatile ExternalLinkOpener delegate;

    public void setDelegate(ExternalLinkOpener delegate) {
        this.delegate = delegate;
    }

    @Override
    public void open(URI uri) {
        ExternalLinkOpener current = delegate;
        if (current == null) {
            log.info("No desktop link opener available; not opening {}", uri);
            return;
        }
        current.open(uri);
    }
}
