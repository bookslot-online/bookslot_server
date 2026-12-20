package com.panasiuk.pidkati.security.auth;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;

class AuthCookieServiceTest {

    private final AuthCookieService authCookieService = new AuthCookieService();

    @Test
    void setAccessToken_usesHttpOnlyLaxPathRootAndMaxAge36000() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSecure(false);
        MockHttpServletResponse response = new MockHttpServletResponse();

        authCookieService.setAccessToken(request, response, "jwt-value");

        String header = response.getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(header);
        assertTrue(header.startsWith(AuthCookieService.COOKIE_NAME + "=jwt-value"));
        assertTrue(header.contains("Path=/"));
        assertTrue(header.contains("Max-Age=36000"));
        assertTrue(header.contains("HttpOnly"));
        assertTrue(header.contains("SameSite=Lax"));
        assertFalse(header.contains("Secure"));
    }

    @Test
    void setAccessToken_sharesCookieAcrossBookslotHosts() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSecure(true);
        request.setServerName("api.bookslot.online");
        MockHttpServletResponse response = new MockHttpServletResponse();

        authCookieService.setAccessToken(request, response, "jwt-value");

        String header = response.getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(header);
        assertTrue(header.contains("Domain=bookslot.online"));
    }

    @Test
    void setAccessToken_doesNotSetDomainOnLocalhost() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName("localhost");
        MockHttpServletResponse response = new MockHttpServletResponse();

        authCookieService.setAccessToken(request, response, "jwt-value");

        String header = response.getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(header);
        assertFalse(header.toLowerCase().contains("domain="));
    }

    @Test
    void setAccessToken_setsSecureWhenRequestIsSecure() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSecure(true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        authCookieService.setAccessToken(request, response, "jwt-value");

        String header = response.getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(header);
        assertTrue(header.contains("Secure"));
    }

    @Test
    void clear_setsMaxAgeZero() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        authCookieService.clear(request, response);

        String header = response.getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(header);
        assertTrue(header.contains(AuthCookieService.COOKIE_NAME + "="));
        assertTrue(header.contains("Max-Age=0"));
        assertTrue(header.contains("HttpOnly"));
        assertTrue(header.contains("Path=/"));
    }

    @Test
    void clear_expiresHostOnlyAndDomainAtAndCsrfCookies() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSecure(true);
        request.setServerName("api.bookslot.online");
        MockHttpServletResponse response = new MockHttpServletResponse();

        authCookieService.clear(request, response);

        var headers = response.getHeaders(HttpHeaders.SET_COOKIE);
        assertTrue(headers.stream().anyMatch(h ->
                h.startsWith(AuthCookieService.COOKIE_NAME + "=") && h.contains("Max-Age=0") && !h.toLowerCase().contains("domain=")));
        assertTrue(headers.stream().anyMatch(h ->
                h.startsWith(AuthCookieService.COOKIE_NAME + "=") && h.contains("Max-Age=0") && h.contains("Domain=bookslot.online")));
        assertTrue(headers.stream().anyMatch(h ->
                h.startsWith(AuthCookieService.CSRF_COOKIE_NAME + "=") && h.contains("Max-Age=0") && !h.contains("HttpOnly")));
        assertTrue(headers.stream().anyMatch(h ->
                h.startsWith(AuthCookieService.CSRF_COOKIE_NAME + "=")
                        && h.contains("Max-Age=0")
                        && h.contains("Domain=bookslot.online")));
    }

    @Test
    void read_returnsAtCookieValue() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie(AuthCookieService.COOKIE_NAME, "from-cookie"));

        assertEquals("from-cookie", authCookieService.read(request));
    }
}
