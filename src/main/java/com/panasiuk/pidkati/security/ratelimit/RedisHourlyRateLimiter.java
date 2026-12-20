package com.panasiuk.pidkati.security.ratelimit;

import com.panasiuk.pidkati.exception.RateLimitedException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Slf4j
public final class RedisHourlyRateLimiter implements HourlyRateLimiter {

    public static final long HOUR_MS = 3_600_000L;

    private final RedisTemplate<String, String> redisTemplate;
    private final Clock clock;
    private final int maxPerHour;
    private final String keyPrefix;
    private final String bucket;

    public RedisHourlyRateLimiter(
            RedisTemplate<String, String> redisTemplate,
            Clock clock,
            int maxPerHour,
            String keyPrefix,
            String bucket) {
        this.redisTemplate = redisTemplate;
        this.clock = clock;
        this.maxPerHour = maxPerHour;
        this.keyPrefix = keyPrefix;
        this.bucket = bucket;
    }

    @Override
    public void check(String key) {
        try {
            long epochMs = Instant.now(clock).toEpochMilli();
            long windowId = epochMs / HOUR_MS;
            String redisKey = keyPrefix + bucket + ":" + key + ":" + windowId;
            Long count = redisTemplate.opsForValue().increment(redisKey);
            if (count == null) {
                log.warn("Redis hourly rate limit increment returned null: bucket={} key={}", bucket, key);
                throw new RateLimitedException(1);
            }
            if (count == 1L) {
                redisTemplate.expire(redisKey, Duration.ofMillis(HOUR_MS));
            }
            if (count <= maxPerHour) {
                return;
            }
            long windowEndMs = (windowId + 1) * HOUR_MS;
            long retryAfterSeconds = Math.max(1, (windowEndMs - epochMs + 999) / 1000);
            throw new RateLimitedException(retryAfterSeconds);
        } catch (RateLimitedException e) {
            throw e;
        } catch (RuntimeException e) {
            log.warn("Redis hourly rate limit failed closed: bucket={} key={}: {}", bucket, key, e.toString());
            throw new RateLimitedException(1);
        }
    }
}
