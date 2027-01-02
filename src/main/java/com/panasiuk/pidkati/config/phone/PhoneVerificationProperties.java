package com.panasiuk.pidkati.config.phone;

import java.util.Map;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.phone-verification")
public class PhoneVerificationProperties {

    private int codeTtlSeconds = 600;

    private int tokenTtlSeconds = 900;

    private int maxAttempts = 5;

    private int resendCooldownSeconds = 60;

    /** Max SMS sends per phone number within a rolling hour window. */
    private int maxSendPerHour = 5;

    /**
     * Max SMS sends per client IP within a rolling hour window.
     * In-memory unless {@link com.panasiuk.pidkati.security.ratelimit.RateLimiterFactory} has Redis
     * ({@code REDIS_URL}, same as bookings) so replicas share the hourly bucket.
     */
    private int maxSendPerIpPerHour = 5;

    /** logging | twilio (Messages API) | twilio-verify (Verify API) */
    private String smsProvider = "logging";

    /**
     * Alphanumeric Twilio {@code From} — shown on the recipient's phone as the sender name
     * (e.g. Bookslot instead of a +1 number). Not supported on all routes (e.g. US domestic SMS).
     */
    private String smsSenderId = "Bookslot";

    private Twilio twilio = new Twilio();

    @Getter
    @Setter
    public static class Twilio {
        private String accountSid = "";
        private String authToken = "";
        private String fromNumber = "";
        /** Verify Service SID (starts with VA). Required when sms-provider is twilio-verify. */
        private String verifyServiceSid = "";
        /** Optional default Verify template (HJ…) matching {@code phone.verification} i18n for all locales. */
        private String verifyTemplateSid = "";
        /** Per-locale Verify template SIDs, e.g. uk: HJ…, cs: HJ… */
        private Map<String, String> verifyTemplateSids = new java.util.LinkedHashMap<>();
    }
}
