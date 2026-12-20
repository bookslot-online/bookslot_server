package com.panasiuk.pidkati.exception;

import org.springframework.http.HttpStatus;

/**
 * MFA login verification failure for {@code /api/auth/mfa/verify}.
 * Public HTTP payload is one generic code so responses do not enumerate session state.
 */
public final class MfaVerifyFailedException extends RuntimeException {

    public static final String PUBLIC_ERROR_CODE = "MFA_VERIFY_FAILED";
    public static final String PUBLIC_MESSAGE = "Verification failed. Try again or sign in again.";
    public static final HttpStatus PUBLIC_HTTP_STATUS = HttpStatus.UNAUTHORIZED;

    public enum Reason {
        CHALLENGE_ID_REQUIRED,
        CHALLENGE_NOT_FOUND,
        CHALLENGE_EXPIRED,
        USER_NOT_FOUND,
        MFA_NOT_CONFIGURED,
        INVALID_CODE,
        SUPPORT_UNLOCK_REQUIRED
    }

    private final Reason reason;

    public MfaVerifyFailedException(Reason reason) {
        super(PUBLIC_MESSAGE);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }

    public HttpStatus getHttpStatus() {
        return PUBLIC_HTTP_STATUS;
    }

    public String getErrorCode() {
        return PUBLIC_ERROR_CODE;
    }
}
