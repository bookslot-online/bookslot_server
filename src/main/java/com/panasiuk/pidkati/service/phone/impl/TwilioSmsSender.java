package com.panasiuk.pidkati.service.phone.impl;

import com.panasiuk.pidkati.config.phone.PhoneVerificationProperties;
import com.panasiuk.pidkati.service.phone.PhoneVerificationMessageService;
import com.panasiuk.pidkati.service.phone.SmsSender;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Twilio SMS sender. Twilio trial includes 100 free SMS (30 days, no credit card required).
 * @see <a href="https://www.twilio.com/docs/usage/trials">Twilio trial account</a>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TwilioSmsSender implements SmsSender {

    private static final Pattern TWILIO_ERROR_CODE = Pattern.compile("\"code\":(\\d+)");

    private final PhoneVerificationProperties phoneVerificationProperties;
    private final PhoneVerificationMessageService messageService;
    private final WebClient.Builder webClientBuilder;

    @Override
    public void sendVerificationCode(String phoneE164, String code, String locale) {
        PhoneVerificationProperties.Twilio twilio = phoneVerificationProperties.getTwilio();
        if (!isConfigured()) {
            throw new IllegalStateException("Twilio SMS is not configured");
        }
        String message = messageService.buildMessage(code, locale);
        List<String> fromCandidates = buildFromCandidates(twilio);
        String url = "https://api.twilio.com/2010-04-01/Accounts/" + twilio.getAccountSid() + "/Messages.json";

        WebClientResponseException lastFailure = null;
        for (int i = 0; i < fromCandidates.size(); i++) {
            String from = fromCandidates.get(i);
            try {
                postMessage(url, twilio, phoneE164, from, message);
                log.info("Twilio SMS sent from {} to {}", from, maskPhone(phoneE164));
                return;
            } catch (WebClientResponseException e) {
                lastFailure = e;
                boolean hasNext = i + 1 < fromCandidates.size();
                if (hasNext && canFallbackToPhoneNumber(from, fromCandidates.get(i + 1), e)) {
                    log.warn(
                        "Twilio rejected sender {} for {} — {}. Retrying with {}",
                        from,
                        maskPhone(phoneE164),
                        twilioErrorSummary(e),
                        fromCandidates.get(i + 1)
                    );
                    continue;
                }
                log.warn(
                    "Failed to send Twilio SMS from {} to {} — {}",
                    from,
                    maskPhone(phoneE164),
                    twilioErrorSummary(e)
                );
                throw new IllegalStateException("Failed to send verification SMS");
            } catch (Exception e) {
                log.warn(
                    "Failed to send Twilio SMS from {} to {} — {}",
                    from,
                    maskPhone(phoneE164),
                    e.getMessage()
                );
                throw new IllegalStateException("Failed to send verification SMS");
            }
        }
        if (lastFailure != null) {
            log.warn(
                "Failed to send Twilio SMS to {} — {}",
                maskPhone(phoneE164),
                twilioErrorSummary(lastFailure)
            );
        }
        throw new IllegalStateException("Failed to send verification SMS");
    }

    @Override
    public boolean isConfigured() {
        PhoneVerificationProperties.Twilio twilio = phoneVerificationProperties.getTwilio();
        return StringUtils.isNotBlank(twilio.getAccountSid())
            && StringUtils.isNotBlank(twilio.getAuthToken())
            && !buildFromCandidates(twilio).isEmpty();
    }

    private void postMessage(
            String url,
            PhoneVerificationProperties.Twilio twilio,
            String phoneE164,
            String from,
            String message) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", phoneE164);
        form.add("From", from);
        form.add("Body", message);

        webClientBuilder.build()
            .post()
            .uri(url)
            .headers(headers -> headers.setBasicAuth(twilio.getAccountSid(), twilio.getAuthToken()))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(BodyInserters.fromFormData(form))
            .retrieve()
            .toBodilessEntity()
            .block();
    }

    /**
     * Prefer alphanumeric sender ID (e.g. Bookslot); {@code from-number} is used when Twilio rejects it
     * (e.g. trial account error 21267).
     */
    private List<String> buildFromCandidates(PhoneVerificationProperties.Twilio twilio) {
        String senderId = StringUtils.trimToNull(phoneVerificationProperties.getSmsSenderId());
        String fromNumber = TwilioFromNumbers.e164OrNull(twilio.getFromNumber());
        List<String> candidates = new ArrayList<>(2);
        if (senderId != null) {
            candidates.add(senderId);
        }
        if (fromNumber != null && !candidates.contains(fromNumber)) {
            candidates.add(fromNumber);
        }
        return candidates;
    }

    private boolean canFallbackToPhoneNumber(
            String attemptedFrom,
            String nextFrom,
            WebClientResponseException error) {
        if (!Objects.equals(attemptedFrom, phoneVerificationProperties.getSmsSenderId())) {
            return false;
        }
        if (StringUtils.isBlank(nextFrom) || Objects.equals(attemptedFrom, nextFrom)) {
            return false;
        }
        if (!error.getStatusCode().is4xxClientError()) {
            return false;
        }
        return isSenderIdRejected(error.getResponseBodyAsString());
    }

    static boolean isSenderIdRejected(String responseBody) {
        if (StringUtils.isBlank(responseBody)) {
            return false;
        }
        if (responseBody.contains("Alphanumeric Sender ID")) {
            return true;
        }
        Integer code = parseTwilioErrorCode(responseBody);
        return code != null && (code == 21267 || code == 21212 || code == 21612);
    }

    static Integer parseTwilioErrorCode(String responseBody) {
        Matcher matcher = TWILIO_ERROR_CODE.matcher(responseBody);
        if (!matcher.find()) {
            return null;
        }
        try {
            return Integer.parseInt(matcher.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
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
