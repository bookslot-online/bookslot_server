package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.BookingStatus;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Background job that flips stale PENDING bookings to EXPIRED and clears their Redis cache, unblocking the
 * user to create a new booking. Runs on a fixed delay configured via {@code shop.booking.sweeper-interval-ms}.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BookingExpirySweeper {

    private final ShopOrderRepository shopOrderRepository;
    private final BookingService bookingService;

    @Scheduled(fixedDelayString = "${shop.booking.sweeper-interval-ms:60000}")
    public void sweepExpiredBookings() {
        LocalDateTime now = LocalDateTime.now();
        List<ShopOrder> stale = shopOrderRepository.findByBookingStatusAndExpiresAtLessThanEqual(
                BookingStatus.PENDING, now);
        if (stale.isEmpty()) {
            return;
        }
        for (ShopOrder booking : stale) {
            bookingService.markExpired(booking.getId());
        }
        log.info("Expired {} stale PENDING bookings", stale.size());
    }
}
