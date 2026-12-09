package com.panasiuk.pidkati.config.security;

import java.util.ArrayList;
import java.util.List;

public final class BookslotCorsOrigins {

    private BookslotCorsOrigins() {
    }

    public static List<String> patterns(boolean allowDevTunnels) {
        List<String> origins = new ArrayList<>();
        origins.add("https://bookslot.online");
        origins.add("https://*.bookslot.online");
        origins.add("http://localhost:3000");
        origins.add("http://*.localhost:3000");
        if (allowDevTunnels) {
            origins.add("https://*.ngrok-free.dev");
            origins.add("https://*.trycloudflare.com");
        }
        return List.copyOf(origins);
    }
}
