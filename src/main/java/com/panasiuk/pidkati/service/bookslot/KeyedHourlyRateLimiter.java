package com.panasiuk.pidkati.service.bookslot;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

class KeyedHourlyRateLimiter {

    private final ConcurrentHashMap<String, List<Instant>> hitsByKey = new ConcurrentHashMap<>();
    private final Clock clock;
    private final int maxPerHour;

    KeyedHourlyRateLimiter(Clock clock, int maxPerHour) {
        this.clock = clock;
        this.maxPerHour = maxPerHour;
    }

    void check(String key) {
        Instant now = Instant.now(clock);
        Instant cutoff = now.minus(Duration.ofHours(1));
        List<Instant> hits = hitsByKey.computeIfAbsent(key, ignored -> new ArrayList<>());
        synchronized (hits) {
            hits.removeIf(at -> at.isBefore(cutoff));
            if (hits.size() >= maxPerHour) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "rate_limited");
            }
            hits.add(now);
        }
    }
}
