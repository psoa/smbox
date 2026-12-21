package br.com.psoa.smbox;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ListFilterTest {

    private static final String[] TERMS = {
        "R&D 100% #1", "ação + reação", "\"quoted\" it's a=b?c/d", " padded term ", "   ",
        "//evil.example", "http://evil.example", "{x}"
    };

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '~', ignoreLeadingAndTrailingWhitespace = false, value = {
        "R&D 100% #1|R%26D%20100%25%20%231",
        "ação + reação|a%C3%A7%C3%A3o%20%2B%20rea%C3%A7%C3%A3o",
        "\"quoted\" it's a=b?c/d|%22quoted%22%20it%27s%20a%3Db%3Fc%2Fd",
        "~ padded term ~|%20padded%20term%20",
        "~   ~|%20%20%20"
    })
    void encodesEveryReservedCharacter(String term, String encoded) {
        ListFilter filter = ListFilter.of(term, null);

        assertEquals("/posts?search=" + encoded, filter.listUrl());
        assertEquals("/12?search=" + encoded, filter.postUrl(12L));
        assertEquals("/edit/12?search=" + encoded, filter.editUrl(12L));
        assertEquals("/delete/12?search=" + encoded, filter.deleteUrl(12L));
        assertEquals("/add?search=" + encoded, filter.addUrl());
    }

    // Tomcat decodes a query string under form rules ('+' is a space), unlike MockMvc.
    @Test
    void encodedTermsDecodeBackUnderFormRules() {
        for (String term : TERMS) {
            String url = ListFilter.of(term, "3").listUrl();
            String query = url.substring(url.indexOf('?') + 1);
            String[] pairs = query.split("&");
            assertEquals(2, pairs.length, url);
            assertEquals("search", pairs[0].substring(0, pairs[0].indexOf('=')));
            String value = pairs[0].substring(pairs[0].indexOf('=') + 1);
            assertEquals(term, URLDecoder.decode(value, StandardCharsets.UTF_8), url);
            assertEquals("category=3", pairs[1]);
        }
    }

    @Test
    void searchIsKeptExactlyAsTyped() {
        assertEquals(" padded term ", ListFilter.of(" padded term ", null).search());
        assertEquals("   ", ListFilter.of("   ", null).search());
        assertEquals("/posts?search=%20%20%20", ListFilter.of("   ", null).listUrl());
    }

    @Test
    void emptyOrNullSearchIsNoSearch() {
        assertNull(ListFilter.of("", null).search());
        assertNull(ListFilter.of(null, null).search());
        assertNull(new ListFilter("", null).search());
        assertTrue(ListFilter.of("", "").isEmpty());
        assertEquals("/posts", ListFilter.of("", null).listUrl());
    }

    @ParameterizedTest
    @CsvSource({"1, 1", "42, 42", "007, 7", "999999999999999999, 999999999999999999"})
    void validCategoryIsKept(String raw, long expected) {
        ListFilter filter = ListFilter.of(null, raw);

        assertEquals(expected, filter.category());
        assertEquals("/posts?category=" + expected, filter.listUrl());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "abc", "-1", "0", "000", "1.5", "+5", " 5", "5 ", "1,2", "٣",
        "1000000000000000000", "9223372036854775807", "99999999999999999999"})
    void invalidCategoryIsDropped(String raw) {
        ListFilter filter = ListFilter.of("x", raw);

        assertNull(filter.category());
        assertEquals("/posts?search=x", filter.listUrl());
    }

    @Test
    void directConstructionIsNormalisedToo() {
        assertNull(new ListFilter(null, 0L).category());
        assertNull(new ListFilter(null, -3L).category());
        assertTrue(new ListFilter("", -3L).isEmpty());
    }

    @Test
    void noFilterGivesPlainUrls() {
        ListFilter none = ListFilter.of(null, null);

        assertTrue(none.isEmpty());
        assertEquals(ListFilter.NONE, none);
        assertEquals("/posts", none.listUrl());
        assertEquals("/12", none.postUrl(12L));
        assertEquals("/edit/12", none.editUrl(12L));
        assertEquals("/delete/12", none.deleteUrl(12L));
        assertEquals("/add", none.addUrl());
        assertEquals("/posts", none.clearSearchUrl());
    }

    @Test
    void parametersComeInAFixedOrder() {
        ListFilter filter = ListFilter.of("a b", "3");

        assertEquals("/posts?search=a%20b&category=3", filter.listUrl());
        assertEquals("/edit/5?search=a%20b&category=3&lang=pt", filter.url("/edit/5", "pt"));
        assertEquals("/posts?category=3&lang=en", ListFilter.of(null, "3").url("/posts", "en"));
        assertEquals("/add?lang=en", ListFilter.NONE.url("/add", "en"));
    }

    @Test
    void theNewPostUrlKeepsTheFilterAndClearDropsOnlyTheSearch() {
        ListFilter filter = ListFilter.of("a b", "3");

        assertEquals("/add?search=a%20b&category=3", filter.addUrl());
        assertEquals("/posts?category=3", filter.clearSearchUrl());
        assertEquals("/posts", ListFilter.of("a b", null).clearSearchUrl());
        assertEquals("/posts?category=3", ListFilter.of(null, "3").clearSearchUrl());
    }

    @Test
    void aMissingIdFallsBackToTheList() {
        ListFilter filter = ListFilter.of("x", "3");

        assertEquals(filter.listUrl(), filter.postUrl(null));
        assertEquals(filter.listUrl(), filter.editUrl(null));
        assertEquals(filter.listUrl(), filter.deleteUrl(null));
    }

    @Test
    void urlsNeverLeaveTheirFixedPath() {
        for (String term : TERMS) {
            ListFilter filter = ListFilter.of(term, "3");
            for (String url : new String[] {filter.listUrl(), filter.postUrl(7L), filter.editUrl(7L), filter.deleteUrl(7L),
                    filter.addUrl()}) {
                assertTrue(url.startsWith("/") && !url.startsWith("//"), url);
                assertTrue(url.matches("/(posts|7|edit/7|delete/7|add)\\?search=[^?#&]*&category=3"), url);
                assertFalse(url.contains("{") || url.contains("}"), url);
            }
        }
    }
}
