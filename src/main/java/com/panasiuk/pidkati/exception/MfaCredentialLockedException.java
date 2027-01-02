package com.panasiuk.pidkati.exception;

/**
 * Too many failed MFA credential attempts — used for account MFA settings, recovery regeneration,
 * and login MFA challenge verification. Client should retry after {@link #getRetryAfterSeconds()}.
 */
public class MfaCredentialLockedException extends RuntimeException {

    private final long retryAfterSeconds;

    public MfaCredentialLockedException(long retryAfterSeconds) {
        super("Too many attempts. Try again later.");
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
