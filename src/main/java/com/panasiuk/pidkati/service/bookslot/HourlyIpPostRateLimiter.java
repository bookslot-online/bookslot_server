package com.panasiuk.pidkati.service.bookslot;

import java.time.Clock;

final class HourlyIpPostRateLimiter {

    static final int MAX_PER_HOUR = 10;

    private final KeyedHourlyRateLimiter delegate;

    HourlyIpPostRateLimiter(Clock clock) {
        this.delegate = new KeyedHourlyRateLimiter(clock, MAX_PER_HOUR);
    }

    void check(String clientIp) {
        String key = clientIp == null || clientIp.isBlank() ? "unknown" : clientIp.trim();
        delegate.check(key);
    }
}
