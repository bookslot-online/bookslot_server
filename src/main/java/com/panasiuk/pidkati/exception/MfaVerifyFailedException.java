package com.panasiuk.pidkati.exception;

import org.springframework.http.HttpStatus;

/**
 * Structured MFA login verification failure for {@code /api/auth/mfa/verify}.
 * Carries HTTP status, stable machine-readable code, and a human-readable message.
 */
public final class MfaVerifyFailedException extends RuntimeException {

    public enum Reason {
        CHALLENGE_ID_REQUIRED(
            HttpStatus.BAD_REQUEST,
            "MFA_CHALLENGE_ID_REQUIRED",
            "A verification session id is required. Sign in again."
        ),
        CHALLENGE_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "MFA_CHALLENGE_NOT_FOUND",
            "This verification session is missing or was already used. Sign in again."
        ),
        CHALLENGE_EXPIRED(
            HttpStatus.GONE,
            "MFA_CHALLENGE_EXPIRED",
            "This verification session has expired. Sign in again to get a new code."
        ),
        USER_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "MFA_USER_NOT_FOUND",
            "The account for this session could not be found. Sign in again."
        ),
        MFA_NOT_CONFIGURED(
            HttpStatus.CONFLICT,
            "MFA_NOT_CONFIGURED",
            "Two-factor authentication is not configured for this account. Contact support."
        ),
        INVALID_CODE(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "MFA_CODE_INVALID",
            "The verification code is incorrect. Try again."
        ),
        SUPPORT_UNLOCK_REQUIRED(
            HttpStatus.FORBIDDEN,
            "MFA_SUPPORT_UNLOCK_REQUIRED",
            "Too many failed attempts. Contact support from your registered email to unlock this account."
        );

        private final HttpStatus httpStatus;
        private final String errorCode;
        private final String defaultMessage;

        Reason(HttpStatus httpStatus, String errorCode, String defaultMessage) {
            this.httpStatus = httpStatus;
            this.errorCode = errorCode;
            this.defaultMessage = defaultMessage;
        }

        public HttpStatus getHttpStatus() {
            return httpStatus;
        }

        public String getErrorCode() {
            return errorCode;
        }

        public String getDefaultMessage() {
            return defaultMessage;
        }
    }

    private final Reason reason;

    public MfaVerifyFailedException(Reason reason) {
        super(reason.getDefaultMessage());
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }

    public HttpStatus getHttpStatus() {
        return reason.getHttpStatus();
    }

    public String getErrorCode() {
        return reason.getErrorCode();
    }
}
