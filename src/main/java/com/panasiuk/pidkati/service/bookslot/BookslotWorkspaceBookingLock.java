package com.panasiuk.pidkati.service.bookslot;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.function.Supplier;

@Component
public class BookslotWorkspaceBookingLock {

    static final String KEY_PREFIX = "bookslot:ws-book:";
    static final Duration TTL = Duration.ofSeconds(3);
    static final int DEFAULT_RETRIES = 8;
    static final long DEFAULT_RETRY_MS = 25;
    private static final int STRIPES = 256;

    private final RedisTemplate<String, String> redisTemplate;
    private final int retries;
    private final long retryMs;
    private final Object[] stripes = new Object[STRIPES];

    @Autowired
    public BookslotWorkspaceBookingLock(
            @Autowired(required = false) RedisTemplate<String, String> redisTemplate) {
        this(redisTemplate, DEFAULT_RETRIES, DEFAULT_RETRY_MS);
    }

    BookslotWorkspaceBookingLock(RedisTemplate<String, String> redisTemplate, int retries, long retryMs) {
        this.redisTemplate = redisTemplate;
        this.retries = retries;
        this.retryMs = retryMs;
        for (int i = 0; i < STRIPES; i++) {
            stripes[i] = new Object();
        }
    }

    public <T> T withLock(String workspaceId, Supplier<T> body) {
        if (redisTemplate == null) {
            return withProcessLock(workspaceId, body);
        }

        String key = KEY_PREFIX + workspaceId;
        Boolean acquired;
        try {
            acquired = tryRedis(key);
        } catch (RuntimeException redisDown) {
            return withProcessLock(workspaceId, body);
        }

        if (!Boolean.TRUE.equals(acquired)) {
            throw conflict();
        }

        try {
            return body.get();
        } finally {
            try {
                redisTemplate.delete(key);
            } catch (Exception ignored) {
                // TTL expires the key
            }
        }
    }

    private boolean tryRedis(String key) {
        for (int i = 0; i < retries; i++) {
            Boolean ok = redisTemplate.opsForValue().setIfAbsent(key, "1", TTL);
            if (Boolean.TRUE.equals(ok)) {
                return true;
            }
            if (i < retries - 1) {
                try {
                    Thread.sleep(retryMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
        return false;
    }

    private <T> T withProcessLock(String workspaceId, Supplier<T> body) {
        synchronized (stripeFor(workspaceId)) {
            return body.get();
        }
    }

    private Object stripeFor(String workspaceId) {
        if (workspaceId == null || workspaceId.isBlank()) {
            return stripes[0];
        }
        return stripes[Math.floorMod(workspaceId.hashCode(), STRIPES)];
    }

    private static ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "slot_conflict");
    }
}
