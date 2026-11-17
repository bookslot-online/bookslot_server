package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.config.OAuthAppleProperties;
import com.panasiuk.pidkati.config.OAuthGoogleProperties;
import com.panasiuk.pidkati.config.OAuthProperties;
import com.panasiuk.pidkati.dto.users.OAuthProviderStatusDTO;
import com.panasiuk.pidkati.dto.users.OAuthProvidersResponseDTO;
import com.panasiuk.pidkati.service.users.OAuthProviderAvailabilityService;
import com.panasiuk.pidkati.service.users.oauth.OAuthProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OAuthProviderAvailabilityServiceImpl implements OAuthProviderAvailabilityService {

    private final OAuthProperties oauthProperties;
    @Value("${OAUTH_GOOGLE_ENABLED:true}")
    private boolean googleEnabled;
    @Value("${OAUTH_APPLE_ENABLED:true}")
    private boolean appleEnabled;

    @Override
    public OAuthProvidersResponseDTO getProviders() {
        return new OAuthProvidersResponseDTO()
            .setProviders(List.of(
                buildProvider(OAuthProvider.GOOGLE, googleEnabled && isGoogleConfigured(oauthProperties.getGoogle())),
                buildProvider(OAuthProvider.APPLE, appleEnabled && isAppleConfigured(oauthProperties.getApple()))
            ));
    }

    private OAuthProviderStatusDTO buildProvider(OAuthProvider provider, boolean enabled) {
        return new OAuthProviderStatusDTO()
            .setId(provider.getId())
            .setEnabled(enabled);
    }

    private boolean isGoogleConfigured(OAuthGoogleProperties google) {
        return google != null
            && StringUtils.hasText(google.getClientId())
            && StringUtils.hasText(google.getClientSecret())
            && StringUtils.hasText(google.getRedirectUri());
    }

    private boolean isAppleConfigured(OAuthAppleProperties apple) {
        return apple != null
            && StringUtils.hasText(apple.getClientId())
            && StringUtils.hasText(apple.getTeamId())
            && StringUtils.hasText(apple.getKeyId())
            && StringUtils.hasText(apple.getPrivateKey())
            && StringUtils.hasText(apple.getRedirectUri());
    }
}
