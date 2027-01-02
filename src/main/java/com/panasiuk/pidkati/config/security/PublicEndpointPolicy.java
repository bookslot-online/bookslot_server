package com.panasiuk.pidkati.config.security;

import org.springframework.util.AntPathMatcher;

public final class PublicEndpointPolicy {

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    public static final String[] ANONYMOUS_PATHS = {
            "/api/auth/**",
            "/api/log",
            "/actuator/health",
            "/error",
            "/api/v1/stripe/webhook",
            "/caldav/**",
            "/.well-known/caldav"
    };

    public static final String[] GET_PUBLIC_PATHS = {
            "/api/v1/shop/products",
            "/api/v1/shop/products/**",
            "/api/v1/shop/reviews",
            "/api/v1/shop/reviews/**",
            "/api/v1/bookslot/public/host-labels/*/available",
            "/api/v1/bookslot/public/**",
            "/api/v1/bookslot/admin/calendar/google/callback"
    };

    public static final String[] POST_PUBLIC_PATHS = {
            "/api/v1/bookslot/public/reservations:request",
            "/api/v1/bookslot/public/privacy-deletion-requests",
            "/api/v1/bookslot/public/content-reports",
            "/api/v1/bookslot/calendar/google/notifications"
    };

    /** CSRF ignored: Stripe webhook and anonymous POSTs that issue a session. */
    public static final String[] CSRF_IGNORED_PATHS = {
            "/api/v1/stripe/webhook",
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/email-verification/**",
            "/api/auth/phone-verification/**",
            "/api/auth/password-reset/request",
            "/api/auth/oauth/*/callback",
            "/api/auth/oauth/*/start",
            "/api/auth/captcha",
            "/api/auth/captcha/**",
            "/api/auth/logout",
            "/caldav/**",
            "/.well-known/caldav",
            "/api/v1/bookslot/admin/calendar/google/callback",
            "/api/v1/bookslot/calendar/google/notifications"
    };

    private PublicEndpointPolicy() {
    }

    public static boolean isPublic(String method, String path) {
        if (method != null && "OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }
        if (matchesAny(ANONYMOUS_PATHS, path)) {
            return true;
        }
        if (method != null && "GET".equalsIgnoreCase(method) && matchesAny(GET_PUBLIC_PATHS, path)) {
            return true;
        }
        if (method != null && "POST".equalsIgnoreCase(method) && matchesAny(POST_PUBLIC_PATHS, path)) {
            return true;
        }
        return false;
    }

    public static boolean csrfIgnored(String path) {
        return matchesAny(CSRF_IGNORED_PATHS, path);
    }

    private static boolean matchesAny(String[] patterns, String path) {
        if (path == null) {
            return false;
        }
        for (String pattern : patterns) {
            if (MATCHER.match(pattern, path)) {
                return true;
            }
        }
        return false;
    }
}
