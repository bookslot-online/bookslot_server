package com.panasiuk.pidkati.config.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.mfa")
public class MfaProperties {

    /** Display name in Authenticator apps (otpauth issuer). Override via app.mfa.issuer / MFA_ISSUER. */
    private String issuer = "SUSHIBOSS";

    /**
     * AES-256-GCM key for TOTP secrets at rest. Bind {@code MFA_TOKEN_ENCRYPTION_KEY}.
     * Prod must set this with no YAML default.
     */
    private String encryptionKey;

    private int totpDigits = 6;

    private int totpPeriodSeconds = 30;

    private int totpWindowSteps = 1;

    private int challengeTtlSeconds = 300;

    private int emailCodeTtlSeconds = 600;

    private int maxAttempts = 5;

    /**
     * After {@link #maxAttempts} failed MFA credential checks (disable / regenerate recovery), block further tries for this long.
     */
    private int credentialLockoutSeconds = 900;

    private int emailResendCooldownSeconds = 30;

    /** Cooldown between MFA login SMS resends (same UX as email MFA). */
    private int smsResendCooldownSeconds = 30;

    private String emailSubject;

    /**
     * Optional override; if null/empty, {@link MfaLoginVerifyCooldownDefaults#STEPS_SECONDS_AFTER_FAILURE} is used.
     */
    private List<Integer> loginVerifyCooldownSecondsAfterFailure = new ArrayList<>();
}
