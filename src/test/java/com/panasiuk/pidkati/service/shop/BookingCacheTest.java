package com.panasiuk.pidkati.service.shop;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.model.shop.BookingStatus;
import com.panasiuk.pidkati.model.shop.ShopOrder;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingCacheTest {

    @Mock private RedisTemplate<String, String> redisTemplate;
    @Mock private ValueOperations<String, String> valueOps;

    private BookingCache cache;

    @BeforeEach
    void setUp() {
        cache = new BookingCache(redisTemplate, new ObjectMapper().findAndRegisterModules());
    }

    @Test
    void findBookingById_hitReturnsDeserializedBooking() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        ShopOrder booking = new ShopOrder().setId("b-1").setBookingStatus(BookingStatus.PENDING);
        when(valueOps.get("booking:b-1")).thenReturn(serialized(booking));

        Optional<ShopOrder> result = cache.findBookingById("b-1");

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo("b-1");
    }

    @Test
    void findBookingById_missReturnsEmpty() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("booking:b-1")).thenReturn(null);

        assertThat(cache.findBookingById("b-1")).isEmpty();
    }

    @Test
    void findActiveBookingId_returnsCachedId() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("booking:active:user@example.com")).thenReturn("b-1");

        assertThat(cache.findActiveBookingId("user@example.com")).contains("b-1");
    }

    @Test
    void cacheBooking_writesThroughWithTtl() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        ShopOrder booking = new ShopOrder().setId("b-1");

        cache.cacheBooking(booking, Duration.ofMinutes(30));

        verify(valueOps).set(eq("booking:b-1"), anyString(), eq(Duration.ofMinutes(30)));
    }

    @Test
    void cacheBooking_skipsZeroOrNegativeTtl() {
        cache.cacheBooking(new ShopOrder().setId("b-1"), Duration.ZERO);
        verify(redisTemplate, never()).opsForValue();
    }

    @Test
    void evictActive_deletesActiveKey() {
        cache.evictActive("user@example.com");
        verify(redisTemplate).delete("booking:active:user@example.com");
    }

    private String serialized(ShopOrder order) {
        try {
            return new ObjectMapper().findAndRegisterModules().writeValueAsString(order);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
