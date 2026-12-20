package com.panasiuk.pidkati.security.ratelimit;

public interface MinuteRateLimiter {

    record Decision(boolean allowed, long retryAfterSeconds) {
    }

    Decision tryAcquire(String key);
}
