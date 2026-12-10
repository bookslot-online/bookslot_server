package com.panasiuk.pidkati.security.ratelimit;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fixed one-minute window per key. In-memory and per JVM: counters are not shared across
 * instances. Redis (or another shared store) is required for multi-instance deployments.
 */

public final class KeyedMinuteRateLimiter {

    public record Decision(boolean allowed, long retryAfterSeconds) {
    }

    private record Window(long windowStartMs, int count) {
    }

    private static final long WINDOW_MS = 60_000L;
    private static final int MAX_KEYS = 50_000;

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;
    private final int maxPerMinute;

    public KeyedMinuteRateLimiter(Clock clock, int maxPerMinute) {
        this.clock = clock;
        this.maxPerMinute = Math.max(1, maxPerMinute);
    }

    public Decision tryAcquire(String key) {
        Instant now = Instant.now(clock);
        long nowMs = now.toEpochMilli();
        evictIfHuge(nowMs);
        Window next = windows.compute(key, (ignored, existing) -> {
            if (existing == null || nowMs - existing.windowStartMs() >= WINDOW_MS) {
                return new Window(nowMs, 1);
            }
            return new Window(existing.windowStartMs(), existing.count() + 1);
        });
        if (next.count() <= maxPerMinute) {
            return new Decision(true, 0);
        }
        long elapsed = nowMs - next.windowStartMs();
        long retryAfterSeconds = Math.max(1, (WINDOW_MS - elapsed + 999) / 1000);
        return new Decision(false, retryAfterSeconds);
    }

    private void evictIfHuge(long nowMs) {
        if (windows.size() < MAX_KEYS) {
            return;
        }
        windows.entrySet().removeIf(entry -> nowMs - entry.getValue().windowStartMs() >= WINDOW_MS);
        if (windows.size() >= MAX_KEYS) {
            windows.clear();
        }
    }
}
