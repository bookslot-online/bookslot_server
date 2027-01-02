package com.panasiuk.pidkati.security.ratelimit;

import com.panasiuk.pidkati.exception.RateLimitedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class RedisHourlyRateLimiterTest {

    private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    private RedisTemplate<String, String> redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOps;

    @BeforeEach
    void stubOps() {
        org.mockito.Mockito.lenient().when(redisTemplate.opsForValue()).thenReturn(valueOps);
    }

    @Test
    void overMaxThrowsRateLimitedException() {
        stubIncrementingCounters();
        RedisHourlyRateLimiter limiter =
            new RedisHourlyRateLimiter(redisTemplate, CLOCK, 2, "auth-rl:hr:", "email-send");

        limiter.check("198.51.100.7");
        limiter.check("198.51.100.7");
        RateLimitedException denied = assertThrows(
            RateLimitedException.class,
            () -> limiter.check("198.51.100.7")
        );
        assertTrue(denied.getRetryAfterSeconds() >= 1);

        limiter.check("other-ip");

        long windowId = NOW.toEpochMilli() / RedisHourlyRateLimiter.HOUR_MS;
        verify(valueOps, atLeastOnce()).increment("auth-rl:hr:email-send:198.51.100.7:" + windowId);
        verify(redisTemplate, times(1)).expire(
            "auth-rl:hr:email-send:198.51.100.7:" + windowId,
            Duration.ofMillis(RedisHourlyRateLimiter.HOUR_MS)
        );
    }

    @Test
    void redisExceptionThrowsRateLimitedException() {
        when(redisTemplate.opsForValue()).thenThrow(new RuntimeException("redis down"));
        RedisHourlyRateLimiter limiter =
            new RedisHourlyRateLimiter(redisTemplate, CLOCK, 10, "auth-rl:hr:", "email-send");

        RateLimitedException denied = assertThrows(
            RateLimitedException.class,
            () -> limiter.check("198.51.100.7")
        );
        assertEquals(1, denied.getRetryAfterSeconds());
    }

    private void stubIncrementingCounters() {
        ConcurrentHashMap<String, AtomicLong> counters = new ConcurrentHashMap<>();
        when(valueOps.increment(anyString())).thenAnswer(inv -> {
            String key = inv.getArgument(0);
            return counters.computeIfAbsent(key, ignored -> new AtomicLong()).incrementAndGet();
        });
        when(redisTemplate.expire(anyString(), any(Duration.class))).thenReturn(true);
    }
}
