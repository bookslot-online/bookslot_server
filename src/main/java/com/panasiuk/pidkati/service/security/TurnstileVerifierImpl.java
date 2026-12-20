package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.config.security.CaptchaProperties;
import lombok.extern.slf4j.Slf4j;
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
import java.util.Map;

@Service
@Slf4j
public class TurnstileVerifierImpl implements TurnstileVerifier {

    private static final Duration VERIFY_TIMEOUT = Duration.ofSeconds(5);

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
    public boolean verify(String captchaToken) {
        if (captchaToken == null || captchaToken.isBlank()) {
            return false;
        }
        String secret = properties.getSecret();
        if (secret == null || secret.isBlank()) {
            return false;
        }
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("secret", secret);
            form.add("response", captchaToken);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            ResponseEntity<Map> response = restTemplate.postForEntity(
                properties.getVerifyUrl(),
                new HttpEntity<>(form, headers),
                Map.class
            );
            return siteverifySucceeded(response);
        } catch (RestClientException e) {
            log.warn("Turnstile siteverify failed closed: {}", e.getMessage());
            return false;
        }
    }

    private static boolean siteverifySucceeded(ResponseEntity<Map> response) {
        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            return false;
        }
        return Boolean.TRUE.equals(response.getBody().get("success"));
    }
}
