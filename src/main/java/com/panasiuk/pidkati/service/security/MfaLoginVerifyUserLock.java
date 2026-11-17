package com.panasiuk.pidkati.service.security;

import org.springframework.stereotype.Component;

/**
 * Per-login stripes for serializing MFA login verify for the same account across devices
 * (same user always maps to the same stripe).
 */
@Component
public final class MfaLoginVerifyUserLock {

    private static final int STRIPES = 256;
    private final Object[] stripes = new Object[STRIPES];

    public MfaLoginVerifyUserLock() {
        for (int i = 0; i < STRIPES; i++) {
            stripes[i] = new Object();
        }
    }

    public Object stripeFor(String login) {
        if (login == null || login.isBlank()) {
            return stripes[0];
        }
        return stripes[Math.floorMod(login.hashCode(), STRIPES)];
    }
}
