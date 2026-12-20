package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.config.security.CaptchaProperties;
import com.panasiuk.pidkati.exception.CaptchaFailedException;
import com.panasiuk.pidkati.exception.CaptchaRequiredException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class LoginCaptchaGate {

    private final CaptchaProperties properties;
    private final TurnstileVerifier turnstileVerifier;

    public void assertSatisfied(int failedAttempts, String captchaToken, String remoteIp) {
        if (!properties.isEnabled()) {
            return;
        }
        if (failedAttempts < properties.getFailedAttemptsBeforeChallenge()) {
            return;
        }
        if (captchaToken == null || captchaToken.isBlank()) {
            throw new CaptchaRequiredException();
        }
        if (!turnstileVerifier.verify(captchaToken, remoteIp)) {
            throw new CaptchaFailedException();
        }
    }
}
