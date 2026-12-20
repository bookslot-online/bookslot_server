package com.panasiuk.pidkati.service.users.oauth;

import com.panasiuk.pidkati.config.OAuthAppleProperties;
import com.panasiuk.pidkati.config.OAuthProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AppleOAuthClientTest {

    private AppleOAuthClient client;

    @BeforeEach
    void setUp() {
        OAuthProperties properties = new OAuthProperties();
        properties.setApple(new OAuthAppleProperties().setClientId("apple-client-id"));
        client = new AppleOAuthClient(properties, new RestTemplateBuilder());
    }

    @Test
    void rejectsMissingEmailVerified() {
        assertThrows(IllegalStateException.class, () -> AppleOAuthClient.requireEmailVerified(null));
    }

    @Test
    void rejectsFalseEmailVerified() {
        assertThrows(IllegalStateException.class, () -> AppleOAuthClient.requireEmailVerified(false));
        assertThrows(IllegalStateException.class, () -> AppleOAuthClient.requireEmailVerified("false"));
    }

    @Test
    void acceptsBooleanTrueAndStringTrue() {
        assertDoesNotThrow(() -> AppleOAuthClient.requireEmailVerified(Boolean.TRUE));
        assertDoesNotThrow(() -> AppleOAuthClient.requireEmailVerified("true"));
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
