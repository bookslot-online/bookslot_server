package com.panasiuk.pidkati.service.users.oauth;

import com.panasiuk.pidkati.config.OAuthGoogleProperties;
import com.panasiuk.pidkati.config.OAuthProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GoogleOAuthClientTest {

    private GoogleOAuthClient client;

    @BeforeEach
    void setUp() {
        OAuthProperties properties = new OAuthProperties();
        properties.setGoogle(new OAuthGoogleProperties().setClientId("google-client-id"));
        client = new GoogleOAuthClient(properties, new RestTemplateBuilder());
    }

    @Test
    void rejectsMissingEmailVerified() {
        assertThrows(IllegalStateException.class, () -> GoogleOAuthClient.requireEmailVerified(null));
    }

    @Test
    void rejectsFalseEmailVerified() {
        assertThrows(IllegalStateException.class, () -> GoogleOAuthClient.requireEmailVerified(false));
    }

    @Test
    void acceptsTrueEmailVerified() {
        assertDoesNotThrow(() -> GoogleOAuthClient.requireEmailVerified(true));
    }

    @Test
    void blankExpectedNonceFailsClosed() {
        Jwt jwt = Jwt.withTokenValue("token")
            .header("alg", "none")
            .claim("nonce", "provided-nonce")
            .subject("sub")
            .build();
        assertThrows(IllegalStateException.class, () -> client.validateNonce(jwt, ""));
        assertThrows(IllegalStateException.class, () -> client.validateNonce(jwt, "   "));
        assertThrows(IllegalStateException.class, () -> client.validateNonce(jwt, null));
    }
}
