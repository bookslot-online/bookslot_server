package com.panasiuk.pidkati.config.security;

import java.util.List;

/**
 * Default stepped cooldowns for MFA login verification (seconds after each failed attempt).
 * Kept outside {@link MfaProperties} so configuration binding does not clash with a static constant.
 */
public final class MfaLoginVerifyCooldownDefaults {

    private MfaLoginVerifyCooldownDefaults() {
    }

    /**
     * After failure N (1-based), wait this many seconds before the next attempt.
     * If failure count exceeds list size, account is hard-locked until support clears the flag.
     */
    public static final List<Integer> STEPS_SECONDS_AFTER_FAILURE = List.of(
        0, 0, 0, 0,
        30, 30, 30, 30, 30,
        60, 300, 600
    );
}
