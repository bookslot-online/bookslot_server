package com.panasiuk.pidkati.service.users.oauth;

import com.panasiuk.pidkati.config.OAuthProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.util.Objects;

@Service
@Slf4j
public class GoogleOAuthClient implements OAuthProviderClient {

    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String JWK_SET_URI = "https://www.googleapis.com/oauth2/v3/certs";
    private static final String ISSUER = "https://accounts.google.com";

    private final OAuthProperties oauthProperties;
    private final RestTemplate restTemplate;
    private final JwtDecoder jwtDecoder;

    public GoogleOAuthClient(OAuthProperties oauthProperties, RestTemplateBuilder restTemplateBuilder) {
        this.oauthProperties = oauthProperties;
        this.restTemplate = restTemplateBuilder.build();
        this.jwtDecoder = buildDecoder(oauthProperties.getGoogle().getClientId());
    }

    @Override
    public OAuthProvider getProvider() {
        return OAuthProvider.GOOGLE;
    }

    @Override
    public OAuthUserInfo exchangeCodeForUserInfo(String code, String redirectUri, String nonce) {
        GoogleTokenResponse tokenResponse = exchangeCodeForToken(code, redirectUri);
        Jwt jwt = decodeIdToken(tokenResponse.getIdToken());

        validateNonce(jwt, nonce);
        String email = jwt.getClaimAsString("email");
        requireEmailVerified(jwt.getClaim("email_verified"));
        if (email == null || email.isBlank()) {
            throw new IllegalStateException("Google OAuth response missing email");
        }

        return new OAuthUserInfo()
            .setProvider(OAuthProvider.GOOGLE)
            .setSubject(jwt.getSubject())
            .setEmail(email)
            .setEmailVerified(true)
            .setFirstName(jwt.getClaimAsString("given_name"))
            .setLastName(jwt.getClaimAsString("family_name"))
            .setLocale(jwt.getClaimAsString("locale"));
    }

    private GoogleTokenResponse exchangeCodeForToken(String code, String redirectUri) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Google OAuth code is required");
        }

        OAuthProperties oauthConfig = oauthProperties;
        if (oauthConfig.getGoogle().getClientId() == null || oauthConfig.getGoogle().getClientId().isBlank()) {
            throw new IllegalStateException("Google OAuth client id is not configured");
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", oauthConfig.getGoogle().getClientId());
        form.add("client_secret", oauthConfig.getGoogle().getClientSecret());
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", redirectUri);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        ResponseEntity<GoogleTokenResponse> response = restTemplate.postForEntity(
            TOKEN_URL,
            new HttpEntity<>(form, headers),
            GoogleTokenResponse.class
        );

        GoogleTokenResponse body = response.getBody();
        if (body == null || body.getIdToken() == null || body.getIdToken().isBlank()) {
            throw new IllegalStateException("Google OAuth token response is missing id_token");
        }
        return body;
    }

    private Jwt decodeIdToken(String idToken) {
        return jwtDecoder.decode(Objects.requireNonNull(idToken));
    }

    private JwtDecoder buildDecoder(String audience) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(JWK_SET_URI).build();
        OAuth2TokenValidator<Jwt> issuerValidator = JwtValidators.createDefaultWithIssuer(ISSUER);
        OAuth2TokenValidator<Jwt> audienceValidator = new AudienceValidator(audience);
        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(issuerValidator, audienceValidator);
        decoder.setJwtValidator(validator);
        return decoder;
    }

    static void requireEmailVerified(Object emailVerified) {
        if (emailVerified == null || !Boolean.TRUE.equals(emailVerified)) {
            throw new IllegalStateException("Google OAuth email is not verified");
        }
    }

    void validateNonce(Jwt jwt, String expectedNonce) {
        if (expectedNonce == null || expectedNonce.isBlank()) {
            throw new IllegalStateException("Google OAuth nonce is required");
        }
        String nonce = jwt.getClaimAsString("nonce");
        if (nonce == null || !nonce.equals(expectedNonce)) {
            throw new IllegalStateException("Google OAuth nonce validation failed");
        }
    }
}
