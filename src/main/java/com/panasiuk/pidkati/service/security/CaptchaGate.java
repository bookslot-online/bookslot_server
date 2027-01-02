package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.config.security.CaptchaProperties;
import com.panasiuk.pidkati.exception.CaptchaFailedException;
import com.panasiuk.pidkati.exception.CaptchaRequiredException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class CaptchaGate {

    public static final String LOGIN = "login";
    public static final String REGISTER = "register";
    public static final String OTP = "otp";
    public static final String RESET = "reset";

    private final CaptchaProperties properties;
    private final TurnstileVerifier turnstileVerifier;

    public void assertSatisfied(int failedAttempts, String captchaToken, String remoteIp) {
        if (!properties.isEnabled()) {
            return;
        }
        if (failedAttempts < properties.getFailedAttemptsBeforeChallenge()) {
            return;
        }
        assertWhenEnabled(captchaToken, remoteIp, LOGIN);
    }

    public void assertWhenEnabled(String captchaToken, String remoteIp, String expectedAction) {
        if (!properties.isEnabled()) {
            return;
        }
        if (captchaToken == null || captchaToken.isBlank()) {
            log.warn("Captcha required action={} ip={}", expectedAction, remoteIp);
            throw new CaptchaRequiredException();
        }
        if (!turnstileVerifier.verify(captchaToken, remoteIp, expectedAction)) {
            log.warn("Captcha failed action={} ip={}", expectedAction, remoteIp);
            throw new CaptchaFailedException();
        }
    }
}
