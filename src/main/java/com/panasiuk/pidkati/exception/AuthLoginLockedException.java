package com.panasiuk.pidkati.exception;

/**
 * Too many failed password or OAuth login attempts from this client — distinct from {@link MfaCredentialLockedException}.
 */
public class AuthLoginLockedException extends RuntimeException {

    private final long retryAfterSeconds;

    public AuthLoginLockedException(long retryAfterSeconds) {
        super("Too many login attempts. Try again later.");
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
