package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.config.security.CaptchaProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TurnstileVerifierImplTest {

    private static final String VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";

    @Mock
    private RestTemplate restTemplate;

    private TurnstileVerifierImpl verifier;

    @BeforeEach
    void setUp() {
        CaptchaProperties properties = new CaptchaProperties();
        properties.setSecret("test-secret");
        properties.setVerifyUrl(VERIFY_URL);
        verifier = new TurnstileVerifierImpl(properties, restTemplate);
    }

    @Test
    void returnsFalseWhenHttpCallFails() {
        when(restTemplate.postForEntity(eq(VERIFY_URL), any(HttpEntity.class), eq(Map.class)))
            .thenThrow(new RestClientException("timeout"));

        assertFalse(verifier.verify("token-from-widget"));
    }

    @Test
    void returnsTrueWhenSiteverifySuccessTrue() {
        when(restTemplate.postForEntity(eq(VERIFY_URL), any(HttpEntity.class), eq(Map.class)))
            .thenReturn(ResponseEntity.ok(Map.of("success", true)));

        assertTrue(verifier.verify("token-from-widget"));
    }
}
