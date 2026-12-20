package com.panasiuk.pidkati.service.users.oauth;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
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

import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Objects;

@Service
@Slf4j
public class AppleOAuthClient implements OAuthProviderClient {

    private static final String TOKEN_URL = "https://appleid.apple.com/auth/token";
    private static final String JWK_SET_URI = "https://appleid.apple.com/auth/keys";
    private static final String ISSUER = "https://appleid.apple.com";
    private static final long CLIENT_SECRET_TTL_SECONDS = 300L;

    private final OAuthProperties oauthProperties;
    private final RestTemplate restTemplate;
    private final JwtDecoder jwtDecoder;

    public AppleOAuthClient(OAuthProperties oauthProperties, RestTemplateBuilder restTemplateBuilder) {
        this.oauthProperties = oauthProperties;
        this.restTemplate = restTemplateBuilder.build();
        this.jwtDecoder = buildDecoder(oauthProperties.getApple().getClientId());
    }

    @Override
    public OAuthProvider getProvider() {
        return OAuthProvider.APPLE;
    }

    @Override
    public OAuthUserInfo exchangeCodeForUserInfo(String code, String redirectUri, String nonce) {
        AppleTokenResponse tokenResponse = exchangeCodeForToken(code, redirectUri);
        Jwt jwt = decodeIdToken(tokenResponse.getIdToken());

        validateNonce(jwt, nonce);
        String email = jwt.getClaimAsString("email");
        requireEmailVerified(jwt.getClaim("email_verified"));
        if (email == null || email.isBlank()) {
            throw new IllegalStateException("Apple OAuth response missing email");
        }

        return new OAuthUserInfo()
            .setProvider(OAuthProvider.APPLE)
            .setSubject(jwt.getSubject())
            .setEmail(email)
            .setEmailVerified(true)
            .setFirstName(jwt.getClaimAsString("given_name"))
            .setLastName(jwt.getClaimAsString("family_name"));
    }

    private AppleTokenResponse exchangeCodeForToken(String code, String redirectUri) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Apple OAuth code is required");
        }

        if (oauthProperties.getApple().getClientId() == null || oauthProperties.getApple().getClientId().isBlank()) {
            throw new IllegalStateException("Apple OAuth client id is not configured");
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", oauthProperties.getApple().getClientId());
        form.add("client_secret", buildClientSecret());
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", redirectUri);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        ResponseEntity<AppleTokenResponse> response = restTemplate.postForEntity(
            TOKEN_URL,
            new HttpEntity<>(form, headers),
            AppleTokenResponse.class
        );

        AppleTokenResponse body = response.getBody();
        if (body == null || body.getIdToken() == null || body.getIdToken().isBlank()) {
            throw new IllegalStateException("Apple OAuth token response is missing id_token");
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
        boolean verified = Boolean.TRUE.equals(emailVerified) || "true".equals(emailVerified);
        if (!verified) {
            throw new IllegalStateException("Apple OAuth email is not verified");
        }
    }

    void validateNonce(Jwt jwt, String expectedNonce) {
        if (expectedNonce == null || expectedNonce.isBlank()) {
            throw new IllegalStateException("Apple OAuth nonce is required");
        }
        String nonce = jwt.getClaimAsString("nonce");
        if (nonce == null || !nonce.equals(expectedNonce)) {
            throw new IllegalStateException("Apple OAuth nonce validation failed");
        }
    }

    private String buildClientSecret() {
        try {
            String privateKeyValue = normalizePrivateKey(oauthProperties.getApple().getPrivateKey());
            PrivateKey privateKey = loadPrivateKey(privateKeyValue);
            Instant now = Instant.now();
            Instant expiry = now.plusSeconds(CLIENT_SECRET_TTL_SECONDS);

            JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(oauthProperties.getApple().getTeamId())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiry))
                .audience(ISSUER)
                .subject(oauthProperties.getApple().getClientId())
                .build();

            JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.ES256)
                .type(JOSEObjectType.JWT)
                .keyID(oauthProperties.getApple().getKeyId())
                .build();

            SignedJWT jwt = new SignedJWT(header, claims);
            JWSSigner signer = new ECDSASigner((ECPrivateKey) privateKey);
            jwt.sign(signer);
            return jwt.serialize();
        } catch (Exception e) {
            log.error("Failed to build Apple OAuth client secret", e);
            throw new IllegalStateException("Apple OAuth client secret generation failed", e);
        }
    }

    private String normalizePrivateKey(String privateKey) {
        if (privateKey == null || privateKey.isBlank()) {
            throw new IllegalStateException("Apple OAuth private key is not configured");
        }
        return privateKey.replace("\\n", "\n");
    }

    private PrivateKey loadPrivateKey(String privateKey) throws Exception {
        String key = privateKey
            .replace("-----BEGIN PRIVATE KEY-----", "")
            .replace("-----END PRIVATE KEY-----", "")
            .replaceAll("\\s", "");
        byte[] decoded = Base64.getDecoder().decode(key);
        PKCS8EncodedKeySpec keySpec = new PKCS8EncodedKeySpec(decoded);
        KeyFactory keyFactory = KeyFactory.getInstance("EC");
        return keyFactory.generatePrivate(keySpec);
    }
}
