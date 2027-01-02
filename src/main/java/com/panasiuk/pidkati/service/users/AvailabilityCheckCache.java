package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.model.users.User;
import org.apache.commons.collections4.map.LRUMap;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * In-memory LRU cache for {@code /api/auth/check-availability} lookups.
 * Reduces repeated DB hits when users tweak the same field (e.g. delete/re-type the last phone digit).
 *
 * <p>Entries expire after {@link #TTL} as a safety net. Call {@link #evictUser(User)} /
 * {@link #markUserTaken(User)} when user identifiers change so deletes and profile updates stay correct
 * without waiting for TTL.
 */
@Service
public class AvailabilityCheckCache {

    static final Duration TTL = Duration.ofSeconds(60);
    private static final int MAX_ENTRIES = 512;

    private final Clock clock;
    private final Map<String, CacheEntry> loginCache = new LRUMap<>(MAX_ENTRIES);
    private final Map<String, CacheEntry> emailCache = new LRUMap<>(MAX_ENTRIES);
    private final Map<String, CacheEntry> phoneCache = new LRUMap<>(MAX_ENTRIES);

    public AvailabilityCheckCache() {
        this(Clock.systemUTC());
    }

    AvailabilityCheckCache(Clock clock) {
        this.clock = clock;
    }

    public Optional<Boolean> getLogin(String login) {
        return get(loginCache, login);
    }

    public void putLogin(String login, boolean available) {
        put(loginCache, login, available);
    }

    public void evictLogin(String login) {
        evict(loginCache, login);
    }

    public Optional<Boolean> getEmail(String email) {
        return get(emailCache, email);
    }

    public void putEmail(String email, boolean available) {
        put(emailCache, email, available);
    }

    public void evictEmail(String email) {
        evict(emailCache, normalizeEmail(email));
    }

    public Optional<Boolean> getPhone(String normalizedPhone, String excludeLogin) {
        return get(phoneCache, phoneKey(normalizedPhone, excludeLogin));
    }

    public void putPhone(String normalizedPhone, String excludeLogin, boolean available) {
        put(phoneCache, phoneKey(normalizedPhone, excludeLogin), available);
    }

    public void evictPhone(String normalizedPhone) {
        if (StringUtils.isBlank(normalizedPhone)) {
            return;
        }
        String prefix = normalizedPhone.trim() + "|";
        synchronized (phoneCache) {
            phoneCache.keySet().removeIf(key -> key.startsWith(prefix) || key.equals(normalizedPhone.trim() + "|"));
        }
    }

    /** Drops cached availability for all identifiers on a deleted or updated user. */
    public void evictUser(User user) {
        if (user == null) {
            return;
        }
        if (StringUtils.isNotBlank(user.getLogin())) {
            evictLogin(user.getLogin().trim());
        }
        if (StringUtils.isNotBlank(user.getEmail())) {
            evictEmail(user.getEmail());
        }
        if (StringUtils.isNotBlank(user.getPhone())) {
            evictPhone(user.getPhone().trim());
        }
    }

    /** Marks identifiers as taken after a user is persisted. */
    public void markUserTaken(User user) {
        if (user == null) {
            return;
        }
        if (StringUtils.isNotBlank(user.getLogin())) {
            putLogin(user.getLogin().trim(), false);
        }
        if (StringUtils.isNotBlank(user.getEmail())) {
            putEmail(normalizeEmail(user.getEmail()), false);
        }
        if (StringUtils.isNotBlank(user.getPhone())) {
            putPhone(user.getPhone().trim(), null, false);
        }
    }

    /** After a profile update: release old identifiers, mark the new ones. */
    public void syncUserIdentifiers(User before, User after) {
        evictUser(before);
        markUserTaken(after);
    }

    public void clear() {
        synchronized (loginCache) {
            loginCache.clear();
        }
        synchronized (emailCache) {
            emailCache.clear();
        }
        synchronized (phoneCache) {
            phoneCache.clear();
        }
    }

    private Optional<Boolean> get(Map<String, CacheEntry> cache, String key) {
        synchronized (cache) {
            CacheEntry entry = cache.get(key);
            if (entry == null) {
                return Optional.empty();
            }
            if (entry.isExpired(clock.instant())) {
                cache.remove(key);
                return Optional.empty();
            }
            return Optional.of(entry.available());
        }
    }

    private void put(Map<String, CacheEntry> cache, String key, boolean available) {
        synchronized (cache) {
            cache.put(key, CacheEntry.of(available, clock.instant().plus(TTL)));
        }
    }

    private void evict(Map<String, CacheEntry> cache, String key) {
        if (StringUtils.isBlank(key)) {
            return;
        }
        synchronized (cache) {
            cache.remove(key);
        }
    }

    private static String phoneKey(String normalizedPhone, String excludeLogin) {
        String exclude = StringUtils.defaultString(excludeLogin);
        return normalizedPhone + "|" + exclude;
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private record CacheEntry(boolean available, Instant expiresAt) {
        static CacheEntry of(boolean available, Instant expiresAt) {
            return new CacheEntry(available, expiresAt);
        }

        boolean isExpired(Instant now) {
            return !now.isBefore(expiresAt);
        }
    }
}
