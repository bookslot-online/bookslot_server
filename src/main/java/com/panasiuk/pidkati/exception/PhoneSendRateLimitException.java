package com.panasiuk.pidkati.exception;

import lombok.Getter;

/**
 * Thrown when a phone number has exhausted its hourly verification-code send quota.
 * Carries the number of seconds until the client may retry.
 */
@Getter
public class PhoneSendRateLimitException extends IllegalStateException {

    private final long retryAfterSeconds;

    public PhoneSendRateLimitException(long retryAfterSeconds) {
        super("Too many send requests");
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }
}
