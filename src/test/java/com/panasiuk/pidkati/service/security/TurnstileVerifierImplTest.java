package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.config.security.CaptchaProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TurnstileVerifierImplTest {

    private static final String VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";
    private static final String REMOTE_IP = "203.0.113.9";

    @Mock
    private RestTemplate restTemplate;

    private CaptchaProperties properties;
    private TurnstileVerifierImpl verifier;

    @BeforeEach
    void setUp() {
        properties = new CaptchaProperties();
        properties.setSecret("test-secret");
        properties.setVerifyUrl(VERIFY_URL);
        properties.setExpectedAction("login");
        properties.setHostnames("localhost,127.0.0.1");
        verifier = new TurnstileVerifierImpl(properties, restTemplate);
    }

    @Test
    void returnsFalseWhenHttpCallFails() {
        when(restTemplate.postForEntity(eq(VERIFY_URL), any(HttpEntity.class), eq(Map.class)))
            .thenThrow(new RestClientException("timeout"));

        assertFalse(verifier.verify("token-from-widget", REMOTE_IP, "login"));
    }

    @Test
    void returnsTrueWhenSuccessActionAndHostnameMatch() {
        stubSiteverify(Map.of(
            "success", true,
            "action", "login",
            "hostname", "localhost"
        ));

        assertTrue(verifier.verify("token-from-widget", REMOTE_IP, "login"));
        assertEquals(REMOTE_IP, postedRemoteIp());
    }

    @Test
    void returnsFalseWhenActionMismatches() {
        stubSiteverify(Map.of(
            "success", true,
            "action", "signup",
            "hostname", "localhost"
        ));

        assertFalse(verifier.verify("token-from-widget", REMOTE_IP, "login"));
    }

    @Test
    void returnsFalseWhenExpectedActionDoesNotMatchSiteverify() {
        stubSiteverify(Map.of(
            "success", true,
            "action", "login",
            "hostname", "localhost"
        ));

        assertFalse(verifier.verify("token-from-widget", REMOTE_IP, "register"));
    }

    @Test
    void returnsTrueWhenExpectedActionMatchesSiteverify() {
        stubSiteverify(Map.of(
            "success", true,
            "action", "otp",
            "hostname", "localhost"
        ));

        assertTrue(verifier.verify("token-from-widget", REMOTE_IP, "otp"));
    }

    @Test
    void returnsFalseWhenHostnameNotAllowlisted() {
        stubSiteverify(Map.of(
            "success", true,
            "action", "login",
            "hostname", "evil.example"
        ));

        assertFalse(verifier.verify("token-from-widget", REMOTE_IP, "login"));
    }

    @Test
    void productionRejectsLocalhostHostnameEvenIfListedInEnv() {
        properties.setHostnames("bookslot.online,localhost");
        properties.setRejectLocalhostHostnames(true);
        stubSiteverify(Map.of(
            "success", true,
            "action", "login",
            "hostname", "localhost"
        ));

        assertFalse(verifier.verify("token-from-widget", REMOTE_IP, "login"));
    }

    @Test
    void returnsFalseWhenAllowlistEmpty() {
        properties.setHostnames("");

        assertFalse(verifier.verify("token-from-widget", REMOTE_IP, "login"));
        verify(restTemplate, never()).postForEntity(eq(VERIFY_URL), any(HttpEntity.class), eq(Map.class));
    }

    @Test
    void returnsFalseWhenTokenExceedsMaxLength() {
        String oversized = "x".repeat(TurnstileVerifierImpl.MAX_TOKEN_LENGTH + 1);

        assertFalse(verifier.verify(oversized, REMOTE_IP, "login"));
        verify(restTemplate, never()).postForEntity(eq(VERIFY_URL), any(HttpEntity.class), eq(Map.class));
    }

    private void stubSiteverify(Map<String, Object> body) {
        when(restTemplate.postForEntity(eq(VERIFY_URL), any(HttpEntity.class), eq(Map.class)))
            .thenReturn(ResponseEntity.ok(body));
    }

    @SuppressWarnings("unchecked")
    private String postedRemoteIp() {
        ArgumentCaptor<HttpEntity<MultiValueMap<String, String>>> captor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).postForEntity(eq(VERIFY_URL), captor.capture(), eq(Map.class));
        return captor.getValue().getBody().getFirst("remoteip");
    }
}
