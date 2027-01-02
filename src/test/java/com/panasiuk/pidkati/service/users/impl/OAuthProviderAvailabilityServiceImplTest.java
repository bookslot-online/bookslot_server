package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.config.OAuthAppleProperties;
import com.panasiuk.pidkati.config.OAuthGoogleProperties;
import com.panasiuk.pidkati.config.OAuthProperties;
import com.panasiuk.pidkati.dto.users.OAuthProvidersResponseDTO;
import com.panasiuk.pidkati.service.users.oauth.OAuthProvider;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OAuthProviderAvailabilityServiceImplTest {

    @Test
    void shouldDisableProvidersWhenConfigMissing() {
        OAuthProperties props = new OAuthProperties()
            .setGoogle(new OAuthGoogleProperties())
            .setApple(new OAuthAppleProperties());

        OAuthProviderAvailabilityServiceImpl service = new OAuthProviderAvailabilityServiceImpl(props);
        OAuthProvidersResponseDTO response = service.getProviders();
        Map<String, Boolean> providers = toMap(response);

        assertFalse(providers.get(OAuthProvider.GOOGLE.getId()));
        assertFalse(providers.get(OAuthProvider.APPLE.getId()));
    }

    @Test
    void shouldEnableProvidersWhenConfigured() throws Exception {
        OAuthProperties props = new OAuthProperties()
            .setGoogle(new OAuthGoogleProperties()
                .setClientId("google-client")
                .setClientSecret("google-secret")
                .setRedirectUri("https://example.com/oauth/google"))
            .setApple(new OAuthAppleProperties()
                .setClientId("apple-client")
                .setTeamId("team-id")
                .setKeyId("key-id")
                .setPrivateKey("private-key")
                .setRedirectUri("https://example.com/oauth/apple"));

        OAuthProviderAvailabilityServiceImpl service = new OAuthProviderAvailabilityServiceImpl(props);
        // The service gates each provider on a @Value feature flag (OAUTH_<PROVIDER>_ENABLED,
        // defaulting to true under Spring). This unit test constructs the service directly, so the
        // flags default to false; flip them on to verify the configuration-check branch.
        enableFlag(service, "googleEnabled", true);
        enableFlag(service, "appleEnabled", true);

        OAuthProvidersResponseDTO response = service.getProviders();
        Map<String, Boolean> providers = toMap(response);

        assertTrue(providers.get(OAuthProvider.GOOGLE.getId()));
        assertTrue(providers.get(OAuthProvider.APPLE.getId()));
    }

    private static void enableFlag(Object service, String fieldName, boolean value) throws Exception {
        java.lang.reflect.Field field = OAuthProviderAvailabilityServiceImpl.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.setBoolean(service, value);
    }

    private Map<String, Boolean> toMap(OAuthProvidersResponseDTO response) {
        return response.getProviders().stream()
            .collect(Collectors.toMap(
                provider -> provider.getId(),
                provider -> provider.isEnabled()
            ));
    }
}
