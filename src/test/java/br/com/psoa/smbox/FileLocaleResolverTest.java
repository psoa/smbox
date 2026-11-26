package br.com.psoa.smbox;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.file.Path;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FileLocaleResolverTest {

    private static final Locale PT = Locale.of("pt");

    @TempDir
    Path tempHome;

    private String previousHome;
    private Locale previousDefault;

    @BeforeEach
    void overrideHome() {
        previousHome = System.getProperty("user.home");
        previousDefault = Locale.getDefault();
        System.setProperty("user.home", tempHome.toString());
    }

    @AfterEach
    void restore() {
        System.setProperty("user.home", previousHome);
        Locale.setDefault(previousDefault);
    }

    @Test
    void defaultsToEnglish() {
        assertEquals(Locale.ENGLISH, newResolver().resolveLocale(new MockHttpServletRequest()));
    }

    @Test
    void portugueseIsPersistedAndReadByANewInstance() {
        FileLocaleResolver resolver = newResolver();
        resolver.setLocale(new MockHttpServletRequest(), new MockHttpServletResponse(), Locale.of("pt", "BR"));
        assertEquals(PT, resolver.resolveLocale(new MockHttpServletRequest()));

        assertEquals(PT, newResolver().resolveLocale(new MockHttpServletRequest()));
        assertEquals("pt", new AppSettings().get(FileLocaleResolver.SETTINGS_KEY, null));
    }

    @Test
    void unsupportedLocaleIsIgnored() {
        FileLocaleResolver resolver = newResolver();
        resolver.setLocale(new MockHttpServletRequest(), new MockHttpServletResponse(), PT);
        resolver.setLocale(new MockHttpServletRequest(), new MockHttpServletResponse(), Locale.FRENCH);

        assertEquals(PT, resolver.resolveLocale(new MockHttpServletRequest()));
        assertEquals(PT, newResolver().resolveLocale(new MockHttpServletRequest()));
    }

    @Test
    void unsupportedStoredValueFallsBackToEnglish() {
        new AppSettings().set(FileLocaleResolver.SETTINGS_KEY, "fr");
        assertEquals(Locale.ENGLISH, newResolver().resolveLocale(new MockHttpServletRequest()));
    }

    @Test
    void operatingSystemLocaleIsNeverUsed() {
        Locale.setDefault(Locale.of("pt", "BR"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addPreferredLocale(Locale.of("pt", "BR"));

        assertEquals(Locale.ENGLISH, newResolver().resolveLocale(request));

        Locale.setDefault(Locale.FRENCH);
        FileLocaleResolver resolver = newResolver();
        resolver.setLocale(request, new MockHttpServletResponse(), null);
        assertEquals(Locale.ENGLISH, resolver.resolveLocale(request));
    }

    private static FileLocaleResolver newResolver() {
        return new FileLocaleResolver(new AppSettings());
    }
}
