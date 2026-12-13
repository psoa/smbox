package br.com.psoa.smbox;

import jakarta.servlet.DispatcherType;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LanguageLinksTest {

    @ParameterizedTest
    @ValueSource(strings = {"/posts", "/add", "/5", "/edit/5", "/categories", "/categories/add",
        "/categories/5", "/categories/edit/5"})
    void getPageKeepsItsPath(String path) {
        LanguageLinks links = LanguageLinks.forRequest(new MockHttpServletRequest("GET", path), ListFilter.NONE);

        assertEquals(path + "?lang=en", links.en());
        assertEquals(path + "?lang=pt", links.pt());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "/", "//evil.example/x", "/delete/1", "/categories/delete/1", "/edit", "/error",
        "/api", "/api/1", "/desktop/open-link", "/1;jsessionid=x", "/posts/../delete/1", "/posts/", "/%35",
        "/1234567890123456789", "/categories/edit", "/js/dialog.js"})
    void otherPathsFallBackToThePostList(String path) {
        LanguageLinks links = LanguageLinks.of(path, ListFilter.of("x", "3"));

        assertEquals("/posts?search=x&category=3&lang=en", links.en());
        assertEquals("/posts?search=x&category=3&lang=pt", links.pt());
    }

    @Test
    void nonGetRequestsFallBackToThePostList() {
        for (String method : new String[] {"POST", "PUT", "DELETE"}) {
            LanguageLinks links = LanguageLinks.forRequest(new MockHttpServletRequest(method, "/edit/5"), ListFilter.NONE);
            assertEquals("/posts?lang=pt", links.pt(), method);
        }
        MockHttpServletRequest error = new MockHttpServletRequest("GET", "/edit/5");
        error.setDispatcherType(DispatcherType.ERROR);
        assertEquals("/posts?lang=pt", LanguageLinks.forRequest(error, ListFilter.NONE).pt());
    }

    @Test
    void headRequestsKeepTheirPathToo() {
        assertEquals("/5?lang=en", LanguageLinks.forRequest(new MockHttpServletRequest("HEAD", "/5"), ListFilter.NONE).en());
    }

    @Test
    void theContextPathIsLeftToTheTemplate() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/app/edit/5");
        request.setContextPath("/app");

        assertEquals("/edit/5?lang=en", LanguageLinks.forRequest(request, ListFilter.NONE).en());
    }

    @Test
    void linksCarryOnlyTheFilterAndTheNewLang() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/posts");
        request.addParameter("lang", "pt");
        request.addParameter("foo", "bar");
        request.addParameter("search", "x y");
        request.addParameter("category", "3");
        ListFilter filter = ListFilter.of(request.getParameter("search"), request.getParameter("category"));

        LanguageLinks links = LanguageLinks.forRequest(request, filter);
        assertEquals("/posts?search=x%20y&category=3&lang=en", links.en());
        assertEquals("/posts?search=x%20y&category=3&lang=pt", links.pt());
    }

    @Test
    void ofKeepsAWhitelistedPath() {
        assertEquals("/edit/5?search=R%26D&category=3&lang=pt", LanguageLinks.of("/edit/5", ListFilter.of("R&D", "3")).pt());
        assertEquals("/add?lang=en", LanguageLinks.of("/add", ListFilter.NONE).en());
        assertEquals("/add?lang=en", LanguageLinks.of("/add", null).en());
    }
}
