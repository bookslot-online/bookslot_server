package com.panasiuk.pidkati.service.phone.impl;

import com.panasiuk.pidkati.config.phone.PhoneVerificationProperties;
import com.panasiuk.pidkati.service.phone.TransactionalSmsService;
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

@Service
@RequiredArgsConstructor
@Slf4j
public class TwilioTransactionalSmsService implements TransactionalSmsService {

    private final PhoneVerificationProperties phoneVerificationProperties;
    private final WebClient.Builder webClientBuilder;

    @Override
    public void sendMessage(String phoneE164, String body) {
        PhoneVerificationProperties.Twilio twilio = phoneVerificationProperties.getTwilio();
        if (!isConfigured()) {
            throw new IllegalStateException("Twilio SMS is not configured");
        }
        List<String> fromCandidates = buildFromCandidates(twilio);
        String url = "https://api.twilio.com/2010-04-01/Accounts/" + twilio.getAccountSid() + "/Messages.json";

        WebClientResponseException lastFailure = null;
        for (int i = 0; i < fromCandidates.size(); i++) {
            String from = fromCandidates.get(i);
            try {
                postMessage(url, twilio, phoneE164, from, body);
                log.info("Twilio transactional SMS sent from {} to {}", from, maskPhone(phoneE164));
                return;
            } catch (WebClientResponseException e) {
                lastFailure = e;
                boolean hasNext = i + 1 < fromCandidates.size();
                if (hasNext && TwilioSmsSender.isSenderIdRejected(e.getResponseBodyAsString())) {
                    continue;
                }
                log.warn("Failed to send transactional SMS to {} — HTTP {}", maskPhone(phoneE164), e.getStatusCode().value());
                throw new IllegalStateException("Failed to send SMS");
            }
        }
        if (lastFailure != null) {
            log.warn("Failed to send transactional SMS to {} — HTTP {}", maskPhone(phoneE164), lastFailure.getStatusCode().value());
        }
        throw new IllegalStateException("Failed to send SMS");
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

    private List<String> buildFromCandidates(PhoneVerificationProperties.Twilio twilio) {
        String senderId = StringUtils.trimToNull(phoneVerificationProperties.getSmsSenderId());
        String fromNumber = StringUtils.trimToNull(twilio.getFromNumber());
        List<String> candidates = new ArrayList<>(2);
        if (senderId != null) {
            candidates.add(senderId);
        }
        if (fromNumber != null && !candidates.contains(fromNumber)) {
            candidates.add(fromNumber);
        }
        return candidates;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 6) {
            return "****";
        }
        return phone.substring(0, 4) + "****" + phone.substring(phone.length() - 2);
    }
}
