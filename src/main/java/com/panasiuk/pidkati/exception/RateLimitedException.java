package com.panasiuk.pidkati.exception;

import lombok.Getter;

/**
 * Thrown when a public endpoint exceeds its keyed hourly request cap.
 * Carries seconds until the oldest hit leaves the rolling 1-hour window.
 */
@Getter
public class RateLimitedException extends IllegalStateException {

    private final long retryAfterSeconds;

    public RateLimitedException(long retryAfterSeconds) {
        super("Too many requests. Try again later.");
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }
}
