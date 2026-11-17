package com.panasiuk.pidkati.service.shop;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingIdempotencyServiceTest {

    @Mock private RedisTemplate<String, String> redisTemplate;
    @Mock private ValueOperations<String, String> valueOps;

    private BookingIdempotencyService service;

    @BeforeEach
    void setUp() {
        service = new BookingIdempotencyService(redisTemplate);
    }

    @Test
    void findBookingIdByKey_returnsMappedBookingId() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("booking:idempotency:key-1")).thenReturn("b-1");

        assertThat(service.findBookingIdByKey("key-1")).contains("b-1");
    }

    @Test
    void findBookingIdByKey_emptyForBlankKey() {
        assertThat(service.findBookingIdByKey("")).isEmpty();
        assertThat(service.findBookingIdByKey(null)).isEmpty();
    }

    @Test
    void storeIfAbsent_returnsTrueWhenFirstStored() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.setIfAbsent(eq("booking:idempotency:key-1"), eq("b-1"), eq(Duration.ofMinutes(30))))
                .thenReturn(true);

        assertThat(service.storeIfAbsent("key-1", "b-1", Duration.ofMinutes(30))).isTrue();
    }

    @Test
    void storeIfAbsent_returnsFalseWhenAlreadyPresent() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.setIfAbsent(eq("booking:idempotency:key-1"), eq("b-1"), eq(Duration.ofMinutes(30))))
                .thenReturn(false);

        assertThat(service.storeIfAbsent("key-1", "b-1", Duration.ofMinutes(30))).isFalse();
    }

    @Test
    void storeIfAbsent_rejectsBlankInputs() {
        assertThat(service.storeIfAbsent("", "b-1", Duration.ofMinutes(30))).isFalse();
        assertThat(service.storeIfAbsent("key", "", Duration.ofMinutes(30))).isFalse();
        assertThat(service.storeIfAbsent("key", "b-1", null)).isFalse();
    }
}
