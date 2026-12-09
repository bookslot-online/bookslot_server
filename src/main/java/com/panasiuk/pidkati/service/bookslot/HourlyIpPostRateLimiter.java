package com.panasiuk.pidkati.service.bookslot;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

final class HourlyIpPostRateLimiter {

    static final int MAX_PER_HOUR = 10;

    private final ConcurrentHashMap<String, List<Instant>> hitsByIp = new ConcurrentHashMap<>();
    private final Clock clock;

    HourlyIpPostRateLimiter(Clock clock) {
        this.clock = clock;
    }

    void check(String clientIp) {
        String key = clientIp == null || clientIp.isBlank() ? "unknown" : clientIp.trim();
        Instant now = Instant.now(clock);
        Instant cutoff = now.minus(Duration.ofHours(1));
        List<Instant> hits = hitsByIp.computeIfAbsent(key, ignored -> new ArrayList<>());
        synchronized (hits) {
            hits.removeIf(at -> at.isBefore(cutoff));
            if (hits.size() >= MAX_PER_HOUR) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "rate_limited");
            }
            hits.add(now);
        }
    }
}
