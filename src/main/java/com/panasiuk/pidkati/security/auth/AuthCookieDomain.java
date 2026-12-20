package com.panasiuk.pidkati.security.auth;

final class AuthCookieDomain {

    private static final String PLATFORM_ROOT = "bookslot.online";

    private AuthCookieDomain() {
    }

    static String forHost(String host) {
        if (host == null || host.isBlank()) {
            return null;
        }
        String hostname = host.trim().toLowerCase().split(":")[0];
        if (PLATFORM_ROOT.equals(hostname) || hostname.endsWith("." + PLATFORM_ROOT)) {
            return PLATFORM_ROOT;
        }
        return null;
    }
}
