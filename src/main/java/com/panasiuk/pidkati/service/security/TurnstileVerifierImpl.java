package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.config.security.CaptchaProperties;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@Slf4j
public class TurnstileVerifierImpl implements TurnstileVerifier {

    static final int MAX_TOKEN_LENGTH = 2048;

    private static final Duration VERIFY_TIMEOUT = Duration.ofSeconds(10);

    private final CaptchaProperties properties;
    private final RestTemplate restTemplate;

    @Autowired
    public TurnstileVerifierImpl(CaptchaProperties properties, RestTemplateBuilder restTemplateBuilder) {
        this(properties, restTemplateBuilder
            .connectTimeout(VERIFY_TIMEOUT)
            .readTimeout(VERIFY_TIMEOUT)
            .build());
    }

    TurnstileVerifierImpl(CaptchaProperties properties, RestTemplate restTemplate) {
        this.properties = properties;
        this.restTemplate = restTemplate;
    }

    @Override
    public boolean verify(String captchaToken, String remoteIp, String expectedAction) {
        if (!tokenIsUsable(captchaToken)) {
            log.warn("Turnstile rejected: token missing or too long");
            return false;
        }
        if (StringUtils.isBlank(properties.getSecret())) {
            log.warn("Turnstile rejected: secret not configured");
            return false;
        }
        if (StringUtils.isBlank(expectedAction)) {
            log.warn("Turnstile rejected: expected action blank");
            return false;
        }
        Set<String> expectedHostnames = TurnstileHostnameAllowlist.parse(
            properties.getHostnames(),
            properties.isRejectLocalhostHostnames()
        );
        if (expectedHostnames.isEmpty()) {
            log.warn("Turnstile rejected: hostname allowlist empty");
            return false;
        }
        try {
            return siteverifyAccepted(postSiteverify(captchaToken, remoteIp), expectedHostnames, expectedAction);
        } catch (RestClientException e) {
            log.warn("Turnstile siteverify failed closed: {}", e.getMessage());
            return false;
        }
    }

    private static boolean tokenIsUsable(String captchaToken) {
        return StringUtils.isNotBlank(captchaToken) && captchaToken.length() <= MAX_TOKEN_LENGTH;
    }

    private Map<?, ?> postSiteverify(String captchaToken, String remoteIp) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("secret", properties.getSecret());
        form.add("response", captchaToken);
        if (StringUtils.isNotBlank(remoteIp)) {
            form.add("remoteip", remoteIp.trim());
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        ResponseEntity<Map> response = restTemplate.postForEntity(
            properties.getVerifyUrl(),
            new HttpEntity<>(form, headers),
            Map.class
        );
        if (!response.getStatusCode().is2xxSuccessful()) {
            throw new RestClientException("siteverify " + response.getStatusCode().value());
        }
        return response.getBody();
    }

    private boolean siteverifyAccepted(Map<?, ?> result, Set<String> expectedHostnames, String expectedAction) {
        String rejection = describeSiteverifyRejection(result, expectedHostnames, expectedAction);
        if (rejection != null) {
            log.warn("Turnstile rejected: {}", rejection);
            return false;
        }
        return true;
    }

    static String describeSiteverifyRejection(
            Map<?, ?> result,
            Set<String> expectedHostnames,
            String expectedAction) {
        if (result == null) {
            return "empty siteverify body";
        }
        if (!Boolean.TRUE.equals(result.get("success"))) {
            return "success=false error-codes=" + result.get("error-codes")
                + " hostname=" + result.get("hostname")
                + " action=" + result.get("action");
        }
        Object action = result.get("action");
        if (!expectedAction.equals(action)) {
            return "action expected=" + expectedAction + " actual=" + action;
        }
        Object hostname = result.get("hostname");
        if (!(hostname instanceof String hostnameValue) || StringUtils.isBlank(hostnameValue)) {
            return "hostname missing";
        }
        String normalized = hostnameValue.trim().toLowerCase(Locale.ROOT);
        if (!expectedHostnames.contains(normalized)) {
            return "hostname not allowlisted hostname=" + normalized;
        }
        return null;
    }
}
