package com.panasiuk.pidkati.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MfaVerifyFailedExceptionTest {

    @Test
    void verifyFailuresShareOnePublicError() {
        MfaVerifyFailedException missing = new MfaVerifyFailedException(
            MfaVerifyFailedException.Reason.CHALLENGE_NOT_FOUND);
        MfaVerifyFailedException invalid = new MfaVerifyFailedException(
            MfaVerifyFailedException.Reason.INVALID_CODE);
        MfaVerifyFailedException expired = new MfaVerifyFailedException(
            MfaVerifyFailedException.Reason.CHALLENGE_EXPIRED);

        assertEquals(missing.getErrorCode(), invalid.getErrorCode());
        assertEquals(missing.getMessage(), invalid.getMessage());
        assertEquals(missing.getHttpStatus(), invalid.getHttpStatus());
        assertEquals(missing.getErrorCode(), expired.getErrorCode());
        assertEquals("MFA_VERIFY_FAILED", missing.getErrorCode());
    }
}
