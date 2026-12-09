package com.panasiuk.pidkati.config.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookslotCorsOriginsTest {

    @Test
    void productionOriginsExcludeTunnels() {
        List<String> origins = BookslotCorsOrigins.patterns(false);
        assertTrue(origins.contains("https://bookslot.online"));
        assertTrue(origins.contains("https://*.bookslot.online"));
        assertTrue(origins.contains("http://localhost:3000"));
        assertFalse(origins.stream().anyMatch(o -> o.contains("ngrok") || o.contains("trycloudflare")));
        assertFalse(origins.stream().anyMatch(o -> o.contains("astrid-synecdochical-raina")));
    }

    @Test
    void devOriginsAllowTunnels() {
        List<String> origins = BookslotCorsOrigins.patterns(true);
        assertTrue(origins.contains("https://*.ngrok-free.dev"));
        assertTrue(origins.contains("https://*.trycloudflare.com"));
    }
}
