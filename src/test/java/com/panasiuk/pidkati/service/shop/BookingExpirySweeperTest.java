package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.BookingStatus;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingExpirySweeperTest {

    @Mock private ShopOrderRepository shopOrderRepository;
    @Mock private BookingService bookingService;

    private BookingExpirySweeper sweeper;

    @BeforeEach
    void setUp() {
        sweeper = new BookingExpirySweeper(shopOrderRepository, bookingService);
    }

    @Test
    void sweep_flipsStalePendingToExpiredAndEvictsCaches() {
        ShopOrder stale = new ShopOrder()
                .setId("b-1")
                .setCustomerUserLogin("user@example.com")
                .setBookingStatus(BookingStatus.PENDING)
                .setExpiresAt(LocalDateTime.now().minusMinutes(5));
        when(shopOrderRepository.findByBookingStatusAndExpiresAtLessThanEqual(
                eq(BookingStatus.PENDING), any(LocalDateTime.class)))
                .thenReturn(List.of(stale));

        sweeper.sweepExpiredBookings();

        verify(bookingService).markExpired("b-1");
    }

    @Test
    void sweep_doesNothingWhenNoStaleBookings() {
        when(shopOrderRepository.findByBookingStatusAndExpiresAtLessThanEqual(
                eq(BookingStatus.PENDING), any(LocalDateTime.class)))
                .thenReturn(List.of());

        sweeper.sweepExpiredBookings();

        verify(bookingService, never()).markExpired(any());
    }
}
