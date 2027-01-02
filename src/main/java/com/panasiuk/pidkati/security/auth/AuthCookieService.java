package com.panasiuk.pidkati.security.auth;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class AuthCookieService {

    public static final String COOKIE_NAME = "at";
    public static final String CSRF_COOKIE_NAME = "XSRF-TOKEN";
    public static final int MAX_AGE_SECONDS = 36000;

    public void setAccessToken(HttpServletRequest request, HttpServletResponse response, String token) {
        if (response == null || token == null) {
            return;
        }
        addCookie(request, response, token, MAX_AGE_SECONDS);
    }

    public void clear(HttpServletRequest request, HttpServletResponse response) {
        if (response == null) {
            return;
        }
        expireCookie(request, response, COOKIE_NAME, true);
        expireCookie(request, response, CSRF_COOKIE_NAME, false);
    }

    public String read(HttpServletRequest request) {
        if (request == null || request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (cookie != null && COOKIE_NAME.equals(cookie.getName())) {
                String value = cookie.getValue();
                return value == null || value.isBlank() ? null : value;
            }
        }
        return null;
    }

    private void addCookie(HttpServletRequest request, HttpServletResponse response, String value, int maxAge) {
        writeCookie(request, response, COOKIE_NAME, value, maxAge, true, AuthCookieDomain.forHost(request == null ? null : request.getServerName()));
    }

    private void expireCookie(
            HttpServletRequest request,
            HttpServletResponse response,
            String name,
            boolean httpOnly) {
        writeCookie(request, response, name, "", 0, httpOnly, null);
        String domain = request == null ? null : AuthCookieDomain.forHost(request.getServerName());
        if (domain != null) {
            writeCookie(request, response, name, "", 0, httpOnly, domain);
        }
    }

    private void writeCookie(
            HttpServletRequest request,
            HttpServletResponse response,
            String name,
            String value,
            int maxAge,
            boolean httpOnly,
            String domain) {
        boolean secure = request != null && request.isSecure();
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(name, value == null ? "" : value)
                .httpOnly(httpOnly)
                .secure(secure)
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAge);
        if (domain != null) {
            builder.domain(domain);
        }
        response.addHeader(HttpHeaders.SET_COOKIE, builder.build().toString());
    }
}
