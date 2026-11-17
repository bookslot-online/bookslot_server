package com.panasiuk.pidkati.exception;

import lombok.Getter;

@Getter
public class ResendCooldownException extends IllegalStateException {

    private final long retryAfterSeconds;

    public ResendCooldownException(long retryAfterSeconds) {
        super("Resend cooldown active");
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }
}
