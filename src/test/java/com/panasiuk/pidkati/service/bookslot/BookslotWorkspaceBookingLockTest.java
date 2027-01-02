package com.panasiuk.pidkati.service.bookslot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotWorkspaceBookingLockTest {

    @Mock RedisTemplate<String, String> redis;
    @Mock ValueOperations<String, String> values;

    @Test
    void processFallback_runsBodyWhenRedisIsNull() {
        var lock = new BookslotWorkspaceBookingLock(null);
        assertEquals("ok", lock.withLock("ws1", () -> "ok"));
    }

    @Test
    void redis_setIfAbsentRunsBodyAndDeletesKey() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(eq("bookslot:ws-book:ws1"), eq("1"), eq(Duration.ofSeconds(3))))
                .thenReturn(true);
        var lock = new BookslotWorkspaceBookingLock(redis);
        assertEquals(7, lock.withLock("ws1", () -> 7));
        verify(redis).delete("bookslot:ws-book:ws1");
    }

    @Test
    void redis_conflictAfterRetries() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(any(), any(), any())).thenReturn(false);
        var lock = new BookslotWorkspaceBookingLock(redis, 2, 1);
        var ex = assertThrows(ResponseStatusException.class, () -> lock.withLock("ws1", () -> "no"));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("slot_conflict", ex.getReason());
        verify(redis, never()).delete(any(String.class));
    }

    @Test
    void redisException_fallsBackToProcessLock() {
        when(redis.opsForValue()).thenThrow(new RuntimeException("down"));
        var lock = new BookslotWorkspaceBookingLock(redis);
        AtomicInteger n = new AtomicInteger();
        assertEquals(1, lock.withLock("ws1", n::incrementAndGet));
    }

    @Test
    void bodyRuntimeException_isNotSwallowedAndBodyRunsOnce() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(any(), any(), any())).thenReturn(true);
        var lock = new BookslotWorkspaceBookingLock(redis);
        AtomicInteger n = new AtomicInteger();
        RuntimeException ex = assertThrows(RuntimeException.class, () -> lock.withLock("ws1", () -> {
            n.incrementAndGet();
            throw new RuntimeException("booking failed");
        }));
        assertEquals("booking failed", ex.getMessage());
        assertEquals(1, n.get());
        verify(redis).delete("bookslot:ws-book:ws1");
        verify(redis, times(1)).opsForValue();
    }
}
