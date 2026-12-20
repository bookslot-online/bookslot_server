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
class LoginCaptchaGateTest {

    @Mock
    private TurnstileVerifier turnstileVerifier;

    private CaptchaProperties properties;
    private LoginCaptchaGate gate;

    @BeforeEach
    void setUp() {
        properties = new CaptchaProperties();
        properties.setFailedAttemptsBeforeChallenge(3);
        gate = new LoginCaptchaGate(properties, turnstileVerifier);
    }

    @Test
    void disabledAlwaysAllowsWithoutToken() {
        properties.setEnabled(false);

        assertDoesNotThrow(() -> gate.assertSatisfied(99, null));
        verifyNoInteractions(turnstileVerifier);
    }

    @Test
    void enabledBelowThresholdAllowsWithoutToken() {
        properties.setEnabled(true);

        assertDoesNotThrow(() -> gate.assertSatisfied(2, null));
        verifyNoInteractions(turnstileVerifier);
    }

    @Test
    void enabledAtThresholdWithoutTokenRequiresCaptcha() {
        properties.setEnabled(true);

        assertThrows(CaptchaRequiredException.class, () -> gate.assertSatisfied(3, "  "));
        verifyNoInteractions(turnstileVerifier);
    }

    @Test
    void enabledAtThresholdWithBadTokenFails() {
        properties.setEnabled(true);
        when(turnstileVerifier.verify("bad-token")).thenReturn(false);

        assertThrows(CaptchaFailedException.class, () -> gate.assertSatisfied(3, "bad-token"));
        verify(turnstileVerifier).verify("bad-token");
    }

    @Test
    void enabledAtThresholdWithValidTokenAllows() {
        properties.setEnabled(true);
        when(turnstileVerifier.verify("ok-token")).thenReturn(true);

        assertDoesNotThrow(() -> gate.assertSatisfied(3, "ok-token"));
        verify(turnstileVerifier).verify("ok-token");
        verify(turnstileVerifier, never()).verify("  ");
    }
}
