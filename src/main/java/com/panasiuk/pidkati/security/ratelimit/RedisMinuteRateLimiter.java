package com.panasiuk.pidkati.security.ratelimit;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Slf4j
public final class RedisMinuteRateLimiter implements MinuteRateLimiter {

    public static final long WINDOW_MS = 60_000L;

    private final RedisTemplate<String, String> redisTemplate;
    private final Clock clock;
    private final int maxPerMinute;
    private final String keyPrefix;
    private final String bucket;

    public RedisMinuteRateLimiter(
            RedisTemplate<String, String> redisTemplate,
            Clock clock,
            int maxPerMinute,
            String keyPrefix,
            String bucket) {
        this.redisTemplate = redisTemplate;
        this.clock = clock;
        this.maxPerMinute = Math.max(1, maxPerMinute);
        this.keyPrefix = keyPrefix;
        this.bucket = bucket;
    }

    @Override
    public Decision tryAcquire(String key) {
        try {
            long epochMs = Instant.now(clock).toEpochMilli();
            long windowId = epochMs / WINDOW_MS;
            String redisKey = keyPrefix + bucket + ":" + key + ":" + windowId;
            Long count = redisTemplate.opsForValue().increment(redisKey);
            if (count == null) {
                log.warn("Redis minute rate limit increment returned null: bucket={} key={}", bucket, key);
                return new Decision(false, 1);
            }
            if (count == 1L) {
                redisTemplate.expire(redisKey, Duration.ofMillis(WINDOW_MS));
            }
            if (count <= maxPerMinute) {
                return new Decision(true, 0);
            }
            long windowEndMs = (windowId + 1) * WINDOW_MS;
            long retryAfterSeconds = Math.max(1, (windowEndMs - epochMs + 999) / 1000);
            return new Decision(false, retryAfterSeconds);
        } catch (RuntimeException e) {
            log.warn("Redis minute rate limit failed closed: bucket={} key={}: {}", bucket, key, e.toString());
            return new Decision(false, 1);
        }
    }
}
