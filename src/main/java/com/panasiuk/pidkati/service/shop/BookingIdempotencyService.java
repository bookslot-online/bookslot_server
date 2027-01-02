package com.panasiuk.pidkati.service.shop;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * Idempotency-Key store backed by Redis.
 *
 * <p>Maps a client-supplied {@code Idempotency-Key} to the booking id it produced, with a TTL. A repeat request
 * with the same key returns the original booking instead of creating a duplicate. Uses {@code SET NX} semantics
 * so concurrent identical keys cannot create two mappings.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BookingIdempotencyService {

    static final String KEY_PREFIX = "booking:idempotency:";

    private final RedisTemplate<String, String> redisTemplate;

    public Optional<String> findBookingIdByKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(redisTemplate.opsForValue().get(key(idempotencyKey)));
        } catch (Exception e) {
            log.warn("Failed to read idempotency key {}: {}", idempotencyKey, e.getMessage());
            return Optional.empty();
        }
    }

    /** Stores the mapping only if no mapping exists yet (SET NX). Returns true if stored. */
    public boolean storeIfAbsent(String idempotencyKey, String bookingId, Duration ttl) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || bookingId == null || ttl == null) {
            return false;
        }
        try {
            Boolean ok = redisTemplate.opsForValue().setIfAbsent(key(idempotencyKey), bookingId, ttl);
            return Boolean.TRUE.equals(ok);
        } catch (Exception e) {
            log.warn("Failed to store idempotency key {}: {}", idempotencyKey, e.getMessage());
            return false;
        }
    }

    private static String key(String idempotencyKey) {
        return KEY_PREFIX + idempotencyKey;
    }
}
