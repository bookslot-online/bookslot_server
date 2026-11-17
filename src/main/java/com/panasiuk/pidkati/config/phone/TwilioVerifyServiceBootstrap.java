package com.panasiuk.pidkati.config.phone;

import com.panasiuk.pidkati.service.phone.impl.TwilioVerifyTemplateResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

/**
 * Aligns the Twilio Verify Service friendly name with {@code sms-sender-id} (e.g. SushiBoss, not SAMPLE TEST).
 */
@Component
@ConditionalOnProperty(name = "app.phone-verification.sms-provider", havingValue = "twilio-verify")
@RequiredArgsConstructor
@Slf4j
public class TwilioVerifyServiceBootstrap implements ApplicationRunner {

    private final PhoneVerificationProperties phoneVerificationProperties;
    private final TwilioVerifyTemplateResolver templateResolver;
    private final WebClient.Builder webClientBuilder;

    @Override
    public void run(ApplicationArguments args) {
        PhoneVerificationProperties.Twilio twilio = phoneVerificationProperties.getTwilio();
        if (StringUtils.isAnyBlank(twilio.getAccountSid(), twilio.getAuthToken(), twilio.getVerifyServiceSid())) {
            return;
        }
        templateResolver.ensureDiscovered();
        syncVerifyService(twilio);
    }

    private void syncVerifyService(PhoneVerificationProperties.Twilio twilio) {
        String url = "https://verify.twilio.com/v2/Services/" + twilio.getVerifyServiceSid().trim();
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        String friendlyName = StringUtils.defaultIfBlank(phoneVerificationProperties.getSmsSenderId(), "SushiBoss");
        form.add("FriendlyName", StringUtils.left(friendlyName.trim(), 30));
        if (StringUtils.isNotBlank(twilio.getVerifyTemplateSid())) {
            form.add("DefaultTemplateSid", twilio.getVerifyTemplateSid().trim());
        }
        try {
            webClientBuilder.build()
                .post()
                .uri(url)
                .headers(headers -> headers.setBasicAuth(twilio.getAccountSid(), twilio.getAuthToken()))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters.fromFormData(form))
                .retrieve()
                .toBodilessEntity()
                .block();
            log.info("Twilio Verify service synced (FriendlyName={})", friendlyName);
        } catch (WebClientResponseException e) {
            log.warn("Twilio Verify service sync failed — HTTP {} {}", e.getStatusCode().value(), e.getResponseBodyAsString());
        } catch (Exception e) {
            log.warn("Twilio Verify service sync failed — {}", e.getMessage());
        }
    }
}
