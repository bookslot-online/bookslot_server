package com.panasiuk.pidkati.security.ratelimit;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeyedMinuteRateLimiterTest {

    @Test
    void allowsUpToMaxThenDeniesWithRetryAfter() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-10T07:23:00Z"));
        KeyedMinuteRateLimiter limiter = new KeyedMinuteRateLimiter(clock, 3);

        assertTrue(limiter.tryAcquire("ip-1").allowed());
        assertTrue(limiter.tryAcquire("ip-1").allowed());
        assertTrue(limiter.tryAcquire("ip-1").allowed());

        KeyedMinuteRateLimiter.Decision denied = limiter.tryAcquire("ip-1");
        assertFalse(denied.allowed());
        assertEquals(60, denied.retryAfterSeconds());

        assertTrue(limiter.tryAcquire("ip-2").allowed());
    }

    @Test
    void resetsAfterTheWindowElapses() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-10T07:23:00Z"));
        KeyedMinuteRateLimiter limiter = new KeyedMinuteRateLimiter(clock, 1);
        assertTrue(limiter.tryAcquire("ip-1").allowed());
        assertFalse(limiter.tryAcquire("ip-1").allowed());

        clock.setInstant(Instant.parse("2026-12-10T07:24:01Z"));
        assertTrue(limiter.tryAcquire("ip-1").allowed());
    }

    private static final class MutableClock extends Clock {
        private Instant instant;

        MutableClock(Instant instant) {
            this.instant = instant;
        }

        void setInstant(Instant instant) {
            this.instant = instant;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
