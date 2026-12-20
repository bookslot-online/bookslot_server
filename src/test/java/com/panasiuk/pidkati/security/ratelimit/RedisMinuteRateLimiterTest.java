package com.panasiuk.pidkati.security.ratelimit;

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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class RedisMinuteRateLimiterTest {

    private static final Instant NOW = Instant.parse("2026-12-10T07:23:00Z");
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
    void allowsUpToMaxThenDenies() {
        stubIncrementingCounters();
        RedisMinuteRateLimiter limiter =
            new RedisMinuteRateLimiter(redisTemplate, CLOCK, 3, "auth-rl:min:", "login");

        assertTrue(limiter.tryAcquire("ip-1").allowed());
        assertTrue(limiter.tryAcquire("ip-1").allowed());
        assertTrue(limiter.tryAcquire("ip-1").allowed());

        MinuteRateLimiter.Decision denied = limiter.tryAcquire("ip-1");
        assertFalse(denied.allowed());
        assertTrue(denied.retryAfterSeconds() >= 1);

        assertTrue(limiter.tryAcquire("ip-2").allowed());

        long windowId = NOW.toEpochMilli() / RedisMinuteRateLimiter.WINDOW_MS;
        verify(valueOps, atLeastOnce()).increment("auth-rl:min:login:ip-1:" + windowId);
        verify(redisTemplate, times(1)).expire(
            "auth-rl:min:login:ip-1:" + windowId,
            Duration.ofMillis(RedisMinuteRateLimiter.WINDOW_MS)
        );
    }

    @Test
    void redisExceptionIsNotAllowed() {
        when(redisTemplate.opsForValue()).thenThrow(new RuntimeException("redis down"));
        RedisMinuteRateLimiter limiter =
            new RedisMinuteRateLimiter(redisTemplate, CLOCK, 10, "auth-rl:min:", "login");

        MinuteRateLimiter.Decision denied = limiter.tryAcquire("ip-1");
        assertFalse(denied.allowed());
        assertEquals(1, denied.retryAfterSeconds());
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
