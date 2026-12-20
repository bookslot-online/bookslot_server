package com.panasiuk.pidkati.security.ratelimit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Arrays;

/**
 * One Railway API replica is enough for in-memory; implement Redis anyway so a second replica
 * shares counters. Same {@code REDIS_URL} as bookings.
 *
 * <p>When {@link RedisTemplate} is absent (local/unit tests), returns in-memory
 * {@link KeyedMinuteRateLimiter} / {@link KeyedHourlyRateLimiter}. Redis errors fail closed
 * inside the Redis wrappers.
 */
@Component
public class RateLimiterFactory {

    public static final String MINUTE_KEY_PREFIX = "auth-rl:min:";
    public static final String HOUR_KEY_PREFIX = "auth-rl:hr:";

    private final RedisTemplate<String, String> redisTemplate;
    private final Clock clock;

    public RateLimiterFactory(Clock clock) {
        this(null, clock, null);
    }

    @Autowired
    public RateLimiterFactory(
            @Autowired(required = false) RedisTemplate<String, String> redisTemplate,
            Clock clock,
            Environment environment) {
        if (isProd(environment) && redisTemplate == null) {
            throw new IllegalStateException("Redis is required for rate limiting in prod");
        }
        this.redisTemplate = redisTemplate;
        this.clock = clock;
    }

    private static boolean isProd(Environment environment) {
        if (environment == null) {
            return false;
        }
        if (environment.acceptsProfiles(Profiles.of("prod"))) {
            return true;
        }
        String active = environment.getProperty("spring.profiles.active", "");
        return Arrays.stream(active.split(","))
            .map(String::trim)
            .anyMatch("prod"::equals);
    }

    public MinuteRateLimiter minuteLimiter(String bucket, int maxPerMinute) {
        if (redisTemplate != null) {
            return new RedisMinuteRateLimiter(redisTemplate, clock, maxPerMinute, MINUTE_KEY_PREFIX, bucket);
        }
        return new KeyedMinuteRateLimiter(clock, maxPerMinute);
    }

    public HourlyRateLimiter hourlyLimiter(String bucket, int maxPerHour) {
        if (redisTemplate != null) {
            return new RedisHourlyRateLimiter(redisTemplate, clock, maxPerHour, HOUR_KEY_PREFIX, bucket);
        }
        return new KeyedHourlyRateLimiter(clock, maxPerHour);
    }
}
