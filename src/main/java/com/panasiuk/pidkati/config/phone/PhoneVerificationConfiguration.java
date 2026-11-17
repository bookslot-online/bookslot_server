package com.panasiuk.pidkati.config.phone;

import com.panasiuk.pidkati.service.phone.SmsSender;
import com.panasiuk.pidkati.service.phone.impl.LoggingSmsSender;
import com.panasiuk.pidkati.service.phone.impl.TwilioSmsSender;
import com.panasiuk.pidkati.service.phone.impl.TwilioVerifySmsSender;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@RequiredArgsConstructor
public class PhoneVerificationConfiguration {

    private final PhoneVerificationProperties properties;
    private final LoggingSmsSender loggingSmsSender;
    private final TwilioSmsSender twilioSmsSender;
    private final TwilioVerifySmsSender twilioVerifySmsSender;

    @Bean
    public SmsSender smsSender() {
        String provider = properties.getSmsProvider();
        if ("twilio-verify".equalsIgnoreCase(provider)) {
            if (twilioVerifySmsSender.isConfigured()) {
                return twilioVerifySmsSender;
            }
            throw new IllegalStateException(
                "app.phone-verification.sms-provider is 'twilio-verify' but "
                    + "TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN, and TWILIO_VERIFY_SERVICE_SID are required"
            );
        }
        if ("twilio".equalsIgnoreCase(provider)) {
            if (twilioSmsSender.isConfigured()) {
                return twilioSmsSender;
            }
            throw new IllegalStateException(
                "app.phone-verification.sms-provider is 'twilio' but Twilio credentials are missing"
            );
        }
        if ("logging".equalsIgnoreCase(provider)) {
            return loggingSmsSender;
        }
        throw new IllegalStateException(
            "Unknown app.phone-verification.sms-provider: " + provider
                + " (use logging, twilio, or twilio-verify)"
        );
    }
}
