package com.panasiuk.pidkati.security.ratelimit;

import com.panasiuk.pidkati.exception.RateLimitedException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rolling one-hour window per key. In-memory and per JVM. {@link RateLimiterFactory} uses this
 * when Redis is absent; with Redis, replicas share {@code auth-rl:hr:} counters on the same
 * {@code REDIS_URL} as bookings.
 */
public class KeyedHourlyRateLimiter implements HourlyRateLimiter {

    private final ConcurrentHashMap<String, List<Instant>> hitsByKey = new ConcurrentHashMap<>();
    private final Clock clock;
    private final int maxPerHour;

    public KeyedHourlyRateLimiter(Clock clock, int maxPerHour) {
        this.clock = clock;
        this.maxPerHour = maxPerHour;
    }

    @Override
    public void check(String key) {
        Instant now = Instant.now(clock);
        Instant cutoff = now.minus(Duration.ofHours(1));
        List<Instant> hits = hitsByKey.computeIfAbsent(key, ignored -> new ArrayList<>());
        synchronized (hits) {
            hits.removeIf(at -> at.isBefore(cutoff));
            if (hits.size() >= maxPerHour) {
                Instant oldest = hits.get(0);
                long retryAfterSeconds = ChronoUnit.SECONDS.between(now, oldest.plus(1, ChronoUnit.HOURS));
                throw new RateLimitedException(retryAfterSeconds);
            }
            hits.add(now);
        }
    }
}
