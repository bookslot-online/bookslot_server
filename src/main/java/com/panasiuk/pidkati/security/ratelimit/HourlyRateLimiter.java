package com.panasiuk.pidkati.security.ratelimit;

public interface HourlyRateLimiter {

    void check(String key);
}
