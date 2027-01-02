package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.config.security.CaptchaProperties;
import com.panasiuk.pidkati.exception.CaptchaFailedException;
import com.panasiuk.pidkati.exception.CaptchaRequiredException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CaptchaGateTest {

    @Mock
    private TurnstileVerifier turnstileVerifier;

    private CaptchaProperties properties;
    private CaptchaGate gate;

    @BeforeEach
    void setUp() {
        properties = new CaptchaProperties();
        properties.setFailedAttemptsBeforeChallenge(3);
        gate = new CaptchaGate(properties, turnstileVerifier);
    }

    @Test
    void disabledAlwaysAllowsWithoutToken() {
        properties.setEnabled(false);

        assertDoesNotThrow(() -> gate.assertSatisfied(99, null, null));
        verifyNoInteractions(turnstileVerifier);
    }

    @Test
    void enabledBelowThresholdAllowsWithoutToken() {
        properties.setEnabled(true);

        assertDoesNotThrow(() -> gate.assertSatisfied(2, null, "203.0.113.9"));
        verifyNoInteractions(turnstileVerifier);
    }

    @Test
    void enabledAtThresholdWithoutTokenRequiresCaptcha() {
        properties.setEnabled(true);

        assertThrows(CaptchaRequiredException.class, () -> gate.assertSatisfied(3, "  ", "203.0.113.9"));
        verifyNoInteractions(turnstileVerifier);
    }

    @Test
    void enabledAtThresholdWithBadTokenFails() {
        properties.setEnabled(true);
        when(turnstileVerifier.verify("bad-token", "203.0.113.9", CaptchaGate.LOGIN)).thenReturn(false);

        assertThrows(CaptchaFailedException.class, () -> gate.assertSatisfied(3, "bad-token", "203.0.113.9"));
        verify(turnstileVerifier).verify("bad-token", "203.0.113.9", CaptchaGate.LOGIN);
    }

    @Test
    void enabledAtThresholdWithValidTokenAllows() {
        properties.setEnabled(true);
        when(turnstileVerifier.verify("ok-token", "203.0.113.9", CaptchaGate.LOGIN)).thenReturn(true);

        assertDoesNotThrow(() -> gate.assertSatisfied(3, "ok-token", "203.0.113.9"));
        verify(turnstileVerifier).verify("ok-token", "203.0.113.9", CaptchaGate.LOGIN);
        verify(turnstileVerifier, never()).verify("  ", "203.0.113.9", CaptchaGate.LOGIN);
    }

    @Test
    void whenEnabledMissingTokenFailsClosed() {
        properties.setEnabled(true);

        assertThrows(CaptchaRequiredException.class,
            () -> gate.assertWhenEnabled(null, "203.0.113.9", CaptchaGate.REGISTER));
        verifyNoInteractions(turnstileVerifier);
    }

    @Test
    void whenEnabledPassesExpectedActionToVerifier() {
        properties.setEnabled(true);
        when(turnstileVerifier.verify("ok-token", "203.0.113.9", CaptchaGate.OTP)).thenReturn(true);

        assertDoesNotThrow(() -> gate.assertWhenEnabled("ok-token", "203.0.113.9", CaptchaGate.OTP));
        verify(turnstileVerifier).verify("ok-token", "203.0.113.9", CaptchaGate.OTP);
    }
}
