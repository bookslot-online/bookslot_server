package com.panasiuk.pidkati.exception;

import lombok.Getter;

/**
 * Thrown when an email address has exhausted its hourly verification-code send quota.
 * Carries the number of seconds until the oldest send in the rolling window expires
 * (i.e. when the client may retry).
 */
@Getter
public class EmailSendRateLimitException extends IllegalStateException {

    private final long retryAfterSeconds;

    public EmailSendRateLimitException(long retryAfterSeconds) {
        super("Too many send requests");
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }
}
