package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.model.users.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class AvailabilityCheckCacheTest {

    private MutableClock clock;
    private AvailabilityCheckCache cache;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2025-01-01T00:00:00Z"));
        cache = new AvailabilityCheckCache(clock);
    }

    @Test
    void cachesPhoneAvailabilityByNormalizedValueAndExcludeLogin() {
        assertTrue(cache.getPhone("+420731484878", null).isEmpty());

        cache.putPhone("+420731484878", null, false);
        assertFalse(cache.getPhone("+420731484878", null).orElseThrow());

        cache.putPhone("+420731484878", "current-user", true);
        assertTrue(cache.getPhone("+420731484878", "current-user").orElseThrow());
        assertFalse(cache.getPhone("+420731484878", null).orElseThrow());
    }

    @Test
    void evictsLeastRecentlyUsedPhoneEntriesWhenCapacityExceeded() {
        for (int i = 0; i < 512; i++) {
            cache.putPhone("+420000000" + String.format("%03d", i), null, true);
        }
        cache.getPhone("+420000000000", null);

        cache.putPhone("+420999999999", null, false);

        assertTrue(cache.getPhone("+420000000000", null).isPresent());
        assertTrue(cache.getPhone("+420000000001", null).isEmpty());
        assertFalse(cache.getPhone("+420999999999", null).orElseThrow());
    }

    @Test
    void expiredEntryIsTreatedAsCacheMiss() {
        cache.putEmail("user@example.com", false);
        assertFalse(cache.getEmail("user@example.com").orElseThrow());

        clock.advance(AvailabilityCheckCache.TTL.plusSeconds(1));

        assertTrue(cache.getEmail("user@example.com").isEmpty());
    }

    @Test
    void evictEmailRemovesCachedEntryImmediately() {
        cache.putEmail("user@example.com", false);
        cache.evictEmail("user@example.com");
        assertTrue(cache.getEmail("user@example.com").isEmpty());
    }

    @Test
    void evictUserReleasesAllIdentifiers() {
        User user = new User()
            .setLogin("alice")
            .setEmail("Alice@Example.com")
            .setPhone("+420731484878");
        cache.markUserTaken(user);

        cache.evictUser(user);

        assertTrue(cache.getLogin("alice").isEmpty());
        assertTrue(cache.getEmail("alice@example.com").isEmpty());
        assertTrue(cache.getPhone("+420731484878", null).isEmpty());
    }

    @Test
    void syncUserIdentifiersReleasesOldEmailAndMarksNewOne() {
        User before = new User()
            .setLogin("alice")
            .setEmail("old@example.com")
            .setPhone("+420731484878");
        User after = new User()
            .setLogin("alice")
            .setEmail("new@example.com")
            .setPhone("+420731484878");

        cache.markUserTaken(before);
        cache.syncUserIdentifiers(before, after);

        assertTrue(cache.getEmail("old@example.com").isEmpty());
        assertFalse(cache.getEmail("new@example.com").orElseThrow());
    }

    private static final class MutableClock extends Clock {
        private Instant instant;
        private final ZoneOffset zone = ZoneOffset.UTC;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public Instant instant() {
            return instant;
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            throw new UnsupportedOperationException();
        }
    }
}
