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
        addCookie(request, response, "", 0);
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
        boolean secure = request != null && request.isSecure();
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(COOKIE_NAME, value == null ? "" : value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAge);
        String domain = request == null ? null : AuthCookieDomain.forHost(request.getServerName());
        if (domain != null) {
            builder.domain(domain);
        }
        response.addHeader(HttpHeaders.SET_COOKIE, builder.build().toString());
    }
}
