package com.panasiuk.pidkati.service.phone.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.config.phone.PhoneVerificationProperties;
import com.panasiuk.pidkati.service.phone.TwilioVerifyMessageTexts;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves Twilio Verify {@code TemplateSid} so SMS bodies match {@code phone.verification} i18n strings.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TwilioVerifyTemplateResolver {

    private static final String TEMPLATES_URL = "https://verify.twilio.com/v2/Templates";

    private final PhoneVerificationProperties phoneVerificationProperties;
    private final TwilioVerifyMessageTexts messageTexts;
    private final WebClient.Builder webClientBuilder;
    private final ObjectMapper objectMapper;

    private final Map<String, String> localeTemplateSids = new ConcurrentHashMap<>();
    private volatile boolean discoveryAttempted;

    public String resolveTemplateSid(String locale) {
        PhoneVerificationProperties.Twilio twilio = phoneVerificationProperties.getTwilio();
        if (StringUtils.isNotBlank(twilio.getVerifyTemplateSid())) {
            return twilio.getVerifyTemplateSid().trim();
        }
        String verifyLocale = TwilioVerifyMessageTexts.resolveVerifyLocaleKey(locale);
        String configured = twilio.getVerifyTemplateSids().get(verifyLocale);
        if (StringUtils.isNotBlank(configured)) {
            return configured.trim();
        }
        ensureDiscovered();
        return localeTemplateSids.get(verifyLocale);
    }

    public void ensureDiscovered() {
        if (discoveryAttempted) {
            return;
        }
        synchronized (this) {
            if (discoveryAttempted) {
                return;
            }
            discoveryAttempted = true;
            discoverFromTwilio();
        }
    }

    private void discoverFromTwilio() {
        PhoneVerificationProperties.Twilio twilio = phoneVerificationProperties.getTwilio();
        if (StringUtils.isBlank(twilio.getAccountSid()) || StringUtils.isBlank(twilio.getAuthToken())) {
            return;
        }
        try {
            String body = webClientBuilder.build()
                .get()
                .uri(TEMPLATES_URL + "?PageSize=100")
                .headers(headers -> headers.setBasicAuth(twilio.getAccountSid(), twilio.getAuthToken()))
                .retrieve()
                .bodyToMono(String.class)
                .block();
            indexTemplates(body);
        } catch (WebClientResponseException e) {
            log.warn("Could not list Twilio Verify templates — {}", summarize(e));
            logTemplateSetupHint();
        } catch (Exception e) {
            log.warn("Could not list Twilio Verify templates — {}", e.getMessage());
            logTemplateSetupHint();
        }
    }

    private void indexTemplates(String responseBody) {
        if (StringUtils.isBlank(responseBody)) {
            logTemplateSetupHint();
            return;
        }
        try {
            JsonNode templates = objectMapper.readTree(responseBody).path("templates");
            if (!templates.isArray()) {
                logTemplateSetupHint();
                return;
            }
            Map<String, String> expectedByLocale = buildExpectedByLocale();
            for (JsonNode template : templates) {
                String sid = template.path("sid").asText("");
                if (!sid.startsWith("HJ")) {
                    continue;
                }
                JsonNode translations = template.path("translations");
                if (!translations.isObject()) {
                    continue;
                }
                Iterator<Map.Entry<String, JsonNode>> fields = translations.fields();
                while (fields.hasNext()) {
                    Map.Entry<String, JsonNode> entry = fields.next();
                    String localeKey = entry.getKey().toLowerCase();
                    String text = normalizeTemplateText(entry.getValue().path("text").asText(""));
                    String expected = expectedByLocale.get(localeKey);
                    if (expected != null && expected.equals(text)) {
                        localeTemplateSids.putIfAbsent(localeKey, sid);
                        log.info("Twilio Verify template matched for locale {}: {}", localeKey, sid);
                    }
                }
            }
            if (localeTemplateSids.isEmpty()) {
                log.warn("No Twilio Verify template matched app SMS copy — using Verify default wording");
                logTemplateSetupHint();
            }
        } catch (Exception e) {
            log.warn("Failed to parse Twilio Verify templates — {}", e.getMessage());
            logTemplateSetupHint();
        }
    }

    private Map<String, String> buildExpectedByLocale() {
        Map<String, String> expected = new HashMap<>();
        for (String appLocale : messageTexts.supportedAppLocales()) {
            String verifyLocale = TwilioVerifyMessageTexts.resolveVerifyLocaleKey(appLocale);
            expected.put(verifyLocale, normalizeTemplateText(messageTexts.expectedTemplateText(appLocale)));
        }
        return expected;
    }

    private void logTemplateSetupHint() {
        log.warn(
            "To match SushiBoss SMS copy exactly, create a Twilio Verify custom/pre-approved template per locale "
                + "and set TWILIO_VERIFY_TEMPLATE_SID or twilio.verify-template-sids.<locale>. Expected texts:"
        );
        for (String appLocale : messageTexts.supportedAppLocales()) {
            String verifyLocale = TwilioVerifyMessageTexts.resolveVerifyLocaleKey(appLocale);
            log.warn("  [{}] {}", verifyLocale, messageTexts.expectedTemplateText(appLocale));
        }
    }

    static String normalizeTemplateText(String text) {
        return text == null ? "" : text.trim().replaceAll("\\s+", " ");
    }

    private String summarize(WebClientResponseException error) {
        String body = StringUtils.defaultString(error.getResponseBodyAsString()).trim();
        if (body.length() > 200) {
            body = body.substring(0, 200) + "...";
        }
        return "HTTP " + error.getStatusCode().value() + " " + body;
    }
}
