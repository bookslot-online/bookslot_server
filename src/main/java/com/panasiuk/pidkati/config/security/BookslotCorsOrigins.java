package com.panasiuk.pidkati.config.security;

import java.util.ArrayList;
import java.util.List;

public final class BookslotCorsOrigins {

    private BookslotCorsOrigins() {
    }

    public static List<String> patterns(boolean allowDevTunnels) {
        return patterns(allowDevTunnels, true);
    }

    public static List<String> patterns(boolean allowDevTunnels, boolean includeLocalhost) {
        List<String> origins = new ArrayList<>();
        origins.add("https://bookslot.online");
        origins.add("https://*.bookslot.online");
        if (includeLocalhost) {
            origins.add("http://localhost:*");
            origins.add("http://127.0.0.1:*");
            origins.add("http://*.localhost:*");
        }
        if (allowDevTunnels) {
            origins.add("https://*.ngrok-free.dev");
            origins.add("https://*.trycloudflare.com");
        }
        return List.copyOf(origins);
    }

    public static List<String> allowedHeaders() {
        return List.of(
                "Authorization",
                "Content-Type",
                "Accept",
                "Origin",
                "X-Requested-With",
                "Idempotency-Key",
                "X-XSRF-TOKEN"
        );
    }
}
