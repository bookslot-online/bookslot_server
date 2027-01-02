package com.panasiuk.pidkati.service.users;

import org.springframework.security.crypto.password.PasswordEncoder;

public final class DummyIdentityTiming {

    public static final String BCRYPT_TIMING_STUB =
        "$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG";
    public static final String RESET_PAD_SECRET = "timing-pad";

    private DummyIdentityTiming() {}

    public static void padUnknownIdentity(PasswordEncoder encoder, String presentedSecret) {
        if (encoder == null) {
            return;
        }
        encoder.matches(presentedSecret == null ? "" : presentedSecret, BCRYPT_TIMING_STUB);
    }
}
