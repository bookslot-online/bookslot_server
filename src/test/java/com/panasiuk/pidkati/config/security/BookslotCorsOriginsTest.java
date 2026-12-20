package com.panasiuk.pidkati.config.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookslotCorsOriginsTest {

    @Test
    void productionOriginsExcludeTunnels() {
        List<String> origins = BookslotCorsOrigins.patterns(false, false);
        assertTrue(origins.contains("https://bookslot.online"));
        assertTrue(origins.contains("https://*.bookslot.online"));
        assertFalse(origins.stream().anyMatch(o -> o.contains("ngrok") || o.contains("trycloudflare")));
        assertFalse(origins.stream().anyMatch(o -> o.contains("astrid-synecdochical-raina")));
    }

    @Test
    void productionOriginsExcludeLocalhost() {
        List<String> origins = BookslotCorsOrigins.patterns(false, false);
        assertFalse(origins.stream().anyMatch(o -> o.contains("localhost")));
    }

    @Test
    void allowedHeadersIncludeCsrf() {
        assertTrue(BookslotCorsOrigins.allowedHeaders().contains("X-XSRF-TOKEN"));
    }

    @Test
    void devOriginsAllowTunnelsAndLocalhost() {
        List<String> origins = BookslotCorsOrigins.patterns(true, true);
        assertTrue(origins.contains("https://*.ngrok-free.dev"));
        assertTrue(origins.contains("https://*.trycloudflare.com"));
        assertTrue(origins.contains("http://localhost:*"));
        assertTrue(origins.contains("http://127.0.0.1:*"));
        assertTrue(origins.contains("http://*.localhost:*"));
    }
}
