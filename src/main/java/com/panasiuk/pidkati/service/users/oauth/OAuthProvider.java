package com.panasiuk.pidkati.service.users.oauth;

import java.util.Locale;

public enum OAuthProvider {
    GOOGLE("google"),
    APPLE("apple");

    private final String id;

    OAuthProvider(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public static OAuthProvider fromId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("OAuth provider is required");
        }
        String normalized = id.trim().toLowerCase(Locale.ROOT);
        for (OAuthProvider provider : values()) {
            if (provider.id.equals(normalized)) {
                return provider;
            }
        }
        throw new IllegalArgumentException("Unsupported OAuth provider: " + id);
    }
}
