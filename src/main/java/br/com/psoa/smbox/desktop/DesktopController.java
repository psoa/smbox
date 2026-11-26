package br.com.psoa.smbox.desktop;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * {@code POST /desktop/open-link} with {@code {"url": "..."}}, called by smbox-shell.js.
 * Requires {@code X-Smbox: 1} (403 otherwise; a custom header also forces a CORS preflight,
 * which no other origin passes). Malformed JSON is 400. A well-formed request is always 204,
 * whether or not the URL was allowed or opened; failures are only logged.
 */
@RestController
public class DesktopController {

    private static final Logger log = LoggerFactory.getLogger(DesktopController.class);

    private final ExternalLinkOpener opener;
    private final ObjectMapper objectMapper;

    public DesktopController(ExternalLinkOpener opener, ObjectMapper objectMapper) {
        this.opener = opener;
        this.objectMapper = objectMapper;
    }

    // The body is read as a String so the header is checked before any JSON parsing.
    @PostMapping("/desktop/open-link")
    public ResponseEntity<Void> openLink(@RequestHeader(value = "X-Smbox", required = false) String smboxHeader,
            @RequestBody(required = false) String body) {
        if (!"1".equals(smboxHeader)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        String url = urlField(body);
        if (url == null) {
            return ResponseEntity.badRequest().build();
        }
        ExternalLinkOpener.parseAllowed(url).ifPresentOrElse(uri -> {
            try {
                opener.open(uri);
            } catch (RuntimeException e) {
                log.warn("Opening {} failed", uri, e);
            }
        }, () -> log.warn("Refused to open link {}", url));
        return ResponseEntity.noContent().build();
    }

    /** The {@code url} string of a JSON object body, or null if the body is malformed. */
    private String urlField(String body) {
        try {
            JsonNode json = body == null ? null : objectMapper.readTree(body);
            JsonNode url = json == null || !json.isObject() ? null : json.get("url");
            return url != null && url.isTextual() ? url.asText() : null;
        } catch (Exception e) {
            return null;
        }
    }
}
