package com.panasiuk.pidkati.service.phone.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.config.phone.PhoneVerificationProperties;
import com.panasiuk.pidkati.service.phone.SmsSender;
import com.panasiuk.pidkati.service.phone.TwilioVerifyMessageTexts;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

/**
 * Twilio Verify OTP — Twilio generates, sends, and validates codes.
 *
 * @see <a href="https://www.twilio.com/docs/verify/api">Twilio Verify API</a>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TwilioVerifySmsSender implements SmsSender {

    private static final String VERIFY_BASE = "https://verify.twilio.com/v2/Services/";

    private final PhoneVerificationProperties phoneVerificationProperties;
    private final TwilioVerifyTemplateResolver templateResolver;
    private final TwilioVerifyMessageTexts messageTexts;
    private final WebClient.Builder webClientBuilder;
    private final ObjectMapper objectMapper;

    @Override
    public boolean delegatesVerificationToProvider() {
        return true;
    }

    @Override
    public void sendVerificationCode(String phoneE164, String code, String locale) {
        PhoneVerificationProperties.Twilio twilio = phoneVerificationProperties.getTwilio();
        if (!isConfigured()) {
            throw new IllegalStateException("Twilio Verify is not configured");
        }
        String url = VERIFY_BASE + twilio.getVerifyServiceSid().trim() + "/Verifications";
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", phoneE164);
        form.add("Channel", "sms");
        String verifyLocale = TwilioVerifyMessageTexts.resolveVerifyLocaleKey(locale);
        form.add("Locale", verifyLocale);
        String templateSid = templateResolver.resolveTemplateSid(locale);
        if (StringUtils.isNotBlank(templateSid)) {
            form.add("TemplateSid", templateSid);
        } else {
            log.debug(
                "No Verify TemplateSid for locale {} — expected SMS: {}",
                verifyLocale,
                messageTexts.expectedTemplateText(locale)
            );
        }

        try {
            postForm(url, twilio, form);
            log.info("Twilio Verify OTP sent to {}", maskPhone(phoneE164));
        } catch (WebClientResponseException e) {
            log.warn(
                "Failed to start Twilio Verify for {} — {}",
                maskPhone(phoneE164),
                twilioErrorSummary(e)
            );
            throw new IllegalStateException(resolveUserMessage(e));
        } catch (Exception e) {
            log.warn("Failed to start Twilio Verify for {} — {}", maskPhone(phoneE164), e.getMessage());
            throw new IllegalStateException("Failed to send verification SMS");
        }
    }

    @Override
    public boolean checkVerificationCode(String phoneE164, String code) {
        PhoneVerificationProperties.Twilio twilio = phoneVerificationProperties.getTwilio();
        if (!isConfigured()) {
            throw new IllegalStateException("Twilio Verify is not configured");
        }
        String url = VERIFY_BASE + twilio.getVerifyServiceSid().trim() + "/VerificationCheck";
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", phoneE164);
        form.add("Code", code);

        try {
            String body = postFormForBody(url, twilio, form);
            boolean approved = isApprovedStatus(body);
            if (!approved) {
                log.debug("Twilio Verify check for {} not approved", maskPhone(phoneE164));
            }
            return approved;
        } catch (WebClientResponseException e) {
            if (e.getStatusCode().value() == 404 || e.getStatusCode().value() == 400) {
                log.debug("Twilio Verify check rejected for {} — {}", maskPhone(phoneE164), twilioErrorSummary(e));
                return false;
            }
            log.warn(
                "Twilio Verify check failed for {} — {}",
                maskPhone(phoneE164),
                twilioErrorSummary(e)
            );
            throw new IllegalStateException(resolveUserMessage(e));
        } catch (Exception e) {
            log.warn("Twilio Verify check failed for {} — {}", maskPhone(phoneE164), e.getMessage());
            throw new IllegalStateException("Failed to verify SMS code");
        }
    }

    @Override
    public boolean isConfigured() {
        PhoneVerificationProperties.Twilio twilio = phoneVerificationProperties.getTwilio();
        return StringUtils.isNotBlank(twilio.getAccountSid())
            && StringUtils.isNotBlank(twilio.getAuthToken())
            && StringUtils.isNotBlank(twilio.getVerifyServiceSid());
    }

    boolean isApprovedStatus(String responseBody) {
        if (StringUtils.isBlank(responseBody)) {
            return false;
        }
        try {
            JsonNode status = objectMapper.readTree(responseBody).path("status");
            return "approved".equalsIgnoreCase(status.asText());
        } catch (Exception e) {
            return responseBody.contains("\"status\":\"approved\"")
                || responseBody.contains("\"status\": \"approved\"");
        }
    }

    private void postForm(String url, PhoneVerificationProperties.Twilio twilio, MultiValueMap<String, String> form) {
        postFormForBody(url, twilio, form);
    }

    private String postFormForBody(
            String url,
            PhoneVerificationProperties.Twilio twilio,
            MultiValueMap<String, String> form) {
        return webClientBuilder.build()
            .post()
            .uri(url)
            .headers(headers -> headers.setBasicAuth(twilio.getAccountSid(), twilio.getAuthToken()))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(BodyInserters.fromFormData(form))
            .retrieve()
            .bodyToMono(String.class)
            .block();
    }

    private String resolveUserMessage(WebClientResponseException error) {
        Integer code = TwilioSmsSender.parseTwilioErrorCode(error.getResponseBodyAsString());
        if (code != null && code == 21610) {
            return "Phone number is not verified in Twilio. Add it under Verified Caller IDs (trial).";
        }
        return "Failed to send verification SMS";
    }

    private String twilioErrorSummary(WebClientResponseException error) {
        String body = StringUtils.defaultString(error.getResponseBodyAsString()).trim();
        if (body.isEmpty()) {
            return "HTTP " + error.getStatusCode().value();
        }
        if (body.length() > 300) {
            body = body.substring(0, 300) + "...";
        }
        return "HTTP " + error.getStatusCode().value() + " " + body;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 6) {
            return "****";
        }
        return phone.substring(0, 4) + "****" + phone.substring(phone.length() - 2);
    }
}
