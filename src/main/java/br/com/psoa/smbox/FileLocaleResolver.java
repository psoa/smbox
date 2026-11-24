package br.com.psoa.smbox;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.LocaleResolver;

import java.util.Locale;

/**
 * Keeps the UI language in {@link AppSettings} so it survives restarts (the WebView keeps
 * cookies in memory only). Supports English and Portuguese; English is the default.
 * The OS/JVM default locale is never used.
 */
public class FileLocaleResolver implements LocaleResolver {

    static final String SETTINGS_KEY = "locale";
    static final Locale DEFAULT_LOCALE = Locale.ENGLISH;
    static final Locale PORTUGUESE = Locale.of("pt");

    private final AppSettings settings;
    private volatile Locale current;

    public FileLocaleResolver(AppSettings settings) {
        this.settings = settings;
        Locale stored = supported(settings.get(SETTINGS_KEY, DEFAULT_LOCALE.getLanguage()));
        this.current = stored != null ? stored : DEFAULT_LOCALE;
    }

    @Override
    public Locale resolveLocale(HttpServletRequest request) {
        return current;
    }

    /**
     * {@code null} resets to English, as the {@link LocaleResolver} contract asks.
     * Unsupported locales are ignored.
     */
    @Override
    public void setLocale(HttpServletRequest request, HttpServletResponse response, Locale locale) {
        Locale next = locale == null ? DEFAULT_LOCALE : supported(locale.getLanguage());
        if (next == null) {
            return;
        }
        current = next;
        settings.set(SETTINGS_KEY, next.getLanguage());
    }

    private static Locale supported(String language) {
        if (DEFAULT_LOCALE.getLanguage().equalsIgnoreCase(language)) {
            return DEFAULT_LOCALE;
        }
        if (PORTUGUESE.getLanguage().equalsIgnoreCase(language)) {
            return PORTUGUESE;
        }
        return null;
    }
}
