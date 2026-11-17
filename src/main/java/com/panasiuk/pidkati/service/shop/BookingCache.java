package com.panasiuk.pidkati.service.shop;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * Cache-aside + write-through Redis layer for bookings.
 *
 * <p>Two key families:
 * <ul>
 *   <li>{@code booking:{id}} — full booking JSON, TTL aligned with the booking's {@code expiresAt}.</li>
 *   <li>{@code booking:active:{login}} — the active PENDING booking id for a user (fast "is there a pending booking?" check).</li>
 * </ul>
 * Reads fall back to MongoDB and backfill Redis; writes go MongoDB-first then write-through here.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BookingCache {

    static final String BOOKING_KEY_PREFIX = "booking:";
    static final String ACTIVE_KEY_PREFIX = "booking:active:";

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    public Optional<ShopOrder> findBookingById(String bookingId) {
        if (bookingId == null) {
            return Optional.empty();
        }
        try {
            String json = redisTemplate.opsForValue().get(bookingKey(bookingId));
            if (json == null) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(json, ShopOrder.class));
        } catch (Exception e) {
            log.warn("Failed to read booking {} from Redis: {}", bookingId, e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<String> findActiveBookingId(String login) {
        if (login == null) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(redisTemplate.opsForValue().get(activeKey(login)));
        } catch (Exception e) {
            log.warn("Failed to read active booking for {}: {}", login, e.getMessage());
            return Optional.empty();
        }
    }

    public void cacheBooking(ShopOrder booking, Duration ttl) {
        if (booking == null || booking.getId() == null || ttl == null || ttl.isNegative() || ttl.isZero()) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(bookingKey(booking.getId()), objectMapper.writeValueAsString(booking), ttl);
        } catch (Exception e) {
            log.warn("Failed to cache booking {}: {}", booking.getId(), e.getMessage());
        }
    }

    public void cacheActiveBooking(String login, String bookingId, Duration ttl) {
        if (login == null || bookingId == null || ttl == null || ttl.isNegative() || ttl.isZero()) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(activeKey(login), bookingId, ttl);
        } catch (Exception e) {
            log.warn("Failed to cache active booking for {}: {}", login, e.getMessage());
        }
    }

    public void evictBooking(String bookingId) {
        if (bookingId == null) {
            return;
        }
        try {
            redisTemplate.delete(bookingKey(bookingId));
        } catch (Exception e) {
            log.warn("Failed to evict booking {}: {}", bookingId, e.getMessage());
        }
    }

    public void evictActive(String login) {
        if (login == null) {
            return;
        }
        try {
            redisTemplate.delete(activeKey(login));
        } catch (Exception e) {
            log.warn("Failed to evict active booking for {}: {}", login, e.getMessage());
        }
    }

    private static String bookingKey(String bookingId) {
        return BOOKING_KEY_PREFIX + bookingId;
    }

    private static String activeKey(String login) {
        return ACTIVE_KEY_PREFIX + login;
    }
}
